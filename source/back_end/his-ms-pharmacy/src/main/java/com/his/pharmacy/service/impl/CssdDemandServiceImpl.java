package com.his.pharmacy.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.BizTypeEnum;
import com.his.common.enums.CssdDeliveryTypeEnum;
import com.his.common.enums.CssdDemandStatusEnum;
import com.his.common.enums.CssdNodeStatusEnum;
import com.his.common.enums.CssdSourceTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.DateFormats;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.common.utils.UserUtils;
import com.his.pharmacy.dto.CssdDemandIssueDTO;
import com.his.pharmacy.dto.CssdDemandPageQueryDTO;
import com.his.pharmacy.dto.CssdDemandPrepDTO;
import com.his.pharmacy.entity.BizCssdDemand;
import com.his.pharmacy.entity.BizCssdPack;
import com.his.pharmacy.entity.BizCssdPackTemplate;
import com.his.pharmacy.mapper.BizCssdDemandMapper;
import com.his.pharmacy.mapper.BizCssdPackMapper;
import com.his.pharmacy.mapper.BizCssdPackTemplateMapper;
import com.his.pharmacy.service.CssdDemandService;
import com.his.pharmacy.vo.CssdDemandVO;
import com.his.spi.service.OperationPackSourceFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.SysMessageService;
import com.his.spi.vo.OperationPackSourceVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 器械包需求单实现。
 *
 * <p>三个写动作各守一段状态：配包（0→1，建包实例落 5-待发放）、发放（1→2，包转 6-已发放）、
 * 签收（2→3，包转 7-已签收）。包实例一旦生成就由消毒供应原有周转流程接管，
 * 本服务只负责「这台手术要的包到了没有、谁签的」。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CssdDemandServiceImpl extends ServiceImpl<BizCssdDemandMapper, BizCssdDemand> implements CssdDemandService {

    private static final String CSSD_EDIT_PERMISSION = "asset:cssd:edit";
    private static final String SYSTEM_ADMIN_ROLE_CODE = "10012";

    private final BizCssdPackMapper bizCssdPackMapper;
    private final BizCssdPackTemplateMapper bizCssdPackTemplateMapper;
    private final RedisSequenceService redisSequenceService;
    private final SysMessageService sysMessageService;
    private final OperationPackSourceFacadeService operationPackSourceFacadeService;

    @Override
    public IPage<CssdDemandVO> listPage(CssdDemandPageQueryDTO q) {
        String kw = TextUtil.trim(q.getKeyword());
        LambdaQueryWrapper<BizCssdDemand> w = new LambdaQueryWrapper<BizCssdDemand>()
                .eq(q.getStatus() != null, BizCssdDemand::getStatus, q.getStatus())
                .eq(q.getApplyId() != null, BizCssdDemand::getApplyId, q.getApplyId())
                .eq(TextUtil.hasText(q.getOperationRoom()), BizCssdDemand::getOperationRoom, TextUtil.trim(q.getOperationRoom()))
                .ge(TextUtil.hasText(q.getFromDate()), BizCssdDemand::getPlannedStartTime, TextUtil.trim(q.getFromDate()) + " 00:00:00")
                .le(TextUtil.hasText(q.getToDate()), BizCssdDemand::getPlannedStartTime, TextUtil.trim(q.getToDate()) + " 23:59:59")
                .and(TextUtil.hasText(kw), x -> x
                        .like(BizCssdDemand::getApplyNo, kw)
                        .or().like(BizCssdDemand::getPatientName, kw)
                        .or().like(BizCssdDemand::getPackName, kw))
                .orderByAsc(BizCssdDemand::getStatus)
                .orderByAsc(BizCssdDemand::getPlannedStartTime)
                .orderByDesc(BizCssdDemand::getId);
        // 数据范围：供应室流转岗看全院；手术间侧只看「我是这台手术的洗手/巡回护士」的包
        // —— 包随台次走，护士签的是自己上台那几台，不是"本科室申请的所有手术"
        CurrentUser user = UserUtils.getCurrentUser();
        if (!isSupplyWideScope(user)) {
            Set<Long> mineApplyIds = myOperationApplyIds(user);
            if (mineApplyIds.isEmpty()) {
                return new Page<>(q.getPageNum(), q.getPageSize());
            }
            w.in(BizCssdDemand::getApplyId, mineApplyIds);
        }
        return page(new Page<>(q.getPageNum(), q.getPageSize()), w).convert(this::toVo);
    }

    @Override
    public List<CssdDemandVO> listByApply(Long applyId) {
        if (applyId == null) {
            return List.of();
        }
        return list(new LambdaQueryWrapper<BizCssdDemand>()
                .eq(BizCssdDemand::getApplyId, applyId)
                .orderByAsc(BizCssdDemand::getStatus)
                .orderByAsc(BizCssdDemand::getId))
                .stream().map(this::toVo).collect(Collectors.toList());
    }

    @Override
    public CssdDemandVO getDetailById(Long id) {
        return toVo(mustGet(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CssdDemandVO prep(CssdDemandPrepDTO dto) {
        BizCssdDemand demand = mustGet(dto.getId());
        if (!CssdDemandStatusEnum.PENDING_PREP.is(demand.getStatus())) {
            throw new BusinessException("该需求单当前「" + CssdDemandStatusEnum.getLabelOrUnknown(demand.getStatus())
                    + "」，只有「待配包」可以配包");
        }
        CurrentUser user = UserUtils.getCurrentUser();
        Integer sterilizeMethod = dto.getSterilizeMethod();
        if (sterilizeMethod == null && demand.getTemplateId() != null) {
            BizCssdPackTemplate template = bizCssdPackTemplateMapper.selectById(demand.getTemplateId());
            if (template != null) {
                sterilizeMethod = template.getSterilizeMethod();
            }
        }
        LocalDateTime now = TimeUtil.nowSeconds();
        BizCssdPack pack = new BizCssdPack();
        pack.setPackNo(nextPackNo());
        pack.setPackName(demand.getPackName());
        pack.setDeptId(demand.getDeptId());
        pack.setDeptName(demand.getDeptName());
        pack.setApplyBy(user == null ? null : user.getEmployeeName());
        pack.setApplyTime(now);
        pack.setSterilizeMethod(sterilizeMethod);
        pack.setStatus(CssdNodeStatusEnum.STORED.getCode());
        pack.setSourceType(CssdSourceTypeEnum.OPERATION.getCode());
        pack.setSourceId(demand.getApplyId());
        pack.setSourceNo(demand.getApplyNo());
        pack.setSourceDesc(buildSourceDesc(demand));
        pack.setBatchNo(TextUtil.trimToNull(dto.getBatchNo()));
        pack.setLastNodeTime(now);
        bizCssdPackMapper.insert(pack);

        demand.setPackId(pack.getId());
        demand.setPackNo(pack.getPackNo());
        demand.setStatus(CssdDemandStatusEnum.PREPARED.getCode());
        demand.setPrepBy(user == null ? null : user.getEmployeeName());
        demand.setPrepTime(now);
        if (TextUtil.hasText(dto.getRemark())) {
            demand.setRemark(dto.getRemark().trim());
        }
        updateById(demand);
        closeGroupTodoIfDone(demand.getDemandGroupNo());
        log.info("[CSSD] 需求单配包 id={} packNo={} 灭菌方式={}", demand.getId(), pack.getPackNo(), sterilizeMethod);
        return toVo(demand);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CssdDemandVO issue(CssdDemandIssueDTO dto) {
        BizCssdDemand demand = mustGet(dto.getId());
        if (!CssdDemandStatusEnum.PREPARED.is(demand.getStatus())) {
            throw new BusinessException("该需求单当前「" + CssdDemandStatusEnum.getLabelOrUnknown(demand.getStatus())
                    + "」，只有「已配包」可以发放");
        }
        CurrentUser user = UserUtils.getCurrentUser();
        LocalDateTime now = TimeUtil.nowSeconds();
        demand.setStatus(CssdDemandStatusEnum.ISSUED.getCode());
        demand.setIssueBy(user == null ? null : user.getEmployeeName());
        demand.setIssueTime(now);
        if (dto.getDeliveryType() != null) {
            demand.setDeliveryType(dto.getDeliveryType());
        }
        updateById(demand);
        if (demand.getPackId() != null) {
            BizCssdPack pack = bizCssdPackMapper.selectById(demand.getPackId());
            if (pack != null) {
                pack.setStatus(CssdNodeStatusEnum.ISSUED.getCode());
                pack.setLastNodeTime(now);
                bizCssdPackMapper.updateById(pack);
            }
        }
        return toVo(demand);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CssdDemandVO sign(Long id) {
        BizCssdDemand demand = mustGet(id);
        if (!CssdDemandStatusEnum.ISSUED.is(demand.getStatus())) {
            throw new BusinessException("该需求单当前「" + CssdDemandStatusEnum.getLabelOrUnknown(demand.getStatus())
                    + "」，只有「已发放」可以签收");
        }
        CurrentUser user = UserUtils.getCurrentUser();
        if (!isSupplyWideScope(user) && !isNurseOfApply(user, demand.getApplyId())) {
            throw new BusinessException("这台手术不是你参与的台次，由当台的洗手或巡回护士签收");
        }
        LocalDateTime now = TimeUtil.nowSeconds();
        demand.setStatus(CssdDemandStatusEnum.SIGNED.getCode());
        demand.setSignBy(user == null ? null : user.getEmployeeName());
        demand.setSignTime(now);
        updateById(demand);
        if (demand.getPackId() != null) {
            BizCssdPack pack = bizCssdPackMapper.selectById(demand.getPackId());
            if (pack != null) {
                pack.setStatus(CssdNodeStatusEnum.SIGNED.getCode());
                pack.setSignBy(demand.getSignBy());
                pack.setSignTime(now);
                pack.setLastNodeTime(now);
                bizCssdPackMapper.updateById(pack);
            }
        }
        log.info("[CSSD] 需求单签收 id={} applyNo={} 签收人={}", demand.getId(), demand.getApplyNo(), demand.getSignBy());
        return toVo(demand);
    }

    /** 同批包全部配好（没有还停在 0-待配包 的）就闭环待办 */
    private void closeGroupTodoIfDone(String groupNo) {
        if (!TextUtil.hasText(groupNo)) {
            return;
        }
        long pending = count(new LambdaQueryWrapper<BizCssdDemand>()
                .eq(BizCssdDemand::getDemandGroupNo, groupNo)
                .eq(BizCssdDemand::getStatus, CssdDemandStatusEnum.PENDING_PREP.getCode()));
        if (pending > 0) {
            return;
        }
        Long bizId = parseGroupBizId(groupNo);
        if (bizId == null) {
            return;
        }
        try {
            sysMessageService.closeTodoByBiz(BizTypeEnum.CSSD_DEMAND.getType(), bizId, 1);
        } catch (Exception ex) {
            log.warn("[CSSD] 器械包待配包待办闭环失败 groupNo={}", groupNo, ex);
        }
    }

    private BizCssdDemand mustGet(Long id) {
        BizCssdDemand demand = id == null ? null : getById(id);
        if (demand == null) {
            throw new BusinessException("器械包需求单不存在");
        }
        return demand;
    }

    private String buildSourceDesc(BizCssdDemand demand) {
        String patient = TextUtil.hasText(demand.getPatientName()) ? demand.getPatientName() : "";
        String operation = TextUtil.hasText(demand.getPlannedOperationName()) ? demand.getPlannedOperationName() : "";
        String desc = (patient + " " + operation).trim();
        return desc.length() > 200 ? desc.substring(0, 200) : desc;
    }

    /** 包条码：CSSD + yyyyMMdd + 3 位流水（与既有 CSSD20261222004 同格式），撞号重取 */
    private String nextPackNo() {
        String date = LocalDate.now().format(DateFormats.COMPACT_DATE);
        for (int i = 0; i < 20; i++) {
            long seq = redisSequenceService.next("cssd_pack") % 1000L;
            String no = "CSSD" + date + String.format("%03d", seq);
            if (bizCssdPackMapper.selectIdByNoAny(no) == null) {
                return no;
            }
        }
        throw new BusinessException("器械包条码生成失败，请稍后重试");
    }

    /** 我是这台的洗手/巡回护士才看得到、签得了；供应室岗另走全院口径 */
    private boolean isNurseOfApply(CurrentUser user, Long applyId) {
        if (user == null || user.getEmployeeId() == null || applyId == null) {
            return false;
        }
        OperationPackSourceVO src = operationPackSourceFacadeService.findByApplyId(applyId);
        if (src == null) {
            return false;
        }
        return Objects.equals(user.getEmployeeId(), src.getScrubNurseId())
                || Objects.equals(user.getEmployeeId(), src.getCirculatingNurseId());
    }

    /** 我参与台次（洗手/巡回）的手术单 ID；一条都没有时调用方返回空页，不放大成全院 */
    private Set<Long> myOperationApplyIds(CurrentUser user) {
        if (user == null || user.getEmployeeId() == null) {
            return Set.of();
        }
        List<OperationPackSourceVO> list = operationPackSourceFacadeService.listRecentByOperator(
                user.getEmployeeId(), user.getDeptId(), 30);
        if (list == null || list.isEmpty()) {
            return Set.of();
        }
        return list.stream()
                .filter(x -> Objects.equals(user.getEmployeeId(), x.getScrubNurseId())
                        || Objects.equals(user.getEmployeeId(), x.getCirculatingNurseId()))
                .map(OperationPackSourceVO::getApplyId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private boolean isSupplyWideScope(CurrentUser user) {
        if (user == null) {
            return false;
        }
        if (SYSTEM_ADMIN_ROLE_CODE.equals(user.getCurrentRole())) {
            return true;
        }
        return user.getPermissions() != null && user.getPermissions().contains(CSSD_EDIT_PERMISSION);
    }

    private Long parseGroupBizId(String groupNo) {
        if (!TextUtil.hasText(groupNo) || !groupNo.chars().allMatch(Character::isDigit)) {
            return null;
        }
        try {
            return Long.parseLong(groupNo.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private CssdDemandVO toVo(BizCssdDemand d) {
        CssdDemandVO vo = new CssdDemandVO();
        vo.setId(d.getId());
        vo.setDemandGroupNo(d.getDemandGroupNo());
        vo.setApplyId(d.getApplyId());
        vo.setApplyNo(d.getApplyNo());
        vo.setAdmissionId(d.getAdmissionId());
        vo.setPatientId(d.getPatientId());
        vo.setPatientName(d.getPatientName());
        vo.setDeptId(d.getDeptId());
        vo.setDeptName(d.getDeptName());
        vo.setOperationRoom(d.getOperationRoom());
        vo.setPlannedOperationName(d.getPlannedOperationName());
        vo.setPlannedStartTime(d.getPlannedStartTime());
        vo.setTemplateId(d.getTemplateId());
        vo.setTemplateCode(d.getTemplateCode());
        vo.setPackName(d.getPackName());
        vo.setQty(d.getQty());
        vo.setPackId(d.getPackId());
        vo.setPackNo(d.getPackNo());
        vo.setStatus(d.getStatus());
        vo.setStatusText(CssdDemandStatusEnum.getLabel(d.getStatus()));
        vo.setDeliveryType(d.getDeliveryType());
        vo.setDeliveryTypeText(CssdDeliveryTypeEnum.getLabel(d.getDeliveryType()));
        vo.setPrepBy(d.getPrepBy());
        vo.setPrepTime(d.getPrepTime());
        vo.setIssueBy(d.getIssueBy());
        vo.setIssueTime(d.getIssueTime());
        vo.setSignBy(d.getSignBy());
        vo.setSignTime(d.getSignTime());
        vo.setReceiveBy(d.getReceiveBy());
        vo.setReceiveTime(d.getReceiveTime());
        vo.setCancelReason(d.getCancelReason());
        vo.setRemark(d.getRemark());
        return vo;
    }
}
