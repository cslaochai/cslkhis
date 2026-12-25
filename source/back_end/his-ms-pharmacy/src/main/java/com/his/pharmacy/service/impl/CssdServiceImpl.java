package com.his.pharmacy.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.entity.CurrentUser;
import com.his.common.constant.DictTypeConst;
import com.his.common.enums.BizTypeEnum;
import com.his.common.enums.CssdSourceTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.DateFormats;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.pharmacy.dto.CssdApplyPackItemDTO;
import com.his.pharmacy.dto.CssdDTO;
import com.his.pharmacy.dto.CssdPackApplyDTO;
import com.his.pharmacy.dto.CssdPackConfirmDTO;
import com.his.pharmacy.dto.CssdPackMyPageQueryDTO;
import com.his.pharmacy.dto.CssdPackSignDTO;
import com.his.pharmacy.entity.BizCssdPack;
import com.his.pharmacy.entity.BizCssdTrace;
import com.his.common.enums.QualifiedResultEnum;
import com.his.common.enums.CssdNodeStatusEnum;
import com.his.pharmacy.mapper.BizCssdPackMapper;
import com.his.pharmacy.mapper.BizCssdPackTemplateItemMapper;
import com.his.pharmacy.mapper.BizCssdTraceMapper;
import com.his.pharmacy.service.CssdService;
import com.his.pharmacy.vo.CssdApplyResultVO;
import com.his.pharmacy.vo.CssdPackTemplateItemVO;
import com.his.pharmacy.vo.CssdPackVO;
import com.his.pharmacy.vo.CssdTraceVO;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.DictCacheService;
import com.his.spi.service.OperationPackSourceFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.SysMessageService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.EmployeeBriefVO;
import com.his.spi.vo.OperationPackSourceVO;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * CSSD 消毒供应追溯服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CssdServiceImpl extends ServiceImpl<BizCssdPackMapper, BizCssdPack> implements CssdService {

    /** 供应室岗位能力码：回收确认与流转都挂在这个码上，待办也投给它的持权人 */
    private static final String CSSD_EDIT_PERMISSION = "asset:cssd:edit";

    /**
     * 系统管理员角色编码（sys_role.role_code）。超管为应急处置持有业务权限码（sql/412），
     * 但它不是供应室岗位，按权限码圈回收待办时必须按角色排除，否则每条回收申请都会多推一条给信息科。
     */
    private static final String SYSTEM_ADMIN_ROLE_CODE = "10012";

    /** 签收能力码：谁能点「签收」谁才收待签收待办，收件人与按钮同源，不另立一套口径 */
    private static final String CSSD_APPLY_PERMISSION = "asset:cssd:apply";

    /** 申请人不在岗时的兜底收件岗位：sys_employee.title 含「护士长」 */
    private static final String NURSE_HEAD_TITLE = "护士长";

    private final DictCacheService dictCacheService;

    private final BizCssdPackMapper bizCssdPackMapper;

    private final BizCssdTraceMapper bizCssdTraceMapper;

    private final BizCssdPackTemplateItemMapper bizCssdPackTemplateItemMapper;

    private final DeptScopeService deptScopeService;

    private final SystemFacadeService systemFacadeService;

    private final SysMessageService sysMessageService;

    private final RedisSequenceService redisSequenceService;

    private final OperationPackSourceFacadeService operationPackSourceFacadeService;

    @Transactional(rollbackFor = Exception.class)
    public CssdPackVO receive(CssdDTO.Receive dto) {
        int method = dto.getSterilizeMethod();
        BizCssdPack p = new BizCssdPack();
        p.setPackNo(TextUtil.hasText(dto.getPackNo()) ? dto.getPackNo().trim() : nextPackNo());
        if (bizCssdPackMapper.selectIdByNoAny(p.getPackNo()) != null) {
            throw new BusinessException("器械包条码已存在：" + p.getPackNo());
        }
        if (dto.getDeptId() != null) {
            deptScopeService.assertDeptAccessible(dto.getDeptId());
        }
        p.setPackName(dto.getPackName().trim());
        p.setDeptId(dto.getDeptId());
        p.setDeptName(TextUtil.trim(dto.getDeptName()));
        p.setSterilizeMethod(method);
        p.setStatus(CssdNodeStatusEnum.RECEIVED.getCode());
        // 供应室坐台直收：与临床申请无关，来源标「供应室直收」，列表上能与护士送交的包区分开
        p.setSourceType(CssdSourceTypeEnum.DIRECT.getCode());
        p.setApplyQty(1);
        p.setLastNodeTime(TimeUtil.nowSeconds());
        p.setCreateBy(UserUtils.getCurrentUser().getRealName());
        bizCssdPackMapper.insert(p);

        insertTrace(p, CssdNodeStatusEnum.RECEIVED.getCode(), dto.getRemark(), null, null, QualifiedResultEnum.OK.getCode(),
                UserUtils.getCurrentUser().getRealName());
        return toVo(p, loadTraces(p.getId()));
    }

    @Transactional(rollbackFor = Exception.class)
    public CssdPackVO advance(CssdDTO.Advance dto) {
        BizCssdPack p = requirePack(dto.getPackId());
        int from = p.getStatus();
        if (from < CssdNodeStatusEnum.RECEIVED.getCode() || from >= CssdNodeStatusEnum.ISSUED.getCode()) {
            throw new BusinessException("当前状态【" + CssdNodeStatusEnum.getLabel(from) + "】不允许流转（流程已完结或异常）");
        }
        int target = from + 1;
        int result = dto.getResult();
        String operator = UserUtils.getCurrentUser().getRealName();

        if (CssdNodeStatusEnum.STERILIZING.is(target)) {
            // ① 条件必填：灭菌方式/锅次/批次只在推进到灭菌节点时必填（同一接口服务全部节点），DTO 注解一刀切会挡掉其他节点的合法请求
            //    灭菌方式由供应室在本节点确定 —— 临床送交时只报包名与只数（见 CssdApplyPackItemDTO）
            if (dto.getSterilizeMethod() == null) {
                throw new BusinessException("推进到灭菌节点必须选灭菌方式");
            }
            if (!TextUtil.hasText(dto.getSterilizerNo()) || !TextUtil.hasText(dto.getBatchNo())) {
                throw new BusinessException("推进到灭菌节点必须填灭菌锅次与批次号");
            }
            p.setSterilizeMethod(dto.getSterilizeMethod());
            p.setSterilizerNo(dto.getSterilizerNo().trim());
            p.setBatchNo(dto.getBatchNo().trim());
        }
        if (CssdNodeStatusEnum.ISSUED.is(target)) {
            if (dto.getDeptId() != null) {
                deptScopeService.assertDeptAccessible(dto.getDeptId());
                p.setDeptId(dto.getDeptId());
            }
            if (TextUtil.hasText(dto.getDeptName())) {
                p.setDeptName(dto.getDeptName().trim());
            }
            // ① 条件必填：仅发放节点要求，且认的是「本次补填 + 包上原有归属」合并后的结果，单看入参不填是合法的
            if (p.getDeptId() == null && !TextUtil.hasText(p.getDeptName())) {
                throw new BusinessException("发放节点必须确认申领科室");
            }
        }

        p.setStatus(target);
        p.setLastNodeTime(TimeUtil.nowSeconds());
        p.setUpdateBy(operator);
        bizCssdPackMapper.updateById(p);

        // 灭菌完成判不合格 → 包退回清洗（重新打包灭菌），追溯节点如实记录不合格
        if (CssdNodeStatusEnum.STORED.is(target) && QualifiedResultEnum.NG.is(result)) {
            p.setStatus(CssdNodeStatusEnum.WASHING.getCode());
            p.setLastNodeTime(TimeUtil.nowSeconds());
            bizCssdPackMapper.updateById(p);
        }
        insertTrace(p, target, dto.getRemark(), p.getSterilizerNo(), p.getBatchNo(), result, operator);
        // 发放完成才推：包已经出无菌区下送，科室得知道「东西到门口了、该谁签」
        // （清洗/打包/灭菌/储存四步都在供应室内部连着做，同一批人岗上作业，逐环节派单只是刷屏）
        if (CssdNodeStatusEnum.ISSUED.is(p.getStatus())) {
            sendSignTodo(p);
        }
        return toVo(p, loadTraces(p.getId()));
    }

    // 私有

    public IPage<CssdPackVO> listPage(CssdDTO.PageQuery q) {
        String kw = TextUtil.trim(q.getKeyword());
        LambdaQueryWrapper<BizCssdPack> w = new LambdaQueryWrapper<BizCssdPack>()
                .eq(q.getStatus() != null, BizCssdPack::getStatus, q.getStatus())
                .and(TextUtil.hasText(kw), x -> x
                        .like(BizCssdPack::getPackNo, kw)
                        .or().like(BizCssdPack::getPackName, kw)
                        .or().like(BizCssdPack::getDeptName, kw)
                        .or().like(BizCssdPack::getSourceNo, kw))
                .orderByDesc(BizCssdPack::getLastNodeTime)
                .orderByDesc(BizCssdPack::getId);
        // 数据范围：供应室流转岗/超管看全院台账；临床岗位（手术室护士、病区护士长）虽持有 list
        // 菜单码，也只能看本科室申领的包。不能用角色 data_scope 判定——手术室护士为跨科手术协作
        // 被配成全院 data_scope=1，但 CSSD 追溯仍应按申领科室隔离（与 myListPage、sign 同口径）。
        CurrentUser listUser = UserUtils.getCurrentUser();
        if (!isSupplyWideScope(listUser)) {
            Long scopeDeptId = listUser == null ? null : listUser.getDeptId();
            if (scopeDeptId == null) {
                throw new BusinessException("当前岗位未绑定科室，无法查看器械包台账");
            }
            w.eq(BizCssdPack::getDeptId, scopeDeptId);
        }
        return bizCssdPackMapper.selectPage(new Page<>(q.getPageNum(), q.getPageSize()), w)
                .convert(p -> toVo(p, null));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CssdApplyResultVO apply(CssdPackApplyDTO dto) {
        CurrentUser user = UserUtils.getCurrentUser();
        Long deptId = dto.getDeptId() != null ? dto.getDeptId() : user.getDeptId();
        if (deptId == null) {
            throw new BusinessException("当前岗位未绑定科室，无法发起回收申请");
        }
        deptScopeService.assertDeptAccessible(deptId);

        int sourceType = dto.getSourceType() == null ? CssdSourceTypeEnum.NONE.getCode() : dto.getSourceType();
        if (CssdSourceTypeEnum.OPERATION.is(sourceType)) {
            // ② 业务规则：挂手术来源必须真实存在，且「本人是这台的洗手/巡回护士」或「本人科室就是申请科室」
            //    —— 手术单的 apply_dept_id 是申请科室（外科病区），送回器械的却是手术部护士，
            //    只按科室比会把手术室护士全挡在外面（这也是「器械回收登记」曾经没人能用的成因之一）
            if (dto.getSourceId() == null) {
                throw new BusinessException("选择手术来源时必须指定手术申请单");
            }
            OperationPackSourceVO src = operationPackSourceFacadeService.findByApplyId(dto.getSourceId());
            if (src == null) {
                throw new BusinessException("手术申请单不存在或已删除");
            }
            Long selfEmpId = user.getEmployeeId();
            boolean isScrubOrCirc = (selfEmpId != null
                    && (Objects.equals(src.getScrubNurseId(), selfEmpId)
                    || Objects.equals(src.getCirculatingNurseId(), selfEmpId)));
            if (!isScrubOrCirc && src.getApplyDeptId() != null && !Objects.equals(src.getApplyDeptId(), deptId)) {
                throw new BusinessException("手术单 " + src.getApplyNo() + " 既不是本科室申请，你也不是该台的洗手/巡回护士，不能挂这张单送交");
            }
        }

        String groupNo = nextApplyGroupNo();
        String deptName = TextUtil.hasText(dto.getDeptName()) ? dto.getDeptName().trim() : user.getDeptName();
        String sourceNo = TextUtil.trim(dto.getSourceNo());
        String sourceDesc = TextUtil.trim(dto.getSourceDesc());
        List<CssdApplyPackItemDTO> items = dto.getPacks();
        List<BizCssdPack> created = new ArrayList<>(items.size());
        for (CssdApplyPackItemDTO item : items) {
            BizCssdPack p = new BizCssdPack();
            p.setPackNo(nextPackNo());
            p.setPackName(item.getPackName().trim());
            p.setDeptId(deptId);
            p.setDeptName(deptName);
            p.setSterilizeMethod(item.getSterilizeMethod());
            p.setStatus(CssdNodeStatusEnum.PENDING.getCode());
            p.setApplyBy(user.getRealName());
            p.setApplyTime(TimeUtil.nowSeconds());
            p.setLastNodeTime(TimeUtil.nowSeconds());
            p.setCreateBy(user.getRealName());
            p.setSourceType(sourceType);
            p.setSourceId(CssdSourceTypeEnum.OPERATION.is(sourceType) ? dto.getSourceId() : null);
            p.setSourceNo(CssdSourceTypeEnum.OPERATION.is(sourceType) ? sourceNo : null);
            p.setSourceDesc(CssdSourceTypeEnum.OPERATION.is(sourceType) ? sourceDesc : null);
            p.setApplyGroupNo(groupNo);
            p.setApplyQty(items.size());
            bizCssdPackMapper.insert(p);

            insertTrace(p, CssdNodeStatusEnum.PENDING.getCode(), dto.getRemark(), null, null,
                    QualifiedResultEnum.OK.getCode(), user.getRealName());
            created.add(p);
        }

        boolean todoSent = sendRecycleTodo(groupNo, deptName, created, sourceDesc);

        CssdApplyResultVO result = new CssdApplyResultVO();
        result.setApplyGroupNo(groupNo);
        result.setPackCount(created.size());
        result.setPackNos(created.stream().map(BizCssdPack::getPackNo).toList());
        result.setSourceType(sourceType);
        result.setSourceId(CssdSourceTypeEnum.OPERATION.is(sourceType) ? dto.getSourceId() : null);
        result.setSourceNo(CssdSourceTypeEnum.OPERATION.is(sourceType) ? sourceNo : null);
        result.setSourceDesc(CssdSourceTypeEnum.OPERATION.is(sourceType) ? sourceDesc : null);
        result.setTodoSent(todoSent);
        log.info("器械包回收申请 applyGroupNo={} 科室={} 包数={} 来源={} 待办已投={}",
                groupNo, deptName, created.size(), CssdSourceTypeEnum.getLabelOrUnknown(sourceType), todoSent);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CssdPackVO receiveConfirm(CssdPackConfirmDTO dto) {
        BizCssdPack p = requirePack(dto.getPackId());
        if (!CssdNodeStatusEnum.PENDING.is(p.getStatus())) {
            throw new BusinessException("当前状态【" + CssdNodeStatusEnum.getLabel(p.getStatus())
                    + "】不是待回收，不能确认回收");
        }
        String operator = UserUtils.getCurrentUser().getRealName();
        p.setStatus(CssdNodeStatusEnum.RECEIVED.getCode());
        p.setDiffNote(TextUtil.trim(dto.getDiffNote()));
        p.setLastNodeTime(TimeUtil.nowSeconds());
        p.setUpdateBy(operator);
        bizCssdPackMapper.updateById(p);
        // 差异说明优先落追溯节点备注：交接当场说的话比事后备注更有追溯价值
        String remark = TextUtil.hasText(dto.getDiffNote()) ? dto.getDiffNote().trim() : dto.getRemark();
        insertTrace(p, CssdNodeStatusEnum.RECEIVED.getCode(), remark, null, null,
                QualifiedResultEnum.OK.getCode(), operator);
        closeRecycleTodoIfDone(p);
        return toVo(p, loadTraces(p.getId()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CssdPackVO sign(CssdPackSignDTO dto) {
        BizCssdPack p = requirePack(dto.getPackId());
        if (!CssdNodeStatusEnum.ISSUED.is(p.getStatus())) {
            throw new BusinessException("当前状态【" + CssdNodeStatusEnum.getLabel(p.getStatus())
                    + "】不是已发放，不能签收");
        }
        CurrentUser user = UserUtils.getCurrentUser();
        // 签收只能由申领科室本人做：包的归属科室就是签收方，跨科室代签会让「谁收的」失真
        if (p.getDeptId() != null && user.getDeptId() != null
                && !Objects.equals(p.getDeptId(), user.getDeptId())) {
            throw new BusinessException("这不是本科室申领的器械包，不能签收");
        }
        p.setStatus(CssdNodeStatusEnum.SIGNED.getCode());
        p.setSignBy(user.getRealName());
        p.setSignTime(TimeUtil.nowSeconds());
        p.setLastNodeTime(TimeUtil.nowSeconds());
        p.setUpdateBy(user.getRealName());
        bizCssdPackMapper.updateById(p);
        insertTrace(p, CssdNodeStatusEnum.SIGNED.getCode(), dto.getRemark(), null, null,
                QualifiedResultEnum.OK.getCode(), user.getRealName());
        closeSignTodo(p);
        return toVo(p, loadTraces(p.getId()));
    }

    @Override
    public IPage<CssdPackVO> myListPage(CssdPackMyPageQueryDTO q) {
        CurrentUser user = UserUtils.getCurrentUser();
        Long deptId = user == null ? null : user.getDeptId();
        if (deptId == null) {
            // 收口取不到科室就不给看：放宽成 null 条件等于本科室护士能看到全院器械包
            throw new BusinessException("当前岗位未绑定科室，无法查看本科室器械包");
        }
        String kw = TextUtil.trim(q.getKeyword());
        LambdaQueryWrapper<BizCssdPack> w = new LambdaQueryWrapper<BizCssdPack>()
                .eq(BizCssdPack::getDeptId, deptId)
                .eq(q.getStatus() != null, BizCssdPack::getStatus, q.getStatus())
                .and(TextUtil.hasText(kw), x -> x
                        .like(BizCssdPack::getPackNo, kw)
                        .or().like(BizCssdPack::getPackName, kw))
                .orderByDesc(BizCssdPack::getLastNodeTime)
                .orderByDesc(BizCssdPack::getId);
        return bizCssdPackMapper.selectPage(new Page<>(q.getPageNum(), q.getPageSize()), w)
                .convert(p -> toVo(p, null));
    }

    @Override
    public List<OperationPackSourceVO> listOperationSources(int days) {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null || (user.getEmployeeId() == null && user.getDeptId() == null)) {
            throw new BusinessException("当前账号未绑定员工或科室，无法查询来源手术");
        }
        return operationPackSourceFacadeService.listRecentByOperator(user.getEmployeeId(), user.getDeptId(), days);
    }

    public CssdPackVO getDetailById(Long packId) {
        BizCssdPack p = requirePack(packId);
        // 详情同样按申领科室收口，防止临床岗位改 packId 越权翻看别科全链路追溯节点
        CurrentUser detailUser = UserUtils.getCurrentUser();
        if (!isSupplyWideScope(detailUser)
                && (detailUser == null || !Objects.equals(p.getDeptId(), detailUser.getDeptId()))) {
            throw new BusinessException("这不是本科室的器械包，无权查看追溯链");
        }
        CssdPackVO vo = toVo(p, loadTraces(packId));
        fillItems(vo);
        return vo;
    }

    /**
     * 详情补包内器械组成：按包名快照反查模板明细，件数合计一并算出。
     *
     * <p>只在详情填，列表不填 —— 列表一次几十行，每行多跑一次模板查询纯属浪费。
     * 模板被删/改名时整块留空（前端显示「未维护器械清单」），不猜、不拿别的包顶上。
     */
    private void fillItems(CssdPackVO vo) {
        if (vo == null || !TextUtil.hasText(vo.getPackName())) {
            return;
        }
        List<CssdPackTemplateItemVO> items = bizCssdPackTemplateItemMapper.selectByPackName(vo.getPackName().trim());
        if (items == null || items.isEmpty()) {
            return;
        }
        vo.setItems(items);
        vo.setItemQty(items.stream().map(CssdPackTemplateItemVO::getQuantity)
                .filter(Objects::nonNull).mapToInt(Integer::intValue).sum());
    }

    /**
     * CSSD 全院台账 / 全链路视野：供应室流转岗（持 {@link #CSSD_EDIT_PERMISSION}）与系统管理员。
     * 其余持 {@code asset:cssd:list} 的临床岗位（手术室护士、病区护士长）只看本科室，
     * 见 {@link #listPage} 与 {@link #getDetailById} 的收口。
     */
    private boolean isSupplyWideScope(CurrentUser user) {
        if (user == null) {
            return false;
        }
        if (SYSTEM_ADMIN_ROLE_CODE.equals(user.getCurrentRole())) {
            return true;
        }
        return user.getPermissions() != null && user.getPermissions().contains(CSSD_EDIT_PERMISSION);
    }

    private BizCssdPack requirePack(Long packId) {
        BizCssdPack p = bizCssdPackMapper.selectById(packId);
        if (p == null || Objects.equals(p.getDelFlag(), 1)) {
            throw new BusinessException("器械包不存在（id=" + packId + "）");
        }
        return p;
    }

    /**
     * 器械包待回收待办：投给持 asset:cssd:edit 的供应室岗位，bizId 用申请批次号。
     *
     * <p>同一批多只包只发一条 —— 供应室是按「科室送来的这一车」处理，按只发会刷屏；
     * 批次全部收齐后由 {@link #closeRecycleTodoIfDone} 闭环，缺件未收则保持待处理。
     */
    private boolean sendRecycleTodo(String groupNo, String deptName, List<BizCssdPack> packs, String sourceDesc) {
        try {
            Long bizId = parseGroupBizId(groupNo);
            if (bizId == null) {
                return false;
            }
            List<EmployeeBriefVO> receivers = systemFacadeService.listEmployeesByPermissionExcludingRole(
                    CSSD_EDIT_PERMISSION, SYSTEM_ADMIN_ROLE_CODE);
            if (receivers.isEmpty()) {
                log.warn("器械包待回收待办未发送：applyGroupNo={} 没有具备 {} 权限的供应室岗位", groupNo, CSSD_EDIT_PERMISSION);
                return false;
            }
            String title = "器械包待回收：" + TextUtil.trim(deptName) + " 送交 " + packs.size() + " 只";
            StringBuilder content = new StringBuilder("科室已发起器械包回收申请，请在去污区窗口当面清点后逐只确认回收。");
            if (TextUtil.hasText(sourceDesc)) {
                content.append("来源：").append(sourceDesc.trim()).append("；");
            }
            content.append("器械包：");
            content.append(packs.stream().map(BizCssdPack::getPackName).distinct()
                    .reduce((a, b) -> a + "、" + b).orElse(""));
            content.append("（共 ").append(packs.size()).append(" 只，条码 ")
                    .append(packs.get(0).getPackNo());
            if (packs.size() > 1) {
                content.append(" 等");
            }
            content.append("）。");
            for (EmployeeBriefVO emp : receivers) {
                if (emp.getId() == null) {
                    continue;
                }
                sysMessageService.sendSystemMessage(emp.getId(),
                        TextUtil.hasText(emp.getEmpName()) ? emp.getEmpName() : "供应室",
                        title, content.toString(), BizTypeEnum.CSSD_RECYCLE.getType(), bizId,
                        "warning", null, 0);
            }
            return true;
        } catch (Exception ex) {
            // 待办投递失败不回滚申请：包已经落 0-待回收，供应室列表里看得见，收件箱滞后不能把送交卡住
            log.warn("[CSSD] 器械包待回收待办发送失败 applyGroupNo={}", groupNo, ex);
            return false;
        }
    }

    /** 同批最后一只包确认回收后闭环待办；还剩 0-待回收的就不闭环（那正是「还差一只没收到」） */
    private void closeRecycleTodoIfDone(BizCssdPack p) {
        if (!TextUtil.hasText(p.getApplyGroupNo())) {
            return;
        }
        long pending = bizCssdPackMapper.selectCount(new LambdaQueryWrapper<BizCssdPack>()
                .eq(BizCssdPack::getApplyGroupNo, p.getApplyGroupNo())
                .eq(BizCssdPack::getStatus, CssdNodeStatusEnum.PENDING.getCode())
                .eq(BizCssdPack::getDelFlag, 0));
        if (pending > 0) {
            return;
        }
        Long bizId = parseGroupBizId(p.getApplyGroupNo());
        if (bizId == null) {
            return;
        }
        try {
            sysMessageService.closeTodoByBiz(BizTypeEnum.CSSD_RECYCLE.getType(), bizId, 1);
        } catch (Exception ex) {
            log.warn("[CSSD] 回收待办闭环失败 applyGroupNo={}", p.getApplyGroupNo(), ex);
        }
    }

    /**
     * 器械包待签收待办：灭菌合格发放后，一个包只发一条，收件人是「送交这只包的人」。
     *
     * <p>这是跨科室交接的另一端 —— 供应室确认发出、器械车推到病房/手术室门口，
     * 系统里没有任何人被通知过，包就躺在「已发放」里没人签。
     *
     * <p>为什么只发给申请人，不发给全科室：一个手术部在岗且持 {@code asset:cssd:apply} 的有 60 人，
     * 按科室群发实测一个包就压 60 条待办，科室待办直接淹掉。包是她从台上送出去的，回件也落在她手上，
     * 她最清楚该交给谁；其余同科室护理岗照旧能在器械包列表里自己签。
     * 申请人离职或不在岗时退到「本科室在岗的护士长」，再没有人就不发（包状态照常是已发放，日志可查）。
     */
    private boolean sendSignTodo(BizCssdPack p) {
        try {
            Long bizId = parsePackBizId(p.getPackNo());
            if (bizId == null) {
                return false;
            }
            if (p.getDeptId() == null) {
                log.warn("[CSSD] 待签收待办未发送：器械包未绑定归属科室 packNo={}", p.getPackNo());
                return false;
            }
            Set<Long> signers = systemFacadeService.listEmployeesByPermission(CSSD_APPLY_PERMISSION).stream()
                    .map(EmployeeBriefVO::getId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            if (signers.isEmpty()) {
                log.warn("[CSSD] 待签收待办未发送：全院没有持 {} 权限的岗位 packNo={}", CSSD_APPLY_PERMISSION, p.getPackNo());
                return false;
            }
            List<EmployeeBriefVO> candidates = systemFacadeService.listActiveEmployeesByDept(p.getDeptId())
                    .stream()
                    .filter(e -> e.getId() != null && Objects.equals(e.getDeptId(), p.getDeptId()))
                    .filter(e -> signers.contains(e.getId()))
                    .toList();
            if (candidates.isEmpty()) {
                log.warn("[CSSD] 待签收待办未发送：科室 {} 没有人既在岗又持 {} packNo={}",
                        p.getDeptName(), CSSD_APPLY_PERMISSION, p.getPackNo());
                return false;
            }
            EmployeeBriefVO receiver = null;
            if (TextUtil.hasText(p.getApplyBy())) {
                String applyBy = p.getApplyBy().trim();
                receiver = candidates.stream().filter(e -> applyBy.equals(e.getEmpName())).findFirst().orElse(null);
            }
            if (receiver == null) {
                receiver = candidates.stream()
                        .filter(e -> TextUtil.hasText(e.getTitle()) && e.getTitle().contains(NURSE_HEAD_TITLE))
                        .findFirst().orElse(null);
            }
            if (receiver == null) {
                log.warn("[CSSD] 待签收待办未发送：申请人 {} 不在 {} 在岗名单，也无在岗护士长 packNo={}",
                        p.getApplyBy(), p.getDeptName(), p.getPackNo());
                return false;
            }
            String title = "器械包待签收：" + p.getPackName() + "（" + p.getPackNo() + "）";
            StringBuilder content = new StringBuilder("供应室已灭菌合格并下送，请当面核对包名、灭菌标识与件数后签收。");
            if (TextUtil.hasText(p.getSterilizerNo())) {
                content.append("灭菌锅次 ").append(p.getSterilizerNo());
            }
            if (TextUtil.hasText(p.getBatchNo())) {
                content.append(" / 批次 ").append(p.getBatchNo());
            }
            content.append("。");
            // payload 只装条码：受控值（CSSD+数字），手拼 JSON 不会因包名里的引号串行；
            // 收件箱靠它渲染 chip，点开能一眼看到是哪一只包
            String payload = "{\"packNo\":\"" + p.getPackNo() + "\"}";
            sysMessageService.sendSystemMessage(receiver.getId(),
                    TextUtil.hasText(receiver.getEmpName()) ? receiver.getEmpName() : "科室",
                    title, content.toString(), BizTypeEnum.CSSD_SIGN.getType(), bizId, "info", payload, 0);
            return true;
        } catch (Exception ex) {
            // 同回收待办：投递失败不回滚发放，包状态已经是 6-已发放，科室列表里看得见，收件箱滞后不能把下送卡住
            log.warn("[CSSD] 器械包待签收待办发送失败 packNo={}", p.getPackNo(), ex);
            return false;
        }
    }

    /** 签收即闭环该包的待签收待办；按包条码取业务键，与发放时投递的那一条同键 */
    private void closeSignTodo(BizCssdPack p) {
        Long bizId = parsePackBizId(p.getPackNo());
        if (bizId == null) {
            return;
        }
        try {
            sysMessageService.closeTodoByBiz(BizTypeEnum.CSSD_SIGN.getType(), bizId, 1);
        } catch (Exception ex) {
            log.warn("[CSSD] 签收待办闭环失败 packNo={}", p.getPackNo(), ex);
        }
    }

    /**
     * 包条码转待办业务键：CSSD20261222004 → 20261222004。
     *
     * <p>不能直接用包主键：19 位雪花出到前端就丢精度（实测「器械包不存在（id=…2307300）」）。
     * 条码数字段 11 位，安全区内；超 18 位返回 null，宁可少一条待办也不投一条点不开的。
     */
    private Long parsePackBizId(String packNo) {
        if (!TextUtil.hasText(packNo)) {
            return null;
        }
        String digits = packNo.replaceAll("\\D", "");
        if (digits.isEmpty() || digits.length() > 18) {
            return null;
        }
        try {
            return Long.parseLong(digits);
        } catch (NumberFormatException ex) {
            log.warn("[CSSD] 器械包条码数字段超范围，跳过待办联动 packNo={}", packNo);
            return null;
        }
    }

    private void insertTrace(BizCssdPack p, int nodeType, String remark,
                             String sterilizerNo, String batchNo, int result, String operator) {
        BizCssdTrace t = new BizCssdTrace();
        t.setPackId(p.getId());
        t.setPackNo(p.getPackNo());
        t.setNodeType(nodeType);
        t.setNodeTime(TimeUtil.nowSeconds());
        t.setOperatorName(operator);
        t.setSterilizerNo(sterilizerNo);
        t.setBatchNo(batchNo);
        t.setResult(result);
        t.setRemark(TextUtil.trim(remark));
        bizCssdTraceMapper.insert(t);
    }

    private List<CssdTraceVO> loadTraces(Long packId) {
        return bizCssdTraceMapper.selectList(new LambdaQueryWrapper<BizCssdTrace>()
                        .eq(BizCssdTrace::getPackId, packId)
                        .orderByAsc(BizCssdTrace::getNodeTime)
                        .orderByAsc(BizCssdTrace::getId))
                .stream().map(this::toTraceVo).toList();
    }

    /**
     * 条码自动生成：CSSD + yyyyMMdd + 顺延序号（查重含软删行，防唯一键冲突）
     */
    private String nextPackNo() {
        String date = LocalDate.now().format(DateFormats.COMPACT_DATE);
        long seq = 1;
        for (int i = 0; i < 20; i++) {
            String no = "CSSD" + date + String.format("%03d", seq);
            if (bizCssdPackMapper.selectIdByNoAny(no) == null) {
                return no;
            }
            seq++;
        }
        throw new BusinessException("器械包条码生成失败，请手工指定条码");
    }

    /**
     * 回收申请批次号：yyyyMMdd + 6 位 Redis 流水，纯数字（待办 bizId 直接用它，不做字符串解析兜底）。
     * 同日流水取模到 6 位是百万级容量，一天不可能发满；超长时位数自然变长，varchar(20) 兜得住。
     */
    private String nextApplyGroupNo() {
        String date = LocalDate.now().format(DateFormats.COMPACT_DATE);
        long seq = redisSequenceService.next("cssd_apply") % 1000000L;
        return date + String.format("%06d", seq);
    }

    /** 批次号转待办业务键：非纯数字返回 null（历史脏数据跳过，不抛异常打断主流程） */
    private Long parseGroupBizId(String groupNo) {
        if (!TextUtil.hasText(groupNo) || !groupNo.chars().allMatch(Character::isDigit)) {
            return null;
        }
        try {
            return Long.parseLong(groupNo.trim());
        } catch (NumberFormatException ex) {
            log.warn("[CSSD] 申请批次号超出 Long 范围，跳过待办联动 applyGroupNo={}", groupNo);
            return null;
        }
    }

    private CssdPackVO toVo(BizCssdPack p, List<CssdTraceVO> traces) {
        CssdPackVO vo = new CssdPackVO();
        vo.setId(p.getId());
        vo.setPackNo(p.getPackNo());
        vo.setPackName(p.getPackName());
        vo.setDeptId(p.getDeptId());
        vo.setDeptName(p.getDeptName());
        vo.setSterilizeMethod(p.getSterilizeMethod());
        vo.setSterilizeMethodText(dictCacheService.getDicDataLabel(DictTypeConst.CSSD_STERIL_METHOD, p.getSterilizeMethod()));
        vo.setStatus(p.getStatus());
        vo.setStatusText(CssdNodeStatusEnum.getLabel(p.getStatus()));
        vo.setSourceType(p.getSourceType());
        vo.setSourceTypeText(CssdSourceTypeEnum.getLabel(p.getSourceType()));
        vo.setSourceId(p.getSourceId());
        vo.setSourceNo(p.getSourceNo());
        vo.setSourceDesc(p.getSourceDesc());
        vo.setApplyGroupNo(p.getApplyGroupNo());
        vo.setApplyQty(p.getApplyQty());
        vo.setDiffNote(p.getDiffNote());
        vo.setApplyBy(p.getApplyBy());
        vo.setApplyTime(p.getApplyTime());
        vo.setSignBy(p.getSignBy());
        vo.setSignTime(p.getSignTime());
        vo.setSterilizerNo(p.getSterilizerNo());
        vo.setBatchNo(p.getBatchNo());
        vo.setLastNodeTime(p.getLastNodeTime());
        vo.setCreateBy(p.getCreateBy());
        vo.setCreateTime(p.getCreateTime());
        vo.setTraces(traces);
        return vo;
    }

    private CssdTraceVO toTraceVo(BizCssdTrace t) {
        CssdTraceVO vo = new CssdTraceVO();
        vo.setId(t.getId());
        vo.setPackId(t.getPackId());
        vo.setPackNo(t.getPackNo());
        vo.setNodeType(t.getNodeType());
        vo.setNodeTypeText(CssdNodeStatusEnum.getActionLabelOrUnknown(t.getNodeType()));
        vo.setNodeTime(t.getNodeTime());
        vo.setOperatorName(t.getOperatorName());
        vo.setSterilizerNo(t.getSterilizerNo());
        vo.setBatchNo(t.getBatchNo());
        vo.setResult(t.getResult());
        vo.setResultText(QualifiedResultEnum.getLabel(t.getResult()));
        vo.setRemark(t.getRemark());
        return vo;
    }
}
