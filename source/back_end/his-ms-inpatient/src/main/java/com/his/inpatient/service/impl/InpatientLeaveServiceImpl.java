package com.his.inpatient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.constant.SystemConfigKeyConst;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.*;
import com.his.common.exception.BusinessException;
import com.his.common.util.DateFormats;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.inpatient.dto.InpatientLeaveDTO;
import com.his.inpatient.entity.BizInpatientLeave;
import com.his.inpatient.mapper.BizInpatientLeaveMapper;
import com.his.inpatient.service.InpatientLeaveService;
import com.his.inpatient.vo.InpatientLeaveVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.his.spi.dto.SignCommandDTO;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.EmrSignatureFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.SysMessageService;
import com.his.common.utils.UserUtils;
import com.his.spi.vo.EmployeeBriefVO;
import com.his.spi.vo.SignatureVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 住院患者请假离院服务实现（申请 → 医师审批签名 → 离院/回院登记，逾期未销假催办）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InpatientLeaveServiceImpl extends ServiceImpl<BizInpatientLeaveMapper, BizInpatientLeave> implements InpatientLeaveService {
    private static final int REASON_MAX = 500;
    private static final int DEST_MAX = 200;
    private static final int NAME_MAX = 50;
    private static final int PHONE_MAX = 20;
    private static final int ADVICE_MAX = 1000;
    /**
     * 配置缺失时的兜底上限（小时）。宁可保守，也不回落成「无上限」。
     */
    private static final int MAX_HOURS_FALLBACK = 72;
    /**
     * 预计返回时间后的登记宽限（分钟）：护士站销假登记本身有延迟，踩点即催会产生大量误报。
     */
    private static final int OVERDUE_GRACE_MINUTES = 15;
    /**
     * 同一护士对同一张逾期单的催办节流（小时）：患者可能长时间联系不上，按固定间隔重复提醒而非每轮扫描刷屏。
     */
    private static final int OVERDUE_REMIND_HOURS = 2;
    private static final int OVERDUE_SCAN_LIMIT = 200;
    /**
     * 逾期催办紧急度。全站 urgent 留给危急值，护理核实类用 warning（同急诊超时催办口径）。
     */
    private static final String OVERDUE_SEVERITY = "warning";
    private static final DateTimeFormatter MINUTE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final ObjectMapper MESSAGE_MAPPER = new ObjectMapper();
    private final DeptScopeService deptScopeService;
    private final BizInpatientLeaveMapper bizInpatientLeaveMapper;
    private final RedisSequenceService redisSequenceService;
    private final EmrSignatureFacadeService emrSignatureService;
    private final SystemFacadeService systemFacadeService;
    private final SysMessageService sysMessageService;

    // 查询

    private static LocalDateTime parse(String text) {
        if (text == null || text.isEmpty()) {
            return LocalDateTime.MIN;
        }
        return LocalDateTime.parse(text.length() > 19 ? text.substring(0, 19) : text,
                DateFormats.DATETIME);
    }

    // 填写 / 审批 / 取消 / 打印

    @Override
    public PageResult<InpatientLeaveVO.Row> listPage(InpatientLeaveDTO.PageQuery query) {
        Page<InpatientLeaveVO.Row> page = new Page<>(query.getPageNum(), query.getPageSize());
        List<Long> deptIds = scopedDeptIds(query.getDeptId());
        List<InpatientLeaveVO.Row> records = bizInpatientLeaveMapper.selectLeavePage(page,
                TextUtil.trimToNull(query.getKeyword()), query.getLeaveType(), query.getLeaveStatus(),
                TimeUtil.dayStart(query.getStartDate()), TimeUtil.dayEnd(query.getEndDate()), query.getDeptId(), deptIds);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public InpatientLeaveVO.Detail getDetailById(Long id) {
        // 详情同样是数据范围内的东西：联系电话、医师意见都在里面，读侧必须收口
        InpatientLeaveVO.Detail detail = bizInpatientLeaveMapper.selectLeaveDetail(id, scopedDeptIds(null));
        if (detail == null) {
            throw new BusinessException("请假单不存在、已删除，或不在当前岗位的数据范围内");
        }
        applyActions(detail);
        return detail;
    }

    // 内部

    @Override
    public InpatientLeaveVO.Base base(Long admissionId) {
        InpatientLeaveVO.Base base = bizInpatientLeaveMapper.selectAdmissionBase(admissionId);
        if (base == null) {
            throw new BusinessException("住院记录不存在");
        }
        return base;
    }

    @Override
    public List<InpatientLeaveVO.Inpatient> inpatients(String keyword, Integer limit) {
        int n = limit == null || limit <= 0 ? 200 : Math.min(limit, 200);
        return bizInpatientLeaveMapper.selectInpatientCandidates(TextUtil.trimToNull(keyword), scopedDeptIds(null), n);
    }

    @Override
    public InpatientLeaveVO.Stats stats() {
        InpatientLeaveVO.Stats stats = bizInpatientLeaveMapper.selectStats(scopedDeptIds(null));
        return stats == null ? new InpatientLeaveVO.Stats() : stats;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long upsert(InpatientLeaveDTO.Upsert dto) {
        InpatientLeaveVO.Base snapshot = bizInpatientLeaveMapper.selectAdmissionBase(dto.getAdmissionId());
        if (snapshot == null) {
            throw new BusinessException("住院记录不存在");
        }
        if (!Objects.equals(snapshot.getAdmitStatus(), AdmitStatusEnum.IN_HOSPITAL.getCode())) {
            throw new BusinessException("患者已不在院，不能填写请假单（请假必须发生在住院期间）");
        }
        LocalDateTime expectedLeave = TimeUtil.toSeconds(dto.getExpectedLeaveTime());
        LocalDateTime expectedReturn = TimeUtil.toSeconds(dto.getExpectedReturnTime());
        if (expectedLeave.isAfter(expectedReturn)) {
            throw new BusinessException("预计离院时间不能晚于预计返回时间");
        }
        // 注意：Base.admitTime 是 SQL DATE_FORMAT 出的字符串，必须先 parse 才能与时间比较
        LocalDateTime admitTime = TextUtil.hasText(snapshot.getAdmitTime()) ? parse(snapshot.getAdmitTime()) : null;
        if (admitTime != null && expectedLeave.isBefore(TimeUtil.toSeconds(admitTime))) {
            throw new BusinessException("预计离院时间不能早于入院时间（人还没入院就开始请假是编造事实）");
        }
        long hours = java.time.Duration.between(expectedLeave, expectedReturn).toHours();
        long maxHours = resolveMaxHours();
        if (hours > maxHours) {
            throw new BusinessException("单次请假时长 " + hours + " 小时超过上限 " + maxHours
                    + " 小时（系统参数 inpatient.leave.max_hours）；「请假外出」不得变成变相出院，请改期或走出院流程");
        }
        // 同一住院同一时间只允许一条待审批申请（防止重复提交）；已批准的历史备案不占用新申请
        List<BizInpatientLeave> actives = selectActiveLeaves(dto.getAdmissionId());

        BizInpatientLeave leave;
        boolean isNew = dto.getId() == null;
        if (isNew) {
            if (!actives.isEmpty()) {
                BizInpatientLeave active = actives.get(0);
                throw new BusinessException("该患者已有一张待审批的请假单（" + active.getLeaveNo() + "），审批或取消后再申请");
            }
            leave = new BizInpatientLeave();
            leave.setLeaveNo(redisSequenceService.generateInpatientLeaveNo());
            leave.setAdmissionId(dto.getAdmissionId());
            leave.setLeaveStatus(LeaveStatusEnum.PENDING.getCode());
            leave.setSignStatus(ObjectSignStatusEnum.UNSIGNED.getCode());
            leave.setPrintCount(0);
        } else {
            leave = requireLeave(dto.getId());
            if (!Objects.equals(leave.getAdmissionId(), dto.getAdmissionId())) {
                throw new BusinessException("请假单不允许改挂到另一次住院");
            }
            if (!Objects.equals(LeaveStatusEnum.PENDING.getCode(), leave.getLeaveStatus())) {
                throw new BusinessException(LeaveStatusEnum.getLabel(leave.getLeaveStatus(), "—")
                        + "的请假单不能修改；已批准的单如患方不再外出，请走「取消」");
            }
        }

        // 一般项目一律取服务端快照，不采信前端
        leave.setPatientId(snapshot.getPatientId());
        leave.setPatientName(snapshot.getPatientName());
        leave.setPatientNo(TextUtil.cutToNull(snapshot.getPatientNo(), 32));
        leave.setGender(snapshot.getGender());
        leave.setAge(snapshot.getAge());
        leave.setDeptId(snapshot.getDeptId());
        leave.setDeptName(TextUtil.cutToNull(snapshot.getDeptName(), 100));
        leave.setWardName(TextUtil.cutToNull(snapshot.getWardName(), 64));
        leave.setBedNo(TextUtil.cutToNull(snapshot.getBedNo(), 16));
        leave.setAdmissionNo(TextUtil.cutToNull(snapshot.getAdmissionNo(), 32));

        leave.setLeaveType(dto.getLeaveType());
        leave.setReason(TextUtil.cut(TextUtil.trimToNull(dto.getReason()), REASON_MAX));
        leave.setDestination(TextUtil.cut(TextUtil.trimToNull(dto.getDestination()), DEST_MAX));
        leave.setCompanionName(TextUtil.cut(TextUtil.trimToNull(dto.getCompanionName()), NAME_MAX));
        // 随行人关系码值白名单已由 DTO @AllowedValues 收口（web 入口 400；为空合法=不填）
        leave.setCompanionRelation(dto.getCompanionRelation());
        // 随行人电话：列表 VO 不出联系方式（AGENTS §5）、详情只出脱敏值，前端**无法原样回显明文**，
        // 于是编辑草稿时这一格必然是空的。若照旧强校验，用户点「编辑」什么都不改直接保存会 400
        // —— 现象像「编辑功能坏了」。口径：编辑时留空＝沿用原值（电话是必填项，没有「清空」语义）；
        // 新建时留空＝参数错误。
        // B-条件必填：编辑留空＝沿用原值，只有新建（原值也为空）才报错，DTO 注解表达不了这层分支，保留
        if (TextUtil.hasText(dto.getCompanionPhone())) {
            leave.setCompanionPhone(TextUtil.cut(dto.getCompanionPhone().trim(), PHONE_MAX));
        } else if (!TextUtil.hasText(leave.getCompanionPhone())) {
            throw new BusinessException("随行人联系电话不能为空");
        }
        leave.setExpectedLeaveTime(expectedLeave);
        leave.setExpectedReturnTime(expectedReturn);
        if (isNew) {
            leave.setApplyTime(TimeUtil.nowSeconds());
            CurrentUser operatorUser = UserUtils.getCurrentUser();
            if (operatorUser == null) {
                throw new BusinessException("当前用户信息不存在");
            }
            leave.setApplyBy(TextUtil.cutToNull(operatorUser.getRealName(), 64));
        }
        leave.setRemark(TextUtil.cutToNull(dto.getRemark(), REASON_MAX));
        saveLeave(leave, isNew);
        return leave.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(InpatientLeaveDTO.Approve dto, String pin) {
        BizInpatientLeave leave = requireLeave(dto.getId());
        if (!Objects.equals(LeaveStatusEnum.PENDING.getCode(), leave.getLeaveStatus())) {
            throw new BusinessException("只有「待审批」的请假单能审批，当前为「"
                    + LeaveStatusEnum.getLabel(leave.getLeaveStatus(), "—") + "」");
        }
        // 审批必须患者在院：人已出院再批一张外出单是编造医疗行为
        InpatientLeaveVO.Base snapshot = bizInpatientLeaveMapper.selectAdmissionBase(leave.getAdmissionId());
        if (snapshot == null || !Objects.equals(snapshot.getAdmitStatus(), AdmitStatusEnum.IN_HOSPITAL.getCode())) {
            throw new BusinessException("患者已不在院，不能审批请假单（请假必须发生在住院期间）");
        }
        assertDeptAccessible(leave.getDeptId());

        // 落款人 = 当前登录职工：批准/拒绝都是医疗决定，责任主体不许前端冒充
        CurrentUser currentUser = UserUtils.getCurrentUser();
        if (currentUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        Long me = currentUser.getEmployeeId();
        String myName = currentUser.getRealName();
        if (me == null || !TextUtil.hasText(myName)) {
            throw new BusinessException("当前登录账号未绑定员工档案，无法以医师身份审批");
        }
        // 审批是医疗决定：落款必须是在岗医师；护理岗只做申请登记，不能以医师身份批准/拒绝
        if (!systemFacadeService.hasStaffType(me, StaffTypeEnum.DOCTOR.getCode())) {
            throw new BusinessException("只有在岗医师可审批请假单，护理岗位不能以医师身份审批");
        }

        boolean contentSaved = false;
        if (Boolean.TRUE.equals(dto.getAllow())) {
            // ①条件必填：仅批准分支必填，@NotNull 会把合法的拒绝请求挡成 400
            String advice = TextUtil.requireTrimmed(dto.getDoctorAdvice(), "批准必须填写医师意见（病情评估：是否允许外出、外出期间注意事项）");
            // 医师意见＋审批医师必须**先落库**再签名：provider 的 load() 是从库里读记录算摘要的，
            // 先签名后落库会让「批的是什么、谁批的」在签名那一刻是空值，事后验签必报内容已变更。
            // （同 sql/161：那里 doctorName 在签发前已在库且强制同一个人，所以天然不会漂）
            leave.setDoctorAdvice(TextUtil.cut(advice, ADVICE_MAX));
            leave.setRejectReason(null);
            leave.setDoctorId(me);
            leave.setDoctorName(TextUtil.cut(myName, NAME_MAX));
            // 审批守卫下沉到 WHERE 才原子：读单与落库之间的窗口里状态可能被并发审批/取消改写，
            // 整行覆盖会冲掉他人结果（读-判-写竞态），rows==0 说明已不是待审批
            int contentRows = bizInpatientLeaveMapper.update(leave, new LambdaUpdateWrapper<BizInpatientLeave>()
                    .eq(BizInpatientLeave::getId, leave.getId())
                    .eq(BizInpatientLeave::getLeaveStatus, LeaveStatusEnum.PENDING.getCode()));
            if (contentRows == 0) {
                throw new BusinessException("只有「待审批」的请假单能审批，当前状态已被并发修改（可能刚被他人审批/取消），请刷新后重试");
            }
            contentSaved = true;

            // 批准即电子签名：签名失败随审批事务回滚，不允许「批了但没签名」的中间态
            SignCommandDTO cmd = new SignCommandDTO();
            cmd.setBizType(SignBizTypeEnum.INPATIENT_LEAVE.getCode());
            cmd.setBizId(leave.getId());
            cmd.setSignScene(SignSceneEnum.LEAVE_APPROVE.getCode());
            cmd.setSignerId(me);
            cmd.setSignerName(myName);
            cmd.setSignerDeptId(currentUser.getDeptId());
            cmd.setSignerDeptName(currentUser.getDeptName());
            cmd.setSignerTitle(TextUtil.cutToNull(bizInpatientLeaveMapper.selectEmployeeTitle(me), 50));
            cmd.setClientIp(dto.getClientIp());
            cmd.setRemark("住院请假单审批（" + InpatientLeaveTypeEnum.getLabel(leave.getLeaveType(), "—") + "）");
            // PIN 走签名域校验：明文只在这一层流过，不落库、不进日志
            cmd.setPin(pin);
            try {
                SignatureVO sig = emrSignatureService.sign(cmd);
                // 锚点三件套必须在这里一起写：provider 的 applySignAnchor 已把 sign_status 置 1，
                // 但下面还要用**签名前读出的实体**整行 updateById，漏写就把它冲回 0（签名失效、单据像没锁）。
                leave.setSignStatus(ObjectSignStatusEnum.SIGNED.getCode());
                leave.setSignId(sig.getId());
                leave.setSignedTime(sig.getSignedTime() == null ? null
                        : TimeUtil.toSeconds(sig.getSignedTime()));
            } catch (BusinessException e) {
                throw new BusinessException("请假单审批签名失败（" + leave.getLeaveNo() + "）：" + e.getMessage());
            }
            leave.setLeaveStatus(LeaveStatusEnum.APPROVED.getCode());
        } else {
            leave.setLeaveStatus(LeaveStatusEnum.REJECTED.getCode());
            // ①条件必填：仅拒绝分支必填理由，@NotNull 会把合法的批准请求挡成 400
            leave.setRejectReason(TextUtil.cut(TextUtil.requireTrimmed(dto.getRejectReason(), "拒绝必须填写理由（写清病情为什么不允许外出）"), REASON_MAX));
            leave.setDoctorAdvice(TextUtil.cutToNull(dto.getDoctorAdvice(), ADVICE_MAX));
            leave.setDoctorId(me);
            leave.setDoctorName(TextUtil.cut(myName, NAME_MAX));
        }
        leave.setApproveTime(TimeUtil.nowSeconds());
        // contentSaved 分支已写过一次，这里补写状态/时间；幂等无害
        // 终写同样以「仍是待审批」为 WHERE 守卫：签名窗口里被并发改写则整行覆盖会冲掉他人结果，rows==0 兜底
        int rows = bizInpatientLeaveMapper.update(leave, new LambdaUpdateWrapper<BizInpatientLeave>()
                .eq(BizInpatientLeave::getId, leave.getId())
                .eq(BizInpatientLeave::getLeaveStatus, LeaveStatusEnum.PENDING.getCode()));
        if (rows == 0) {
            throw new BusinessException("只有「待审批」的请假单能审批，当前状态已被并发修改（可能刚被他人审批/取消），请刷新后重试");
        }
        if (contentSaved) {
            log.info("住院请假单已批准并电子签名 leaveNo={} signId={}", leave.getLeaveNo(), leave.getSignId());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(InpatientLeaveDTO.Cancel dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizInpatientLeave leave = requireLeave(dto.getId());
        if (!Objects.equals(LeaveStatusEnum.PENDING.getCode(), leave.getLeaveStatus())
                && !Objects.equals(LeaveStatusEnum.APPROVED.getCode(), leave.getLeaveStatus())) {
            throw new BusinessException("只有「待审批/已批准」的请假单能取消，当前为「"
                    + LeaveStatusEnum.getLabel(leave.getLeaveStatus(), "—") + "」");
        }
        assertDeptAccessible(leave.getDeptId());
        leave.setLeaveStatus(LeaveStatusEnum.CANCELLED.getCode());
        leave.setCancelReason(TextUtil.cut(TextUtil.trimToNull(dto.getCancelReason()), REASON_MAX));
        leave.setCancelBy(TextUtil.cutToNull(operatorUser.getRealName(), 64));
        leave.setCancelTime(TimeUtil.nowSeconds());
        saveLeave(leave, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void checkOut(InpatientLeaveDTO.CheckOut dto) {
        BizInpatientLeave leave = requireLeave(dto.getId());
        if (!Objects.equals(LeaveStatusEnum.APPROVED.getCode(), leave.getLeaveStatus())) {
            throw new BusinessException("只有「已批准」的请假单能登记离院，当前为「"
                    + LeaveStatusEnum.getLabel(leave.getLeaveStatus(), "—") + "」");
        }
        assertDeptAccessible(leave.getDeptId());
        // 离院登记发生在患者出门前：人仍在院，已出院的单不能再补登记外出
        InpatientLeaveVO.Base snapshot = bizInpatientLeaveMapper.selectAdmissionBase(leave.getAdmissionId());
        if (snapshot == null || !Objects.equals(snapshot.getAdmitStatus(), AdmitStatusEnum.IN_HOSPITAL.getCode())) {
            throw new BusinessException("患者已不在院，不能登记离院");
        }
        leave.setActualLeaveTime(dto.getActualLeaveTime() == null ? TimeUtil.nowSeconds() : dto.getActualLeaveTime());
        leave.setRemark(TextUtil.cutToNull(dto.getRemark(), REASON_MAX));
        leave.setLeaveStatus(LeaveStatusEnum.LEFT_HOSPITAL.getCode());
        saveLeave(leave, false);
        log.info("住院请假单已登记离院 leaveNo={} actualLeaveTime={}", leave.getLeaveNo(), leave.getActualLeaveTime());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void checkIn(InpatientLeaveDTO.CheckIn dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizInpatientLeave leave = requireLeave(dto.getId());
        if (!Objects.equals(LeaveStatusEnum.LEFT_HOSPITAL.getCode(), leave.getLeaveStatus())) {
            throw new BusinessException("只有「已离院」的请假单能登记回院，当前为「"
                    + LeaveStatusEnum.getLabel(leave.getLeaveStatus(), "—") + "」");
        }
        assertDeptAccessible(leave.getDeptId());
        leave.setActualReturnTime(dto.getActualReturnTime() == null ? TimeUtil.nowSeconds() : dto.getActualReturnTime());
        leave.setReturnNote(TextUtil.cutToNull(dto.getReturnNote(), REASON_MAX));
        leave.setReturnBy(TextUtil.cutToNull(operatorUser.getRealName(), 64));
        leave.setLeaveStatus(LeaveStatusEnum.RETURNED.getCode());
        saveLeave(leave, false);
        log.info("住院请假单已回院销假 leaveNo={} actualReturnTime={}", leave.getLeaveNo(), leave.getActualReturnTime());
        // 回院销假即逾期核实的终态：关掉本轮之前投给护理岗的催办待办。消息联动失败不回滚销假。
        try {
            sysMessageService.closeTodoByBiz(BizTypeEnum.LEAVE_OVERDUE.getType(), leave.getId(),
                    MessageHandleStatusEnum.PROCESSED.getCode());
        } catch (Exception e) {
            log.warn("回院销假后关闭逾期催办待办失败 leaveNo={}：{}", leave.getLeaveNo(), e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void print(InpatientLeaveDTO.Print dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizInpatientLeave leave = requireLeave(dto.getId());
        if (!Objects.equals(LeaveStatusEnum.APPROVED.getCode(), leave.getLeaveStatus())) {
            throw new BusinessException("只有「已批准」的请假单能打印备案单");
        }
        leave.setPrinterName(operatorUser.getRealName());
        leave.setPrintCount(NumUtil.orDefault(leave.getPrintCount(), 0) + 1);
        leave.setLastPrintTime(TimeUtil.nowSeconds());
        saveLeave(leave, false);
    }

    @Override
    public int scanOverdueLeaves() {
        LocalDateTime now = TimeUtil.nowSeconds();
        LocalDateTime threshold = now.minusMinutes(OVERDUE_GRACE_MINUTES);
        // 只扫「已离院」：已批准未出门、已返回/取消/拒绝的单都不存在逾期未归
        List<BizInpatientLeave> overdue = bizInpatientLeaveMapper.selectList(new LambdaQueryWrapper<BizInpatientLeave>()
                .eq(BizInpatientLeave::getLeaveStatus, LeaveStatusEnum.LEFT_HOSPITAL.getCode())
                .isNotNull(BizInpatientLeave::getExpectedReturnTime)
                .lt(BizInpatientLeave::getExpectedReturnTime, threshold)
                .orderByAsc(BizInpatientLeave::getExpectedReturnTime)
                .last("LIMIT " + OVERDUE_SCAN_LIMIT));
        int pushed = 0;
        for (BizInpatientLeave leave : overdue) {
            try {
                pushed += remindOverdue(leave, now);
            } catch (Exception e) {
                log.error("[请假逾期] 单据 {} 催办失败：{}", leave.getLeaveNo(), e.getMessage(), e);
            }
        }
        return pushed;
    }

    /**
     * 给患者科室的在岗护理岗（护士/护士长）逐人投逾期核实待办，同一人同一单在节流窗内不重发。
     * 按科室岗位收口，不按权限码全医院广播；科室无护理岗时只记日志，不把待办堆给管理员。
     */
    private int remindOverdue(BizInpatientLeave leave, LocalDateTime now) {
        List<EmployeeBriefVO> nurses = systemFacadeService.listActiveEmployeesByPost(
                leave.getDeptId(), StaffTypeEnum.NURSE.getCode(), null);
        if (nurses == null || nurses.isEmpty()) {
            log.warn("[请假逾期] 单据 {} 科室 {} 无在岗护理岗，核实待办无接收人", leave.getLeaveNo(), leave.getDeptId());
            return 0;
        }
        // 展示用「距预计返回的真实时长」：宽限只决定扫描门槛（见 scanOverdueLeaves 的 threshold），
        // 催办一旦发出，再把宽限从分钟数里扣掉会让护士低估患者实际在外时间（如应返回 40 分钟前却显示 25）。
        long overdueMinutes = Math.max(0,
                Duration.between(leave.getExpectedReturnTime(), now).toMinutes());
        String expectedReturnText = leave.getExpectedReturnTime().format(MINUTE_FMT);
        String location = TextUtil.hasText(leave.getBedNo()) ? leave.getBedNo() + " " : "";
        String title = "请假逾期未归：" + leave.getPatientName();
        String content = location + "患者" + leave.getPatientName()
                + (TextUtil.hasText(leave.getAdmissionNo()) ? "（住院号 " + leave.getAdmissionNo() + "）" : "")
                + "请假单 " + leave.getLeaveNo() + " 应于 " + expectedReturnText
                + " 返回，已超 " + overdueMinutes + " 分钟未登记回院，请核实并登记回院。";
        String payload = overduePayload(leave, expectedReturnText, overdueMinutes);

        // 同一员工可能挂多条护理岗位，按员工去重，避免一人收多条相同待办
        Map<Long, String> receivers = new LinkedHashMap<>();
        for (EmployeeBriefVO nurse : nurses) {
            if (nurse.getId() != null) {
                receivers.putIfAbsent(nurse.getId(), nurse.getEmpName());
            }
        }
        int pushed = 0;
        for (Map.Entry<Long, String> receiver : receivers.entrySet()) {
            Long receiverId = receiver.getKey();
            if (sysMessageService.sentWithinHours(BizTypeEnum.LEAVE_OVERDUE.getType(), leave.getId(),
                    receiverId, OVERDUE_SEVERITY, OVERDUE_REMIND_HOURS)) {
                continue;
            }
            boolean sent = sysMessageService.sendSystemMessage(receiverId, receiver.getValue(), title, content,
                    BizTypeEnum.LEAVE_OVERDUE.getType(), leave.getId(), OVERDUE_SEVERITY, payload,
                    MessageHandleStatusEnum.PENDING.getCode());
            if (sent) {
                pushed++;
            }
        }
        return pushed;
    }

    private String overduePayload(BizInpatientLeave leave, String expectedReturnText, long overdueMinutes) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            // 雪花 id 走字符串，前端 JSON number 会丢精度（同急诊升级 payload 口径）
            payload.put("patientId", leave.getPatientId() == null ? null : leave.getPatientId().toString());
            payload.put("patientName", leave.getPatientName());
            payload.put("admissionNo", leave.getAdmissionNo());
            payload.put("wardName", leave.getWardName());
            payload.put("bedNo", leave.getBedNo());
            payload.put("deptName", leave.getDeptName());
            payload.put("leaveNo", leave.getLeaveNo());
            payload.put("expectedReturnTime", expectedReturnText);
            payload.put("overdueMinutes", overdueMinutes + " 分钟");
            return MESSAGE_MAPPER.writeValueAsString(payload);
        } catch (Exception e) {
            log.warn("[请假逾期] 单据 {} 负载序列化失败：{}", leave.getLeaveNo(), e.getMessage());
            return null;
        }
    }

    private List<BizInpatientLeave> selectActiveLeaves(Long admissionId) {
        return bizInpatientLeaveMapper.selectList(new LambdaQueryWrapper<BizInpatientLeave>()
                .eq(BizInpatientLeave::getAdmissionId, admissionId)
                .eq(BizInpatientLeave::getLeaveStatus, LeaveStatusEnum.PENDING.getCode())
                .orderByDesc(BizInpatientLeave::getId)
                .last("LIMIT 5"));
    }

    private BizInpatientLeave requireLeave(Long id) {
        BizInpatientLeave leave = id == null ? null : bizInpatientLeaveMapper.selectById(id);
        if (leave == null) {
            throw new BusinessException("请假单不存在或已删除");
        }
        return leave;
    }

    /**
     * 单次请假时长上限：系统参数缺失/非法回落 72，不回落成「无上限」
     */
    private long resolveMaxHours() {
        String configValue = systemFacadeService.findConfigValue(SystemConfigKeyConst.INPATIENT_LEAVE_MAX_HOURS);
        if (!TextUtil.hasText(configValue)) {
            log.warn("未配置 {}，请假时长上限按兜底值 {} 小时", SystemConfigKeyConst.INPATIENT_LEAVE_MAX_HOURS, MAX_HOURS_FALLBACK);
            return MAX_HOURS_FALLBACK;
        }
        try {
            int hours = Integer.parseInt(configValue.trim());
            if (hours <= 0) {
                log.warn("配置 {} = {} 非法（必须为正数），按兜底值 {} 小时", SystemConfigKeyConst.INPATIENT_LEAVE_MAX_HOURS, configValue, MAX_HOURS_FALLBACK);
                return MAX_HOURS_FALLBACK;
            }
            return hours;
        } catch (NumberFormatException e) {
            log.warn("配置 {} = {} 不是数字，按兜底值 {} 小时", SystemConfigKeyConst.INPATIENT_LEAVE_MAX_HOURS, configValue, MAX_HOURS_FALLBACK);
            return MAX_HOURS_FALLBACK;
        }
    }

    /**
     * 动作可用性全部由后端给出，前端不自判状态（同转科/输血口径）
     */
    private void applyActions(InpatientLeaveVO.Detail d) {
        Integer st = d.getLeaveStatus();
        boolean pending = Objects.equals(LeaveStatusEnum.PENDING.getCode(), st);
        boolean approved = Objects.equals(LeaveStatusEnum.APPROVED.getCode(), st);
        boolean leftHospital = Objects.equals(LeaveStatusEnum.LEFT_HOSPITAL.getCode(), st);
        d.setCanEdit(pending);
        d.setCanApprove(pending);
        d.setCanCancel(pending || approved);
        d.setCanPrint(approved);
        d.setCanCheckOut(approved);
        d.setCanCheckIn(leftHospital);
    }

    private void assertDeptAccessible(Long deptId) {
        if (!deptScopeService.canAccessDept(deptId)) {
            throw new BusinessException("该请假单所属科室不在当前岗位的数据范围内");
        }
    }

    /**
     * 返回 null=不受限；非空=收口科室集合（显式 deptId 由 DeptScopeProvider 校验越权）。
     *
     * <p><b>空授权要用哨兵</b>：受限但一个科室都没配时若直接返回空集合，动态 SQL 会拼出
     * {@code dept_id IN ()}，MySQL 报语法错误被兜成 500 —— 看上去像后端挂了，其实是「什么都看不到」。
     */
    private List<Long> scopedDeptIds(Long requestedDeptId) {
        Long resolved = deptScopeService.resolveDeptId(requestedDeptId);
        if (resolved != null) {
            return null;
        }
        Set<Long> allowed = deptScopeService.allowedDeptIds();
        if (allowed == null) {
            return null;
        }
        return allowed.isEmpty() ? List.of(-1L) : List.copyOf(allowed);
    }

    private void saveLeave(BizInpatientLeave leave, boolean isNew) {
        if (isNew) {
            bizInpatientLeaveMapper.insert(leave);
        } else {
            bizInpatientLeaveMapper.updateById(leave);
        }
    }

}
