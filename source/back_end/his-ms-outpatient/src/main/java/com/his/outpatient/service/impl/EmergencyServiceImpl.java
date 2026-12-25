package com.his.outpatient.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.outpatient.dto.*;
import com.his.outpatient.entity.*;
import com.his.outpatient.entity.Queue;
import com.his.common.enums.*;
import com.his.outpatient.mapper.*;
import com.his.outpatient.service.EmergencyService;
import com.his.outpatient.service.DutyRosterService;
import com.his.outpatient.service.OpdLogStatusService;
import com.his.outpatient.trigger.EmergencyStaleCloseJob;
import com.his.outpatient.support.EmergencyObservationPolicy;
import com.his.outpatient.support.EmergencyWaitPolicy;
import com.his.common.support.EmergencyMewsRules;
import com.his.common.support.EmergencyTriageRules;
import com.his.common.support.WardAdmissionPolicy;
import com.his.outpatient.vo.*;
import com.his.common.base.PageResult;
import com.his.common.enums.EmergencyAssignTypeEnum;
import com.his.common.enums.EmergencyStatusEnum;
import com.his.common.enums.EmergencyTriageLevelEnum;
import com.his.common.enums.YesOrNoEnum;
import com.his.common.exception.BusinessException;
import com.his.spi.service.RedisSequenceService;
import com.his.common.support.EmpTitleCode;
import com.his.common.util.ShiftCoverUtil;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.spi.dto.InpatientAdmitDTO;
import com.his.spi.dto.EmergencyPatientCreateDTO;
import com.his.spi.dto.FeeBookDTO;
import com.his.spi.service.ChargeFacadeService;
import com.his.common.support.EmergencyConsultFeePolicy;
import com.his.common.support.TitleTierMapping;
import com.his.spi.vo.PolicyPriceVO;
import com.his.spi.service.PatientFacadeService;
import com.his.spi.service.InpatientFacadeService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.PatientMasterVO;
import com.his.spi.vo.BedVO;
import com.his.spi.vo.WardVO;
import com.his.spi.vo.DeptBriefVO;
import com.his.spi.vo.EmployeeBriefVO;
import com.his.spi.vo.StaffScheduleBriefVO;
import com.his.spi.vo.UserBriefVO;
import com.his.common.enums.BizTypeEnum;
import com.his.spi.service.DeptScopeService;
import com.his.common.constant.SystemConfigKeyConst;
import com.his.spi.vo.DutyOfficerBriefVO;
import com.his.spi.service.SysMessageService;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmergencyServiceImpl extends ServiceImpl<EmergencyMapper, Emergency> implements EmergencyService {

    /**
     * 候诊是否超时的判定式（读时算，不落列）。target_see_minutes 为 NULL 的存量行按未定级时限收口。
     */
    private static final String OVERDUE_SQL = "admission_time IS NOT NULL AND TIMESTAMPDIFF(MINUTE, admission_time, NOW()) > IFNULL(target_see_minutes, {0})";

    /**
     * 留观已超该小时数（读时算，不落列）；状态=3 的收口写在各处 wrapper 里，本式只管时间
     */
    private static final String OBS_OVER_SQL = "TIMESTAMPDIFF(HOUR, observation_start_time, NOW()) >= {0}";

    /**
     * 待复评判定式（读时算，不落列）：候诊中 ∧ 入急诊已超过应接诊时限 ∧
     * 距上次复评（从未复评则从入急诊算）又已经过一个时限。
     * <p>分诊规范的原话是「候诊时间超过 X 后，应再次进行评估及分级」——所以两个条件都要：
     * 只判「超时」会催已经复评过的人，只判「复评间隔」会漏掉从没复评过的人。
     */
    private static final String REEVAL_DUE_SQL = "emergency_status = 1 "
            + "AND TIMESTAMPDIFF(MINUTE, admission_time, NOW()) > IFNULL(target_see_minutes, {0}) "
            + "AND (last_reeval_time IS NULL OR TIMESTAMPDIFF(MINUTE, last_reeval_time, NOW()) >= IFNULL(target_see_minutes, {0}))";

    /**
     * 队列行已由日终结转定性的状态：已失效。
     *
     * <p>这种队列行属于「昨天那一次就诊」，今天再把它拉回候诊中/就诊中，
     * 会让已经出过的日结口径（未就诊率、退号率）跟着翻账。
     */
    private static final Set<Integer> SETTLED_QUEUE_STATUS = Set.of(QueueStatusEnum.EXPIRED.getCode());

    /**
     * 挂号单已由日终结转定性的状态：爽约、未就诊 —— 同 {@link #SETTLED_QUEUE_STATUS}，不再回写。
     */
    private static final Set<Integer> SETTLED_APPOINT_STATUS = Set.of(
            AppointStatusEnum.NO_SHOW.getCode(), AppointStatusEnum.UNVISITED.getCode());

    // 无人可发待办时的兜底接收人（用户名或员工ID）的 key 收口在 SystemConfigConstKey.EMERGENCY_WAIT_FALLBACK_RECEIVER

    /**
     * 系统管理员角色编码（sys_role.role_code）。超管为应急处置持有业务权限码，
     * 但它不是临床处置岗：兜底接收人一旦解析成它，待办只会在信息科收件箱里堆着——
     * 那边连「办结」所需的 portal:messages:edit 都没有，点了就是 403。
     */
    private static final String SYSTEM_ADMIN_ROLE_CODE = "10012";

    /**
     * 班次交班窗口：班次结束前 60 分钟起可提交（抢救没完也得先把责任过掉，不等到 16:00 整点）
     */
    private static final int SHIFT_HANDOVER_LEAD_MINUTES = 60;

    /**
     * 班次交班宽限：交完最后一个病人再点提交，别在 16:00 整点卡死
     */
    private static final int SHIFT_HANDOVER_GRACE_MINUTES = 30;

    private final QueueMapper queueMapper;

    private final EmergencyReevalMapper emergencyReevalMapper;

    private final AppointInfoMapper appointInfoMapper;

    private final EmergencyWaitPolicy waitPolicy;

    private final EmergencyObservationPolicy obsPolicy;

    private final SystemFacadeService systemFacadeService;

    /**
     * 当日总值班（全院协调兜底人）
     */
    private final DutyRosterService dutyRosterService;

    private final EmergencyHandoverMapper emergencyHandoverMapper;

    private final EmergencyHandoverItemMapper emergencyHandoverItemMapper;

    /**
     * 岗位排班（同模块直连）：缺班对账要按「这一班排了谁」反推，端口只提供"此刻谁在岗"，
     * 拿不到「近 N 天排过哪些班」，因此在模块内直接读排班事实表。
     */
    private final BizScheduleMapper bizScheduleMapper;

    private final RedisSequenceService redisSequenceService;

    private final PatientFacadeService patientFacadeService;
    private final InpatientFacadeService inpatientFacadeService;

    private final SysMessageService sysMessageService;

    private final DeptScopeService deptScopeService;

    private final com.his.spi.service.DutyRosterFacadeService dutyRosterFacadeService;

    private final com.his.spi.service.ClinicSourceFacadeService clinicSourceFacadeService;

    /**
     * 急诊诊查费记账/出账（先救治后付费：接诊记账、终态兜底出账，失败不拦流程）
     */
    private final ChargeFacadeService chargeFacadeService;

    private final com.his.spi.service.EmrApplyFacadeService emrApplyFacadeService;

    /**
     * 接诊医生职称码只读窄口（定价档位推导用）
     */
    private final SysEmployeeTitleMapper sysEmployeeTitleMapper;

    /** 就诊状态冗余列同步：急诊直录/接诊/离院之后必须跟着刷新 */
    private final OpdLogStatusService opdLogStatusService;

    /**
     * 滞留候诊收口（急诊单跨日没人动时自动转离院）。进页面顺手跑，10 分钟最多一次。
     */
    private final EmergencyStaleCloseJob emergencyStaleCloseJob;

    @Override
    public PageResult<BizEmergencyVO> listPage(EmergencyQueryDTO queryDTO) {
        // 顺手补跑一次滞留收口：进程停过夜时定时任务不会补历史，靠这次兜住。
        // 不放在 getStats 里重复挂——大屏是 stats + list 两个接口一起拉，挂一处就够。
        emergencyStaleCloseJob.ensureClosed();
        LambdaQueryWrapper<Emergency> wrapper = new LambdaQueryWrapper<>();
        List<Long> scoped = deptScopeService.scopedDeptIds(null);
        if (scoped != null) {
            wrapper.in(Emergency::getDeptId, scoped);
        }
        wrapper.eq(queryDTO.getTriageLevel() != null, Emergency::getTriageLevel, queryDTO.getTriageLevel())
                .eq(queryDTO.getEmergencyStatus() != null, Emergency::getEmergencyStatus, queryDTO.getEmergencyStatus())
                .and(TextUtil.hasText(queryDTO.getKeyword()), w -> w
                        .like(Emergency::getPatientName, queryDTO.getKeyword())
                        .or().like(Emergency::getEmergencyNo, queryDTO.getKeyword())
                        .or().like(Emergency::getChiefComplaint, queryDTO.getKeyword()));

        if (Boolean.TRUE.equals(queryDTO.getUnassignedOnly())) {
            // 待派单池 = 候诊中且没有接诊医生；这就是「急诊池」在本系统里的唯一口径
            wrapper.eq(Emergency::getEmergencyStatus, EmergencyStatusEnum.WAITING.getCode())
                    .isNull(Emergency::getDoctorId);
        }
        boolean mineOnly = Boolean.TRUE.equals(queryDTO.getMineOnly());
        if (mineOnly && Boolean.TRUE.equals(queryDTO.getUnassignedOnly())) {
            throw new BusinessException("「我的队列」与「待派单池」不能同时开启，请只保留一个");
        }
        if (mineOnly) {
            // 我的队列：登录态取人（不接受前端传 doctorId，API 直连也看不了别人的队列）。
            // 急诊医生工作站的两个 tab——「我的候诊」走这里，「待派单池」走上面，认领前不混在一个列表里
            Long meEmp = UserUtils.getCurrentUser() == null ? null : UserUtils.getCurrentUser().getEmployeeId();
            if (meEmp == null) {
                throw new BusinessException("当前账号未绑定员工，无法查询我的队列");
            }
            wrapper.eq(Emergency::getDoctorId, meEmp);
        }
        boolean overdueOnly = Boolean.TRUE.equals(queryDTO.getOverdueOnly());
        boolean reevalDueOnly = Boolean.TRUE.equals(queryDTO.getReevalDueOnly());
        boolean observationBoard = queryDTO.getObservationMinHours() != null;
        if (overdueOnly && observationBoard) {
            throw new BusinessException("「只看超时候诊」与「留观榜」不能同时开启，请只保留一个");
        }
        if (overdueOnly) {
            wrapper.eq(Emergency::getEmergencyStatus, EmergencyStatusEnum.WAITING.getCode())
                    .apply(OVERDUE_SQL, waitPolicy.deadlineMinutes(null));
        }
        // 待复评是「超时且又超一个时限没复评」：严格子集，与「只看超时」并行不冲突，
        // 但单独勾选时也要按最老的排最前（它和救火队列一样是催命榜）
        if (reevalDueOnly) {
            wrapper.apply(REEVAL_DUE_SQL, waitPolicy.deadlineMinutes(null));
        }
        if (observationBoard) {
            wrapper.eq(Emergency::getEmergencyStatus, EmergencyStatusEnum.OBSERVATION.getCode())
                    .apply(OBS_OVER_SQL, queryDTO.getObservationMinHours());
        }

        // 只看超时=救火队列、待复评=分诊台的催命榜、留观榜=占床最久优先，三者都是最老的排最前；
        // 我的队列=危重优先（I级在上，同级别新登记在前）；其余保持新建在前
        if (overdueOnly || reevalDueOnly) {
            wrapper.orderByAsc(Emergency::getAdmissionTime);
        } else if (observationBoard) {
            wrapper.orderByAsc(Emergency::getObservationStartTime);
        } else if (mineOnly) {
            wrapper.orderByAsc(Emergency::getTriageLevel)
                    .orderByDesc(Emergency::getCreateTime);
        } else {
            wrapper.orderByDesc(Emergency::getCreateTime);
        }

        Page<Emergency> page = this.page(new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize()), wrapper);
        List<BizEmergencyVO> records = page.getRecords() == null ? List.of()
                : page.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        fillRegistIds(records);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public List<BizEmergencyVO> board() {
        // 看板与统计卡必须同时点算在科人数：过期未闭环的先关掉，否则墙上有、卡上没有
        emergencyStaleCloseJob.ensureClosed();
        LambdaQueryWrapper<Emergency> wrapper = new LambdaQueryWrapper<>();
        List<Long> scoped = deptScopeService.scopedDeptIds(null);
        if (scoped != null) {
            wrapper.in(Emergency::getDeptId, scoped);
        }
        // 只放「在科未闭环」：候诊1 / 诊治中2 / 留观3。已转住院、离院、死亡的记录属于当天台账，
        // 归列表查，不许再挂在候诊墙上——那是分诊台最容易被骂的一类错
        wrapper.in(Emergency::getEmergencyStatus,
                        EmergencyStatusEnum.WAITING.getCode(),
                        EmergencyStatusEnum.TREATING.getCode(),
                        EmergencyStatusEnum.OBSERVATION.getCode())
                // 先按状态（候诊→诊治中→留观）、再按级别升序、同级按入科时间升序（等最久的在前）
                .orderByAsc(Emergency::getEmergencyStatus)
                .orderByAsc(Emergency::getTriageLevel)
                .orderByAsc(Emergency::getAdmissionTime);
        List<Emergency> rows = this.list(wrapper);
        if (rows.isEmpty()) {
            return List.of();
        }
        List<BizEmergencyVO> records = rows.stream().map(this::toVO).collect(Collectors.toList());
        // 挂号单/队列/欠费/新报告标识与列表同一套补齐逻辑，看板与列表不会出现两种口径
        fillRegistIds(records);
        return records;
    }

    /**
     * 待分诊列表：今日已挂急诊号、但还没在分诊台定级的人。
     * <p>真实流程「先挂号后分诊」的落点：没有分级就没有红黄绿区，这批人不能直接挂上候诊墙，
     * 否则会以「无级别」占着抢救区的位置；分诊台先列出他们，护士点开补体征、定分级即完成分诊。
     * <p>判据是「该患者今日没有在科记录（候诊/诊治中/留观）」——与 {@code register} 重复分诊的闸同一口径，
     * 两处一旦分叉就会出现「列表里有、点进去说已在科」。
     */
    @Override
    public List<EmergencyPendingTriageVO> pendingTriage() {
        List<AppointInfo> appts = appointInfoMapper.selectList(new LambdaQueryWrapper<AppointInfo>()
                .eq(AppointInfo::getRegistType, RegistTypeEnum.EMERGENCY.getCode())
                .eq(AppointInfo::getVisitDate, LocalDate.now())
                .in(AppointInfo::getRegistStatus,
                        AppointStatusEnum.REGISTERED.getCode(),
                        AppointStatusEnum.CHECKED_IN.getCode())
                .orderByAsc(AppointInfo::getRegistTime));
        if (appts.isEmpty()) {
            return List.of();
        }
        List<Long> patientIds = appts.stream().map(AppointInfo::getPatientId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        Set<Long> inEr = patientIds.isEmpty() ? Set.of()
                : this.list(new LambdaQueryWrapper<Emergency>()
                        .in(Emergency::getPatientId, patientIds)
                        .eq(Emergency::getDelFlag, 0)
                        .in(Emergency::getEmergencyStatus,
                                EmergencyStatusEnum.WAITING.getCode(),
                                EmergencyStatusEnum.TREATING.getCode(),
                                EmergencyStatusEnum.OBSERVATION.getCode()))
                .stream().map(Emergency::getPatientId).collect(Collectors.toSet());

        LocalDateTime now = LocalDateTime.now();
        List<EmergencyPendingTriageVO> result = new ArrayList<>();
        // 同一患者今日可能有多张急诊号（退号重挂）：只留最新一张，与 fillRegistIds 的「取最新」同口径
        Set<Long> seen = new HashSet<>();
        for (int i = appts.size() - 1; i >= 0; i--) {
            AppointInfo a = appts.get(i);
            if (seen.contains(a.getPatientId()) || inEr.contains(a.getPatientId())) {
                continue;
            }
            seen.add(a.getPatientId());
            EmergencyPendingTriageVO vo = new EmergencyPendingTriageVO();
            vo.setRegistId(a.getId());
            vo.setRegistNo(a.getRegistNo());
            vo.setPatientId(a.getPatientId());
            vo.setPatientNo(a.getPatientNo());
            vo.setPatientName(a.getPatientName());
            vo.setGender(a.getGender());
            vo.setAge(a.getAge());
            vo.setPhone(a.getPhone());
            vo.setDeptId(a.getDeptId());
            vo.setDeptName(a.getDeptName());
            vo.setDoctorName(a.getDoctorName());
            vo.setRegistTime(a.getRegistTime());
            vo.setWaitMinutes(a.getRegistTime() == null ? null
                    : Duration.between(a.getRegistTime(), now).toMinutes());
            result.add(vo);
        }
        // 等最久的排最前：分诊台是按等待时长叫人的，不是按挂号先后
        result.sort(Comparator.comparing(EmergencyPendingTriageVO::getRegistTime,
                Comparator.nullsLast(Comparator.naturalOrder())));
        return result;
    }

    /**
     * 批量补急诊号挂号单ID与分诊队列ID（供医生工作站开病历/处方关联就诊次）。
     * <p>急诊登记时同步建了 appoint_info（regist_type=急诊）与 queue，但 emergency 表不存这两个外键，
     * 按患者取最新一条急诊号——同一天重复登记取最后建的那次。队列按该挂号单的 regist_id 关联
     * （与 {@code syncAppointAndQueue} 的查找口径一致）。一次 IN 查询，不走 N+1。
     */
    private void fillRegistIds(List<BizEmergencyVO> records) {
        if (records.isEmpty()) {
            return;
        }
        List<Long> patientIds = records.stream().map(BizEmergencyVO::getPatientId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (patientIds.isEmpty()) {
            return;
        }
        List<AppointInfo> appts = appointInfoMapper.selectList(new LambdaQueryWrapper<AppointInfo>()
                .in(AppointInfo::getPatientId, patientIds)
                .eq(AppointInfo::getRegistType, RegistTypeEnum.EMERGENCY.getCode())
                .orderByDesc(AppointInfo::getCreateTime));
        Map<Long, Long> registByPatient = new HashMap<>();
        for (AppointInfo a : appts) {
            // create_time 倒序，先见到的是最新一条，只放第一次
            registByPatient.putIfAbsent(a.getPatientId(), a.getId());
        }
        // 队列按挂号单关联：一次 IN 查完这批挂号单的队列（老数据没有队列时不补，保持 null）。
        // 连带带出 queue_status / is_overdue：医生站叫号区按钮（呼叫/过号/回队）靠它们显隐，
        // 急诊临床态仍是 emergencyStatus，这两个只是队列行的叫号侧状态
        Map<Long, Queue> queueByRegist = new HashMap<>();
        List<Long> registIds = registByPatient.values().stream()
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (!registIds.isEmpty()) {
            List<Queue> queues = queueMapper.selectList(new LambdaQueryWrapper<Queue>()
                    .in(Queue::getRegistId, registIds)
                    .orderByDesc(Queue::getCreateTime));
            for (Queue q : queues) {
                queueByRegist.putIfAbsent(q.getRegistId(), q);
            }
        }
        for (BizEmergencyVO vo : records) {
            Long registId = registByPatient.get(vo.getPatientId());
            vo.setRegistId(registId);
            Queue q = queueByRegist.get(registId);
            if (q != null) {
                vo.setQueueId(q.getId());
                vo.setQueueStatus(q.getQueueStatus());
                vo.setIsOverdue(q.getIsOverdue());
            }
        }
        fillListBadges(records, patientIds, registIds);
    }

    /**
     * 患者行标识补齐（真实 HIS 患者列表标配，2026-10-28 对齐）：欠费标 + 有新报告提醒。
     * 标识是辅助信息，两个跨域读都 fail-open——查失败只 log，列表照常出，绝不因标识挂掉拖垮主查询。
     */
    private void fillListBadges(List<BizEmergencyVO> records, List<Long> patientIds, List<Long> registIds) {
        try {
            Set<Long> arrears = chargeFacadeService.patientsWithArrears(patientIds);
            for (BizEmergencyVO vo : records) {
                vo.setHasArrears(arrears.contains(vo.getPatientId()));
            }
        } catch (Exception e) {
            log.warn("[急诊列表] 欠费标识查询失败，跳过（不影响列表）：{}", e.getMessage());
        }
        if (registIds.isEmpty()) {
            return;
        }
        try {
            Map<Long, Integer> reportCnt = emrApplyFacadeService.mapReportReadyCountByRegistIds(registIds);
            for (BizEmergencyVO vo : records) {
                Integer cnt = vo.getRegistId() == null ? null : reportCnt.get(vo.getRegistId());
                vo.setReportReadyCount(cnt == null ? 0 : cnt);
            }
        } catch (Exception e) {
            log.warn("[急诊列表] 新报告提醒查询失败，跳过（不影响列表）：{}", e.getMessage());
        }
    }

    /**
     * 实体 → 出参，候诊时长与超时档位在这里现算
     */
    private BizEmergencyVO toVO(Emergency entity) {
        BizEmergencyVO vo = new BizEmergencyVO();
        BeanUtils.copyProperties(entity, vo);
        EmergencyAssignTypeEnum assignType = EmergencyAssignTypeEnum.fromCode(entity.getAssignType());
        vo.setAssignTypeText(assignType == null ? "" : assignType.getLabel());
        LocalDateTime endAt = waitingNow(entity)
                ? LocalDateTime.now()
                : (entity.getDiagnosisTime() == null ? null : entity.getDiagnosisTime());
        if (endAt != null && entity.getAdmissionTime() != null) {
            long minutes = Math.max(0, Duration.between(entity.getAdmissionTime(), endAt).toMinutes());
            vo.setWaitMinutes(minutes);
            // 超时只对「还在等」的人有意义：已经接诊的患者不该继续挂红标
            if (waitingNow(entity)) {
                int level = EmergencyWaitPolicy.overdueLevelOf(minutes, entity.getTargetSeeMinutes());
                vo.setOverdueLevel(level);
                vo.setOverdueText(EmergencyWaitPolicy.overdueText(level));
            } else {
                vo.setOverdueLevel(0);
                vo.setOverdueText("");
            }
        } else {
            vo.setOverdueLevel(0);
            vo.setOverdueText("");
        }
        vo.setObsHours(obsHoursOf(entity));
        vo.setObsLevel(obsLevelOf(entity));
        vo.setObsLevelText(EmergencyObservationPolicy.levelText(vo.getObsLevel()));
        // 分诊三件套：意识文案 / MEWS 快照 / 待复评标记。意识文案走枚举出口（null=「未采」），
        // 不许前端把 null 显示成空白——「没采」和「采了但正常」在看板上必须长得不一样
        vo.setConsciousnessText(EmergencyConsciousnessEnum.getLabel(entity.getConsciousness()));
        vo.setReevalDue(reevalDueOf(entity, vo.getWaitMinutes()));
        return vo;
    }

    /**
     * 待复评判定（读时算）：候诊中 ∧ 已过应接诊时限 ∧ 距上次复评（或入急诊）又已过一个时限。
     * 与 {@link #REEVAL_DUE_SQL} 同一口径——列表筛选、统计卡片、行内徽章三处必须同源，
     * 否则分诊台会看到「筛出来 3 个人、卡片说 5 个」。
     */
    private Boolean reevalDueOf(Emergency entity, Long waitMinutes) {
        if (!waitingNow(entity) || waitMinutes == null || entity.getAdmissionTime() == null) {
            return Boolean.FALSE;
        }
        int target = entity.getTargetSeeMinutes() == null
                ? waitPolicy.deadlineMinutes(null) : Math.max(entity.getTargetSeeMinutes(), 0);
        if (waitMinutes <= target) {
            return Boolean.FALSE;
        }
        LocalDateTime since = entity.getLastReevalTime() == null ? entity.getAdmissionTime() : entity.getLastReevalTime();
        long sinceMinutes = Math.max(0, Duration.between(since, LocalDateTime.now()).toMinutes());
        return sinceMinutes >= target;
    }

    private boolean waitingNow(Emergency entity) {
        return Objects.equals(entity.getEmergencyStatus(), EmergencyStatusEnum.WAITING.getCode());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean register(BizEmergencyUpsertDTO upsertDTO) {
        // 真实流程是「先挂急诊号 → 分诊台测体征定分级」：患者已在挂号窗口/分诊台挂出急诊号时，
        // 分诊登记复用它，绝不再建第二条（否则同一患者两张急诊号、两份诊查费）。
        AppointInfo reusedRegist = null;
        if (upsertDTO.getRegistId() != null) {
            reusedRegist = appointInfoMapper.selectById(upsertDTO.getRegistId());
            if (reusedRegist == null
                    || !Objects.equals(reusedRegist.getRegistType(), RegistTypeEnum.EMERGENCY.getCode())) {
                throw new BusinessException("待分诊的急诊号不存在，或不是急诊号");
            }
            if (!Objects.equals(reusedRegist.getRegistStatus(), AppointStatusEnum.REGISTERED.getCode())
                    && !Objects.equals(reusedRegist.getRegistStatus(), AppointStatusEnum.CHECKED_IN.getCode())) {
                throw new BusinessException("该急诊号" + AppointStatusEnum.getLabel(reusedRegist.getRegistStatus())
                        + "，无法分诊");
            }
            // 同一患者已在急诊在科（候诊/诊治中/留观）时不再分诊，防止重复登记把候诊墙刷出两条
            long inProgress = this.count(new LambdaQueryWrapper<Emergency>()
                    .eq(Emergency::getPatientId, reusedRegist.getPatientId())
                    .eq(Emergency::getDelFlag, 0)
                    .in(Emergency::getEmergencyStatus,
                            EmergencyStatusEnum.WAITING.getCode(),
                            EmergencyStatusEnum.TREATING.getCode(),
                            EmergencyStatusEnum.OBSERVATION.getCode()));
            if (inProgress > 0) {
                throw new BusinessException("该患者已在急诊在科（候诊/诊治中/留观），请勿重复分诊");
            }
            // 患者与科室以挂号单为准：分诊只补体征与分级，不改挂号时的就诊科室
            upsertDTO.setPatientId(reusedRegist.getPatientId());
            if (upsertDTO.getDeptId() == null) {
                upsertDTO.setDeptId(reusedRegist.getDeptId());
            }
        }
        PatientMasterVO bizPatient;
        // 新患者模式：patientId为空时，先创建患者记录（取号/身份证补全/写入口校验归患者域）
        if (upsertDTO.getPatientId() == null) {
            EmergencyPatientCreateDTO createDTO = new EmergencyPatientCreateDTO();
            createDTO.setPatientName(upsertDTO.getPatientName());
            createDTO.setGender(upsertDTO.getGender());
            createDTO.setAge(upsertDTO.getAge());
            createDTO.setPhone(upsertDTO.getPhone());
            createDTO.setIdCard(upsertDTO.getIdCard());
            bizPatient = patientFacadeService.createEmergencyPatient(createDTO);
        } else {
            bizPatient = patientFacadeService.getPatient(upsertDTO.getPatientId());
            if (bizPatient == null) {
                throw new BusinessException("未能找到对应患者信息");
            }
        }

        Emergency emergency = BeanUtil.copyProperties(upsertDTO, Emergency.class);
        emergency.setEmergencyNo(redisSequenceService.generateEmergencyNo());
        emergency.setEmergencyStatus(EmergencyStatusEnum.WAITING.getCode()); // 候诊
        emergency.setAdmissionTime(LocalDateTime.now());
        // 新患者模式下，使用新创建的患者信息
        emergency.setPatientId(bizPatient.getId());
        emergency.setPatientNo(bizPatient.getPatientNo());
        // 姓名/性别/年龄一律以患者主档为准：前端漏传 patient_name 时原先直接 500
        // （该列 NOT NULL 无默认值），且不应信任客户端自报的人口学信息
        emergency.setPatientName(bizPatient.getPatientName());
        emergency.setGender(bizPatient.getGender());
        emergency.setAge(bizPatient.getAge());
        if (emergency.getZone() == null) {
            // 根据分诊级别自动分配区域
            emergency.setZone(getZoneByLevel(emergency.getTriageLevel()));
        }
        // MEWS 登记即算（WS/T 810—2022 五项版）。前端评分卡只是预览，
        // 入库存的一律是服务端按同一份规则算出来的分——两端各算一套必然对不上账
        emergency.setMewsScore(mewsScoreOf(emergency.getVitalSigns(), emergency.getConsciousness()));
        emergency.setReevalCount(0);
        // dept_name 是 NOT NULL 无默认值的快照列：只传 deptId 的调用原先直接 500
        // （报「系统内部错误」，连原因都不透出）。科室名属于参照数据，服务端按 ID 补齐比信任客户端更稳。
        if (!TextUtil.hasText(emergency.getDeptName())) {
            DeptBriefVO dept = systemFacadeService.findDepartment(emergency.getDeptId());
            if (dept == null) {
                throw new BusinessException("接诊科室不存在：" + emergency.getDeptId());
            }
            emergency.setDeptName(dept.getDeptName());
        }
        deptScopeService.assertDeptAccessible(emergency.getDeptId());
        applyDispatch(emergency);
        this.save(emergency);

        // 挂号记录：已有急诊号则复用它（分诊只补体征/分级与派单医生），否则新建一条急诊号
        AppointInfo appointInfo = reusedRegist != null ? reusedRegist : new AppointInfo();
        if (reusedRegist == null) {
            appointInfo.setRegistNo(redisSequenceService.generateAppointNo());
            // 新患者模式下 patientId 为 null，需要先创建患者记录
            appointInfo.setPatientId(emergency.getPatientId());
            appointInfo.setGender(bizPatient.getGender());
            appointInfo.setPatientNo(bizPatient.getPatientNo());
            appointInfo.setPatientName(bizPatient.getPatientName());
            appointInfo.setAge(bizPatient.getAge());
            appointInfo.setPhone(bizPatient.getPhone());
            appointInfo.setVisitType(VisitTypeEnum.FIRST_VISIT.getCode());
            appointInfo.setDeptId(emergency.getDeptId());
            appointInfo.setDeptName(emergency.getDeptName());
            appointInfo.setRegistType(RegistTypeEnum.EMERGENCY.getCode()); // 急诊号
            appointInfo.setRegistSource(1); // 窗口挂号
            appointInfo.setRegistTime(LocalDateTime.now());
            appointInfo.setArriveTime(LocalDateTime.now());
            appointInfo.setVisitDate(LocalDate.now());
            appointInfo.setRegistStatus(AppointStatusEnum.REGISTERED.getCode()); // 已挂号（未签到，急诊直录不签）
        }
        // 派单结果回写挂号单：分诊后才定医生，挂号时长有单无医是正常的（原先生成时直接快照）
        appointInfo.setDoctorId(emergency.getDoctorId());
        appointInfo.setDoctorName(emergency.getDoctorName());
        if (reusedRegist == null) {
            appointInfoMapper.insert(appointInfo);
        } else {
            appointInfoMapper.updateById(appointInfo);
        }

        // 同步创建就诊队列，让医生工作站可以看到急诊患者。
        // 叫号号码用短号「急+当日5位流水」（如急00035）：原先直接塞整张 JZ2026092600035 单号，
        // 诊室大屏 38px 大字下 15 个字符把患者姓名挤出可视区 —— 真实 HIS 的口径就是
        // 「叫号屏只放短号，全量急诊号留在病历/登记表上」。全量号仍留在急诊记录的急诊编号字段上，不丢。
        Queue queue = new Queue();
        String erNo = emergency.getEmergencyNo();
        queue.setQueueNo("急" + erNo.substring(erNo.length() - 5));
        queue.setRegistId(appointInfo.getId()); // 关联挂号记录
        queue.setPatientId(emergency.getPatientId());
        queue.setPatientNo(emergency.getPatientNo());
        queue.setPatientName(emergency.getPatientName());
        queue.setDeptId(emergency.getDeptId());
        queue.setArriveTime(LocalDateTime.now());
        queue.setDeptName(emergency.getDeptName());
        queue.setDoctorId(emergency.getDoctorId());
        queue.setDoctorName(emergency.getDoctorName());
        queue.setQueueType(QueueTypeEnum.PRIORITY.getCode());
        queue.setQueueStatus(QueueStatusEnum.WAITING.getCode()); // 候诊中
        queue.setSequenceNo(0);
        queue.setRegistType(RegistTypeEnum.EMERGENCY.getCode()); // 急诊挂号
        // 叫号可见性三件套，缺一个急诊患者就永远进不了医生站：
        // callNext/getTodayQueueList 都按 visit_date=今天取号，triage_level 决定
        // 「I 级心梗排在 IV 级扭伤前面」是否真的成立（原先这三列全 NULL，队列行是死账）。
        // 急诊分级在登记表单就已定，所以 triage_status 直接记 1-已核验，不占门诊分诊台的待核验数。
        queue.setVisitDate(LocalDate.now());
        queue.setTriageLevel(emergency.getTriageLevel());
        queue.setTriageStatus(emergency.getTriageLevel() != null ? 1 : 0);
        queue.setIsOverdue(YesOrNoEnum.NO.getCode());
        queue.setCallCount(0);
        queueMapper.insert(queue);

        // 就诊状态冗余列：急诊直录也是「一条挂号 + 一条候诊队列」，门诊日志要能查到「候诊中」
        opdLogStatusService.refresh(appointInfo.getId());

        return true;
    }

    // 登记即派单

    /**
     * 登记时把「该谁看这个急诊」定下来，并快照当时的应接诊时限。
     * <p>
     * 三条出路必须是三种不同的码值，因为事后完全看得出区别：
     * <ul>
     *   <li>填了医生 → 1-登记指定，不动前端选的人；</li>
     *   <li>没填、当日该科室此刻有排班在岗 → 2-系统派单，按排班落到具体的人；</li>
     *   <li>没填、也确实查不到在岗医生 → 3-入池待派单，<b>要求填原因</b>并留痕。</li>
     * </ul>
     * 第三条是全系统里「急诊池」唯一的入口口径：以前它和「护士忘了选医生」
     * 长得一模一样（doctor_id 都是 NULL），所以没人对池子负责。
     * <p>
     * 只覆盖候诊态：已定医生不因为后面排班变化被改派（改派走急诊台手工操作）。
     */
    private void applyDispatch(Emergency emergency) {
        emergency.setTargetSeeMinutes(waitPolicy.deadlineMinutes(emergency.getTriageLevel()));
        if (emergency.getDoctorId() != null) {
            // 指定的人此刻不在岗（已下班 / 今天没排班）：急诊是值班负责制，派给不在岗的人
            // 等于把患者挂进一个没人看的名单，下一轮只能靠班次自动承接兜回来，台账还会多出一堆
            // 「系统承接 1 人」的碎单。所以这里当场按当前在岗排班改派，并留 warn 让上游错派可见
            //（实测来源：仿真实验室直连 API 仍按白班医生派单，16:00 之后每 5 分钟造一条碎单）。
            boolean onDutyNow = onDutyErSchedules(emergency.getDeptId()).stream()
                    .anyMatch(s -> Objects.equals(s.getDoctorId(), emergency.getDoctorId()));
            if (!onDutyNow) {
                ErDuty shift = pickOnDutySchedule(emergency.getDeptId());
                if (shift != null) {
                    log.warn("[急诊登记] 指定医生 {}（{}）此刻不在岗，按排班改派给当班医生 {}",
                            emergency.getDoctorId(), emergency.getDoctorName(), shift.getDoctorName());
                    emergency.setDoctorId(shift.getDoctorId());
                    emergency.setDoctorName(shift.getDoctorName());
                    emergency.setAssignType(EmergencyAssignTypeEnum.AUTO_BY_SCHEDULE.getCode());
                    return;
                }
                log.warn("[急诊登记] 指定医生 {} 此刻不在岗，且本科室无当班医生，转入待派单池",
                        emergency.getDoctorId());
                emergency.setDoctorId(null);
                emergency.setDoctorName(null);
                emergency.setAssignType(EmergencyAssignTypeEnum.POOL.getCode());
                emergency.setUnassignedReason(TextUtil.cut(
                        "指定医生此刻不在岗，且本科室无当班排班医生，入待派单池", 200));
                return;
            }
            // 医生名同样是快照列：只传 doctorId 的调用（API 直连、别的前端）会留下
            // 「有医生 ID、没有医生名」的行，列表按医生名判定 → 明明是派好了单，
            // 界面却显示成「待派单」。参照数据一律服务端按 ID 补齐。
            if (!TextUtil.hasText(emergency.getDoctorName())) {
                EmployeeBriefVO doctor = systemFacadeService.findEmployee(emergency.getDoctorId());
                if (doctor == null) {
                    throw new BusinessException("接诊医生不存在：" + emergency.getDoctorId());
                }
                emergency.setDoctorName(doctor.getEmpName());
            }
            emergency.setAssignType(EmergencyAssignTypeEnum.MANUAL.getCode());
            return;
        }
        ErDuty onDuty = pickOnDutySchedule(emergency.getDeptId());
        if (onDuty != null) {
            emergency.setAssignType(EmergencyAssignTypeEnum.AUTO_BY_SCHEDULE.getCode());
            emergency.setDoctorId(onDuty.getDoctorId());
            emergency.setDoctorName(onDuty.getDoctorName());
            return;
        }
        emergency.setAssignType(EmergencyAssignTypeEnum.POOL.getCode());
        String reason = TextUtil.hasText(emergency.getUnassignedReason())
                ? emergency.getUnassignedReason().trim()
                : "当日该科室无在岗排班医生，入待派单池";
        // 入参层不加 @Size：超长由服务端截断，不能让"粘贴了一长段说明"变成 400
        emergency.setUnassignedReason(TextUtil.cut(reason, 200));
    }

    /**
     * 当前时刻在岗的急诊医生排班。交接班时段两班重叠，取「最近开班的那一班」= 接班医生，
     * 否则凌晨入院的急诊会被派给已经下班的白班医生。
     * <p>
     * 同一班里有多个医生时（急诊内科 08:00-16:00 常态两人以上）按<b>当前在科负荷最少</b>分派。
     * 原实现只按开始时间取 max，同班平手恒落到同一个人身上 —— 实测一天 150 例全挂同一医生，
     * 看板「责任医生」整列一个名字，护士以为只有他一个人上班。
     */
    private ErDuty pickOnDutySchedule(Long deptId) {
        List<ErDuty> onDuty = onDutyErSchedules(deptId);
        if (onDuty.isEmpty()) {
            return null;
        }
        LocalTime newestStart = onDuty.stream()
                .map(s -> ShiftCoverUtil.parseShiftTime(s.getStartTime()))
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(null);
        List<ErDuty> currentShift = newestStart == null ? onDuty : onDuty.stream()
                .filter(s -> newestStart.equals(ShiftCoverUtil.parseShiftTime(s.getStartTime())))
                .toList();
        if (currentShift.size() == 1) {
            return currentShift.get(0);
        }
        List<Long> doctorIds = currentShift.stream().map(ErDuty::getDoctorId)
                .filter(Objects::nonNull).distinct().toList();
        Map<Long, Long> activeLoad = activeLoadByDoctor(doctorIds);
        // 负荷相同时按工号升序，保证同一时刻重复调用给的是同一个人（可复现，不做随机）
        return currentShift.stream()
                .min(Comparator.comparing((ErDuty s) -> activeLoad.getOrDefault(s.getDoctorId(), 0L))
                        .thenComparing(s -> s.getDoctorId() == null ? Long.MAX_VALUE : s.getDoctorId()))
                .orElse(currentShift.get(0));
    }

    /**
     * 医生当前在科负荷：候诊 1 / 诊治中 2 / 留观 3 三种状态的行数。
     * 已转住院、离院、死亡是闭环事实，不再压医生。
     * <p>只捞 doctor_id 一列：一班次最多几个人，代价是一句按主键外列的小查询。
     */
    private Map<Long, Long> activeLoadByDoctor(List<Long> doctorIds) {
        if (doctorIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Emergency> live = this.list(new LambdaQueryWrapper<Emergency>()
                .select(Emergency::getDoctorId)
                .in(Emergency::getDoctorId, doctorIds)
                .in(Emergency::getEmergencyStatus, EmergencyStatusEnum.WAITING.getCode(),
                        EmergencyStatusEnum.TREATING.getCode(), EmergencyStatusEnum.OBSERVATION.getCode()));
        return live.stream()
                .filter(row -> row.getDoctorId() != null)
                .collect(Collectors.groupingBy(Emergency::getDoctorId, Collectors.counting()));
    }

    /**
     * 急诊当班医生（此刻在岗）。
     *
     * <p>经值班表端口取该科室此刻在岗的医生（计划命中 + 已签到，端口内过滤听班 ON_CALL），
     * 映射为 ErDuty；无在岗排班时返回空列表，派单回退「入待派单池」，不编造当班人。
     * 消费点只读 ErDuty 的 doctorId/doctorName/shiftId/startTime/endTime。
     */
    private List<ErDuty> onDutyErSchedules(Long deptId) {
        return onDutyStaffSchedules(deptId, StaffTypeEnum.DOCTOR.getCode());
    }

    /**
     * 班次时段判定收口在 {@link ShiftCoverUtil}（跨零点夜班 20:00-08:00 要拆两段）。
     * 急诊派单、交班班次名、今日在岗、分诊当班护士四处共用同一份实现，
     * 免得同一个时刻在四个地方算出四份不同的在岗名单。
     */

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateStatus(EmergencyStatusUpsertDTO statusDTO) {
        Emergency emergency = this.getById(statusDTO.getId());
        if (emergency == null) {
            throw new BusinessException("急诊记录不存在");
        }
        deptScopeService.assertDeptAccessible(emergency.getDeptId());
        Integer status = statusDTO.getStatus();
        int current = emergency.getEmergencyStatus() == null ? 1 : emergency.getEmergencyStatus();
        if (current >= 4) {
            throw new BusinessException("该急诊记录已结束（转住院/离院/死亡），不能再变更状态");
        }
        if (status == 4) {
            // 以前点一下就翻成「转住院」，账面上转了、入院记录里根本没有这个人。
            // 转住院必须走 /emergency/admit：真实入院登记（选病区床位）完成后才落终态。
            throw new BusinessException("转住院请走入院登记（需选择入院病区与床位）");
        }

        if (status == 3) {
            if (statusDTO.getObservationWardId() == null || statusDTO.getObservationBedId() == null) {
                throw new BusinessException("转入留观必须先分配留观床位");
            }
            BedVO bed = bedSelectList(statusDTO.getObservationWardId(), null).stream()
                    .filter(b -> b.getBedId().equals(statusDTO.getObservationBedId()))
                    .findFirst()
                    .orElseThrow(() -> new BusinessException("所选床位不属于该病区"));
            if (bed.getBedStatus() == null || bed.getBedStatus() != 1) {
                throw new BusinessException("留观床位不可用：" + bed.getBedStatusText());
            }
            // 留观床同样要过收治范围：儿科留观床不收成人、新生儿床只收 28 天内、妇产床只收女性。
            // 以前这里只看床位是否空闲，81 岁心衰能被分到急诊儿科留观床。
            WardVO obsWard = wardSelectList().stream()
                    .filter(w -> w.getWardId().equals(statusDTO.getObservationWardId()))
                    .findFirst().orElse(null);
            WardAdmissionPolicy.assertAdmittable(obsWard == null ? null : obsWard.getWardName(),
                    obsWard == null ? null : obsWard.getDeptName(),
                    emergency.getAge(), null, emergency.getGender());
            // 换床（留观中再次提交）：先把旧床还回去，再占新床
            endObservation(emergency);
            inpatientFacadeService.occupyBedForObservation(bed.getBedId(), emergency.getPatientId());
            emergency.setObservationWardId(bed.getWardId());
            emergency.setObservationBedId(bed.getBedId());
            emergency.setObservationBed(bed.getBedNo());
            emergency.setObservationStartTime(LocalDateTime.now());
            emergency.setObservationEndTime(null);
        }

        if (status >= 5) {
            // 离院/死亡前先在观占床交还——必须在 emergencyStatus 改写之前
            // （endObservation 靠"当前还在留观"这个事实判断要不要放床）
            endObservation(emergency);
            emergency.setFinishTime(LocalDateTime.now());
        }
        emergency.setEmergencyStatus(status);
        if (status == 2) {
            claimDoctor(emergency);
            emergency.setDiagnosisTime(LocalDateTime.now());
        }
        // 守卫下沉到 WHERE：状态流转仅限「未结束（<4）」记录，并发终态流转时后到者 0 行失败
        boolean changed = this.update(emergency, new LambdaUpdateWrapper<Emergency>()
                .eq(Emergency::getId, emergency.getId())
                .lt(Emergency::getEmergencyStatus, EmergencyStatusEnum.ADMITTED.getCode()));
        if (!changed) {
            throw new BusinessException("该急诊记录已结束（转住院/离院/死亡），不能再变更状态");
        }
        syncAppointAndQueue(emergency, status);
        closeEmergencyTodos(emergency, status);
        // 先救治后付费：接诊时记诊查费账（不出账，随首张账单聚合）；终态时兜底出账
        if (status == 2) {
            chargeConsultFee(emergency, false);
        } else if (status >= 5) {
            chargeConsultFee(emergency, true);
        }
        return true;
    }

    /**
     * 谁接诊谁负责：急诊共享池（登记时未派医生）在「接诊」一刻把医生写进急诊记录，
     * 由 {@link #syncAppointAndQueue} 带到挂号单与队列。
     * <p>不写队列医生，候诊队列的医师ID 恒为 NULL，医生站 callNext
     * （按 doctor_id=我收口）永远看不见这个患者——共享池就变成无人认领的死角。
     */
    private void claimDoctor(Emergency emergency) {
        Long meEmp = UserUtils.getCurrentUser().getEmployeeId();
        if (emergency.getDoctorId() != null && meEmp != null && !emergency.getDoctorId().equals(meEmp)) {
            String who = TextUtil.hasText(emergency.getDoctorName()) ? emergency.getDoctorName() : "当班医生";
            throw new BusinessException("该患者已由 " + who + " 接诊，请勿重复接诊");
        }
        if (emergency.getDoctorId() == null && meEmp != null) {
            emergency.setDoctorId(meEmp);
            emergency.setDoctorName(UserUtils.getCurrentUser().getRealName());
            // 认领要留痕：这一行原来是「入池待派单」，现在是"谁把它从池子里捞走的"。
            // 没有这一笔，超时升级永远分不清"没人管"和"有人认领了还没看"。
            emergency.setAssignType(EmergencyAssignTypeEnum.CLAIMED.getCode());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long admit(EmergencyAdmitDTO admitDTO) {
        Emergency emergency = this.getById(admitDTO.getId());
        if (emergency == null) {
            throw new BusinessException("急诊记录不存在");
        }
        deptScopeService.assertDeptAccessible(emergency.getDeptId());
        int current = emergency.getEmergencyStatus() == null ? 1 : emergency.getEmergencyStatus();
        if (current >= 4) {
            throw new BusinessException("该急诊记录已结束，不能重复转住院");
        }

        // 留观转住院常发生在本病区原床上：先释放留观床，住院分床才看得见这张空闲床。
        // 与入院登记同事务——登记失败一起回滚，不会出现「床放了、人没收」
        endObservation(emergency);

        AppointInfo appoint = findEmergencyAppoint(emergency.getPatientId());
        Long admitDoctorId = admitDTO.getAdmitDoctorId() != null ? admitDTO.getAdmitDoctorId() : emergency.getDoctorId();
        if (admitDoctorId == null) {
            admitDoctorId = UserUtils.getCurrentUser().getEmployeeId();
        }

        InpatientAdmitDTO inpatient = new InpatientAdmitDTO();
        inpatient.setPatientId(emergency.getPatientId());
        inpatient.setWardId(admitDTO.getWardId());
        inpatient.setBedId(admitDTO.getBedId());
        inpatient.setAdmitDoctorId(admitDoctorId);
        inpatient.setAdmitWay(2); // 入院途径：2-急诊（病案首页口径）
        // 入院时间：急诊转住院常已在抢救室/留观处置过一段时间才办登记，允许登记时回填真实入院时点；
        // 不传按 HIS 默认（当前时间）。只挡未来时间，避免住院天数算出负数。
        // 注意：留观超过零点才收住院的单，入院时点可能早于本次急诊挂号（前一天留观、今天转住院），
        // 这是真实口径，不能拿挂号时间卡住。
        if (admitDTO.getAdmitTime() != null) {
            if (admitDTO.getAdmitTime().isAfter(LocalDateTime.now())) {
                throw new BusinessException(400, "入院时间不能晚于当前时间");
            }
            inpatient.setAdmitTime(admitDTO.getAdmitTime());
        }
        inpatient.setRegistId(appoint == null ? null : appoint.getId());
        inpatient.setRegistNo(appoint == null ? null : appoint.getRegistNo());
        // 急诊初步诊断既进 diagnosis（门诊/急诊诊断留痕），也要落 admitDiagnosisName：
        // 入院登记只从 admitDiagnosisName 写 biz_admission.admit_diagnosis_name，不补这一步
        // 病案首页主诊断就是空的（质控 C05/F10 直接判否决）。
        String admitDiagnosis = TextUtil.hasText(admitDTO.getDiagnosis())
                ? admitDTO.getDiagnosis() : emergency.getDiagnosis();
        inpatient.setDiagnosis(admitDiagnosis);
        inpatient.setAdmitDiagnosisName(admitDiagnosis);
        Long admissionId = inpatientFacadeService.admit(inpatient);

        emergency.setEmergencyStatus(EmergencyStatusEnum.ADMITTED.getCode());
        emergency.setAdmissionId(admissionId);
        emergency.setFinishTime(LocalDateTime.now());
        // 守卫下沉到 WHERE：转住院仅限「未结束」记录，并发重复转住院/并发离院时后到者 0 行失败
        boolean admitted = this.update(emergency, new LambdaUpdateWrapper<Emergency>()
                .eq(Emergency::getId, emergency.getId())
                .lt(Emergency::getEmergencyStatus, EmergencyStatusEnum.ADMITTED.getCode()));
        if (!admitted) {
            throw new BusinessException("该急诊记录已结束，不能重复转住院");
        }
        syncAppointAndQueue(emergency, EmergencyStatusEnum.ADMITTED.getCode());
        closeEmergencyTodos(emergency, EmergencyStatusEnum.ADMITTED.getCode());
        // 转住院也是终态：诊查费兜底出账（接诊时已记账的话这里幂等跳过，费用行已在账单里）
        chargeConsultFee(emergency, true);
        return admissionId;
    }

    @Override
    public List<WardVO> wardSelectList() {
        return inpatientFacadeService.listWards();
    }

    @Override
    public List<BedVO> bedSelectList(Long wardId, Integer bedStatus) {
        return inpatientFacadeService.listBeds(wardId, null, bedStatus);
    }

    @Override
    public List<EmergencyDutyVO> dutySelectList(Long deptId) {
        deptScopeService.assertDeptAccessible(deptId);
        return onDutyErSchedules(deptId).stream().map(s -> {
            EmergencyDutyVO vo = new EmergencyDutyVO();
            vo.setDoctorId(s.getDoctorId());
            vo.setDoctorName(s.getDoctorName());
            vo.setStartTime(s.getStartTime());
            vo.setEndTime(s.getEndTime());
            return vo;
        }).collect(Collectors.toList());
    }

    /**
     * 状态往前走，收件箱里那条「催接诊 / 请立即评估」就成了假待办——患者都被接走了，
     * 收件人再点「处理」跳回工作站，人早不在队列里（实测：转了住院还在催「立即评估」）。
     * <p>接诊/留观算「已办」（PROCESSED），终态（转住院/离院/死亡）算「已关闭」（CLOSED）。
     * 分诊复评提醒是给分诊台的，患者既然已被医生接手，这条直接关闭，不再等人去补复评。
     */
    private void closeEmergencyTodos(Emergency emergency, Integer status) {
        if (emergency == null || emergency.getId() == null || status == null
                || status < EmergencyStatusEnum.TREATING.getCode()) {
            return;
        }
        boolean ended = status >= EmergencyStatusEnum.ADMITTED.getCode();
        Integer target = ended ? MessageHandleStatusEnum.CLOSED.getCode()
                : MessageHandleStatusEnum.PROCESSED.getCode();
        sysMessageService.closeTodoByBiz(BizTypeEnum.EMERGENCY_WAIT.getType(), emergency.getId(), target);
        sysMessageService.closeTodoByBiz(BizTypeEnum.EMERGENCY_REEVAL_UPGRADE.getType(), emergency.getId(), target);
        sysMessageService.closeTodoByBiz(BizTypeEnum.EMERGENCY_REEVAL.getType(), emergency.getId(),
                MessageHandleStatusEnum.CLOSED.getCode());
        // 留观超时提醒只对「还在留观」有意义：一离开留观（接诊转留观期间可能重发、或已转住院/离院）就关掉
        if (ended || status == EmergencyStatusEnum.TREATING.getCode()) {
            sysMessageService.closeTodoByBiz(BizTypeEnum.EMERGENCY_OBS.getType(), emergency.getId(),
                    MessageHandleStatusEnum.CLOSED.getCode());
        }
    }

    /**
     * 结束留观：写结束时间并把占着的床位还给病区（必须在 emergencyStatus 被改写之前调用）
     */
    private void endObservation(Emergency emergency) {
        Integer status = emergency.getEmergencyStatus();
        if (status != null && status == 3 && emergency.getObservationBedId() != null) {
            inpatientFacadeService.releaseBedForObservation(emergency.getObservationBedId(), emergency.getPatientId());
            emergency.setObservationEndTime(LocalDateTime.now());
        }
    }

    /**
     * 状态流转回写挂号单与叫号队列。
     * <p>挂号状态必须跟着走：急诊直录的挂号单建单时是「已挂号」，
     * 如果就诊结束不回写，它永远是「未签到」——日终结转会把「已经看过的急诊患者」
     * 判成「爽约」，患者下次来会看到自己「上次爽约」。
     */
    private void syncAppointAndQueue(Emergency emergency, Integer status) {
        AppointInfo appointInfo = findEmergencyAppoint(emergency.getPatientId());
        if (appointInfo == null) {
            return;
        }
        LambdaQueryWrapper<Queue> queueWrapper = new LambdaQueryWrapper<>();
        queueWrapper.eq(Queue::getRegistId, appointInfo.getId());
        Queue queue = queueMapper.selectOne(queueWrapper);

        // 跨日已被日终结转收口的行不回写：挂号「未就诊(8)」、队列「已失效(7)」是会计/统计口径上的
        // 历史事实，今天把状态倒回「已接诊/已就诊」会让已出的日结报表跟着翻账。
        // 患者人真回来了照样要能接诊/离院 —— 只推进急诊单本身，挂号与队列保持原样。
        // 这也是原先「点接诊必报『该队列状态已变更』、单子永远关不掉」的解法。
        boolean queueSettled = queue != null && SETTLED_QUEUE_STATUS.contains(queue.getQueueStatus());
        boolean appointSettled = SETTLED_APPOINT_STATUS.contains(appointInfo.getRegistStatus());
        if (queueSettled || appointSettled) {
            log.info("[急诊流转] {} 的挂号({})/队列({})已由日终结转收口，本次只推进急诊单到状态 {}",
                    emergency.getEmergencyNo(), appointInfo.getRegistStatus(),
                    queue == null ? null : queue.getQueueStatus(), status);
        }

        if (queue != null && !queueSettled) {
            if (status == 2) {
                // 接诊 -> 就诊中；共享池认领的医生同步到队列（医生站按 doctor_id=我取号）
                if (queue.getDoctorId() == null && emergency.getDoctorId() != null) {
                    queue.setDoctorId(emergency.getDoctorId());
                    queue.setDoctorName(emergency.getDoctorName());
                }
                queue.setQueueStatus(QueueStatusEnum.CONSULTING.getCode());
                queue.setStartTime(LocalDateTime.now());
            } else if (status >= 4) {
                // 转住院/离院/死亡 -> 已就诊
                // 注意：这里曾经写成 5（=已退号），而注释写的是「已就诊」——
                // 急诊离院的患者会显示成「已退号」，退号率被凭空抬高。已改用枚举。
                queue.setQueueStatus(QueueStatusEnum.COMPLETED.getCode());
                queue.setEndTime(LocalDateTime.now());
            }
            // 守卫下沉到 WHERE：队列仍须为流转前状态，并发流转时 0 行失败，避免用陈旧快照覆盖。
            // 放行 OVERDUE(6)：医生站叫号套件上线后，过号（只落在队列行上）的患者人回来照样要接诊——
            // 原先只认候诊中，过号过的急诊患者一点「接诊」就 500「该队列状态已变更」，号白叫人卡死
            LambdaUpdateWrapper<Queue> queueGuard = new LambdaUpdateWrapper<Queue>()
                    .eq(Queue::getId, queue.getId());
            if (status == 2) {
                queueGuard.in(Queue::getQueueStatus,
                        QueueStatusEnum.WAITING.getCode(), QueueStatusEnum.OVERDUE.getCode());
                // 过号标记随接诊清掉：状态已是就诊中，is_overdue 留 1 会进分诊台的过号筛选统计
                queue.setIsOverdue(0);
            } else {
                queueGuard.in(Queue::getQueueStatus,
                        QueueStatusEnum.WAITING.getCode(), QueueStatusEnum.CONSULTING.getCode(),
                        QueueStatusEnum.OVERDUE.getCode());
            }
            if (queueMapper.update(queue, queueGuard) == 0) {
                throw new BusinessException("该队列状态已变更，请刷新后重试");
            }
        }
        if (!appointSettled) {
            if (status == 2) {
                appointInfo.setRegistStatus(AppointStatusEnum.ACCEPTED.getCode());
                if (appointInfo.getDoctorId() == null && emergency.getDoctorId() != null) {
                    appointInfo.setDoctorId(emergency.getDoctorId());
                    appointInfo.setDoctorName(emergency.getDoctorName());
                }
            } else if (status >= 4) {
                appointInfo.setRegistStatus(AppointStatusEnum.COMPLETED.getCode());
            }
            if (status == 2 || status >= 4) {
                // 守卫下沉到 WHERE：挂号仍须为流转前状态，并发流转时 0 行失败。
                // 放行 OVERDUE / CHECKED_IN：过号会把挂号单镜像置为已过号（QueueServiceImpl#overdueQueue），
                // 过号回队（rejoinQueue）再把它恢复成已签到——接诊/终态流转必须能从这两个状态继续，
                // 否则过号过的急诊单全部卡死（患者人已回来，一接诊就 500「该挂号状态已变更」）
                LambdaUpdateWrapper<AppointInfo> appointGuard = new LambdaUpdateWrapper<AppointInfo>()
                        .eq(AppointInfo::getId, appointInfo.getId());
                if (status == 2) {
                    appointGuard.in(AppointInfo::getRegistStatus,
                            AppointStatusEnum.REGISTERED.getCode(), AppointStatusEnum.CHECKED_IN.getCode(),
                            AppointStatusEnum.OVERDUE.getCode());
                } else {
                    appointGuard.in(AppointInfo::getRegistStatus,
                            AppointStatusEnum.REGISTERED.getCode(), AppointStatusEnum.CHECKED_IN.getCode(),
                            AppointStatusEnum.ACCEPTED.getCode(), AppointStatusEnum.OVERDUE.getCode());
                }
                if (appointInfoMapper.update(appointInfo, appointGuard) == 0) {
                    throw new BusinessException("该挂号状态已变更，请刷新后重试");
                }
            }
        }
        // 就诊状态冗余列：急诊的接诊/离院/转住院同样要落到门诊日志
        //（跨日已收口的行不回写，但队列/挂号状态没动，重算结果与原值一致，不会倒回历史）
        opdLogStatusService.refresh(appointInfo.getId());
    }

    /**
     * 急诊诊查费记账（先救治后付费）。
     *
     * <p>价格权威在价表（sys_charge_policy / sys_charge_policy_price，价格管理页「政策价」页签维护）：
     * 按「接诊医生职称 → 诊查费档位」实时查价表。价表缺行或停用 → 只 log 不记账不拦接诊，
     * 请在价格管理页补配置（不再回退代码内常量——价表是唯一权威，回退会让调价静默失效）。
     */
    private void chargeConsultFee(Emergency emergency, boolean settleNow) {
        try {
            AppointInfo appoint = findEmergencyAppoint(emergency.getPatientId());
            if (appoint == null || appoint.getId() == null) {
                log.warn("[急诊诊查费] 急诊 {} 无关联挂号单（registType=3），费用行挂不上就诊，请收费台手工补记",
                        emergency.getEmergencyNo());
                return;
            }
            PatientMasterVO patient = patientFacadeService.getPatient(emergency.getPatientId());
            String title = emergency.getDoctorId() == null
                    ? null
                    : sysEmployeeTitleMapper.selectTitleById(emergency.getDoctorId());
            // 急诊没有号源快照、也没有「知名专家」名单制挂载点：401 主任医师按主任档收
            int tier = TitleTierMapping.tierOf(title);
            PolicyPriceVO price = chargeFacadeService.policyPrice(
                    ChargeFacadeService.POLICY_EMG_CONSULT, tier);
            if (price == null) {
                log.warn("[急诊诊查费] 价表缺行或停用 policy=EMG_CONSULT tier={}({})，本次不记账（不拦接诊），"
                                + "请在价格管理页「政策价」补配置 emergencyNo={}",
                        tier, TitleTierMapping.tierLabel(tier), emergency.getEmergencyNo());
                return;
            }
            LocalDate visitDate = LocalDate.now();
            LocalDate birthDate = patient == null ? null : patient.getBirthDate();
            BigDecimal fee = EmergencyConsultFeePolicy.payable(price.getAmount(), birthDate, visitDate);
            if (fee.signum() <= 0) {
                return;
            }
            FeeBookDTO dto = new FeeBookDTO();
            dto.setPatientId(emergency.getPatientId());
            dto.setPatientNo(emergency.getPatientNo());
            dto.setPatientName(emergency.getPatientName());
            dto.setEncounterType(EncounterTypeEnum.OUTPATIENT.getCode());
            dto.setEncounterId(appoint.getId());
            dto.setEncounterNo(appoint.getRegistNo());
            dto.setDeptId(emergency.getDeptId());
            dto.setDeptName(emergency.getDeptName());
            dto.setDoctorId(emergency.getDoctorId());
            dto.setDoctorName(emergency.getDoctorName());
            dto.setItemType(PaymentItemTypeEnum.REGISTRATION_FEE.getCode());
            dto.setItemCode(price.getItemCode());
            dto.setItemName(price.getItemName());
            dto.setUnit(price.getUnit());
            dto.setPrice(fee);
            dto.setQuantity(BigDecimal.ONE);
            dto.setSourceType(FeeSourceTypeEnum.REGISTRATION.getCode());
            dto.setSourceId(emergency.getId());
            dto.setSourceNo(emergency.getEmergencyNo());
            // 价表缺省（历史数据 catalog_type 为空）按丙类兜底：湘医保发〔2025〕58号诊查类全自费
            dto.setCatalogType(price.getCatalogType() == null
                    ? FeeCatalogTypeEnum.CLASS_C.getCode() : price.getCatalogType());
            dto.setRemark(EmergencyConsultFeePolicy.remarkOf(price.getTierLabel(), price.getAmount(),
                    birthDate, visitDate));
            chargeFacadeService.bookBatch(List.of(dto));
            if (settleNow) {
                // 幂等：该就诊已有待缴账单则原样返回（诊查费行已在其中）；没有才出新账单
                chargeFacadeService.createVisitBill(EncounterTypeEnum.OUTPATIENT.getCode(), appoint.getId());
            }
            log.info("[急诊诊查费] 记账成功 emergencyNo={} 挂号单={} 档位={} 金额 ¥{} 兜底出账={}",
                    emergency.getEmergencyNo(), appoint.getRegistNo(), price.getTierLabel(),
                    fee.toPlainString(), settleNow);
        } catch (Exception e) {
            log.error("[急诊诊查费] 记账失败 emergencyNo={}，不拦流程，请收费台按待结算行补记",
                    emergency.getEmergencyNo(), e);
        }
    }

    private AppointInfo findEmergencyAppoint(Long patientId) {
        LambdaQueryWrapper<AppointInfo> appointWrapper = new LambdaQueryWrapper<>();
        appointWrapper.eq(AppointInfo::getPatientId, patientId)
                .eq(AppointInfo::getRegistType, 3) // 急诊号
                .orderByDesc(AppointInfo::getCreateTime)
                .last("LIMIT 1");
        return appointInfoMapper.selectOne(appointWrapper);
    }

    @Override
    public EmergencyStatsVO getStats() {
        EmergencyStatsVO stats = new EmergencyStatsVO();
        List<Long> scoped = deptScopeService.scopedDeptIds(null);
        // 总急诊量（今日）
        LambdaQueryWrapper<Emergency> todayWrapper = new LambdaQueryWrapper<>();
        todayWrapper.in(scoped != null, Emergency::getDeptId, scoped)
                .ge(Emergency::getCreateTime, TimeUtil.dayStart(LocalDateTime.now().toLocalDate()));
        stats.setTodayTotal(this.count(todayWrapper));

        // 候诊中
        LambdaQueryWrapper<Emergency> waitingWrapper = new LambdaQueryWrapper<>();
        waitingWrapper.in(scoped != null, Emergency::getDeptId, scoped)
                .eq(Emergency::getEmergencyStatus, 1);
        stats.setWaiting(this.count(waitingWrapper));

        // 诊治中
        LambdaQueryWrapper<Emergency> treatingWrapper = new LambdaQueryWrapper<>();
        treatingWrapper.in(scoped != null, Emergency::getDeptId, scoped)
                .eq(Emergency::getEmergencyStatus, 2);
        stats.setTreating(this.count(treatingWrapper));

        // 留观
        LambdaQueryWrapper<Emergency> obsWrapper = new LambdaQueryWrapper<>();
        obsWrapper.in(scoped != null, Emergency::getDeptId, scoped)
                .eq(Emergency::getEmergencyStatus, 3);
        stats.setObservation(this.count(obsWrapper));

        // 红区（I级+II级）
        LambdaQueryWrapper<Emergency> redWrapper = new LambdaQueryWrapper<>();
        redWrapper.in(scoped != null, Emergency::getDeptId, scoped)
                .in(Emergency::getTriageLevel, 1, 2)
                .notIn(Emergency::getEmergencyStatus, 4, 5, 6);
        stats.setRedZone(this.count(redWrapper));

        // 绿色通道
        LambdaQueryWrapper<Emergency> greenWrapper = new LambdaQueryWrapper<>();
        greenWrapper.in(scoped != null, Emergency::getDeptId, scoped)
                .isNotNull(Emergency::getGreenChannel)
                .ne(Emergency::getGreenChannel, "")
                .notIn(Emergency::getEmergencyStatus, 4, 5, 6);
        stats.setGreenChannel(this.count(greenWrapper));

        // 超时未接诊（兜底看板：这个数字不为 0 就说明有人该被追问）
        LambdaQueryWrapper<Emergency> overdueWrapper = waitingBase();
        overdueWrapper.in(scoped != null, Emergency::getDeptId, scoped)
                .apply(OVERDUE_SQL, waitPolicy.deadlineMinutes(null));
        stats.setOverdueWaiting(this.count(overdueWrapper));

        // 待派单池：候诊中且没有接诊医生
        LambdaQueryWrapper<Emergency> poolWrapper = waitingBase();
        poolWrapper.in(scoped != null, Emergency::getDeptId, scoped)
                .isNull(Emergency::getDoctorId);
        stats.setUnassignedWaiting(this.count(poolWrapper));

        // 待复评（分诊台催命榜）：候诊超时应接诊时限且又超一个时限未复评
        LambdaQueryWrapper<Emergency> reevalWrapper = waitingBase();
        reevalWrapper.in(scoped != null, Emergency::getDeptId, scoped)
                .apply(REEVAL_DUE_SQL, waitPolicy.deadlineMinutes(null));
        stats.setReevalDue(this.count(reevalWrapper));

        // 留观两档：48 小时是"该开始张罗去向"，72 小时是"必须定下来"。
        // 分开数是为了让值班的人一眼看出差多少 —— 只有一个"超时限"时，刚过 48 的人以为不着急。
        stats.setObsOverWarn(countObservationOver(obsPolicy.warnHours(), scoped));
        stats.setObsOverMax(countObservationOver(obsThresholdOfMax(), scoped));
        // 阈值随统计一起出参：看板的「留观超 48 小时」文案由后端带出，前端不写死数字，
        // 否则系统参数一改，卡片标题和实际过滤口径就成了两套。
        stats.setObsWarnHours(obsPolicy.warnHours());
        stats.setObsMaxHours(obsThresholdOfMax());

        return stats;
    }

    /**
     * 留观中且已超该小时数（与列表的「留观榜」过滤同一式子，卡片数字点开必须就是这些人）
     */
    private long countObservationOver(int hours, List<Long> scoped) {
        LambdaQueryWrapper<Emergency> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(scoped != null, Emergency::getDeptId, scoped)
                .eq(Emergency::getEmergencyStatus, EmergencyStatusEnum.OBSERVATION.getCode())
                .isNotNull(Emergency::getObservationStartTime)
                .apply(OBS_OVER_SQL, hours);
        return this.count(wrapper);
    }

    /**
     * 候诊中（status=1）的基础条件：超时数与池子数都只数"还在等的"
     */
    private LambdaQueryWrapper<Emergency> waitingBase() {
        LambdaQueryWrapper<Emergency> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Emergency::getEmergencyStatus, EmergencyStatusEnum.WAITING.getCode());
        return wrapper;
    }

    // 超时候诊升级（兜底：让"没人管"变成有人被追问）

    /**
     * 扫描「候诊中且已超过应接诊时限」的急诊，给该负责的人写站内信待办。
     * <p>
     * 收件人阶梯：
     * <ol>
     *   <li>已派单/已认领 → 那位医生；</li>
     *   <li>还在池子里（无医生）→ 该科室<b>此刻</b>在岗的排班医生（登记时没人，现在可能换班有人了），
     *       一个都没有 → 该科室职称带「主任」的在职员工；</li>
     *   <li>到「严重超时」追加同科室主任（医生催过一次还不行，就得让上级知道）；</li>
     *   <li>以上全落空 → 系统参数兜底接收人。仍然找不到人则这条本轮跳过，下一轮再试。</li>
     * </ol>
     * <p>
     * <b>可重入</b>：同一条急诊对同一收件人只催一次（{@code receiverIdsOfBiz} 判重），
     * 所以定时任务每 5 分钟跑一轮不会把收件箱刷满。真正的闭环动作是「接诊」，
     * 不是把待办点成已读 —— 接诊后 status 离开候诊，这条自然不再被扫到。
     */
    @Override
    public int escalateOverdue() {
        LambdaQueryWrapper<Emergency> wrapper = waitingBase();
        wrapper.apply(OVERDUE_SQL, waitPolicy.deadlineMinutes(null))
                .orderByAsc(Emergency::getAdmissionTime);
        List<Emergency> overdue = this.list(wrapper);
        int sent = 0;
        for (Emergency emergency : overdue) {
            try {
                sent += escalateOne(emergency);
            } catch (Exception ex) {
                // 单条失败不中断整批：升级是催办手段，一条炸了不能拖累其他条
                log.error("[急诊候诊] {} 超时升级失败：{}", emergency.getEmergencyNo(), ex.getMessage(), ex);
            }
        }
        if (sent > 0) {
            log.warn("[急诊候诊] 超时升级完成：本次发出 {} 条待办", sent);
        }
        return sent;
    }

    private int escalateOne(Emergency emergency) {
        long waitMinutes = emergency.getAdmissionTime() == null ? 0
                : Duration.between(emergency.getAdmissionTime(), LocalDateTime.now()).toMinutes();
        int target = emergency.getTargetSeeMinutes() == null
                ? waitPolicy.deadlineMinutes(emergency.getTriageLevel()) : emergency.getTargetSeeMinutes();
        int overdueLevel = EmergencyWaitPolicy.overdueLevelOf(waitMinutes, target);
        if (overdueLevel == 0) {
            return 0;
        }

        Set<Long> receivers = new LinkedHashSet<>();
        if (emergency.getDoctorId() != null) {
            receivers.add(emergency.getDoctorId());
        } else {
            onDutyErSchedules(emergency.getDeptId()).forEach(s -> receivers.add(s.getDoctorId()));
            if (receivers.isEmpty()) {
                receivers.addAll(deptLeaderIds(emergency.getDeptId()));
            }
        }
        // 严重超时：医生催过还不行，同科室主任一并收到（去重靠 LinkedHashSet，主任本人就是医生时不重发）
        if (overdueLevel >= 2) {
            receivers.addAll(deptLeaderIds(emergency.getDeptId()));
        }

        List<Long> alreadySent = sysMessageService.receiverIdsOfBiz(BizTypeEnum.EMERGENCY_WAIT.getType(), emergency.getId());
        receivers.removeAll(alreadySent);

        if (receivers.isEmpty()) {
            // 阶梯的第三级：本科室该催的人（派单医生 → 当班医生 → 科主任）都催过了还没人动手，
            // 交给**当日总值班**做全院协调 —— 在此之前这里直接落到系统参数的静态兜底人，
            // 那个口径的本质是"科室之外没人"，于是下班后/换班时这条链就断了。
            // 总值班是排班表里今天真在岗的那个人（含临时换班），换班不影响链路。
            DutyOfficerVO officer = dutyRosterService.current();
            DutyOfficerBriefVO duty = null;
            if (officer != null) {
                duty = new DutyOfficerBriefVO();
                duty.setEmployeeId(officer.getEmployeeId());
                duty.setEmployeeName(officer.getEmployeeName());
            }
            if (duty != null && duty.getEmployeeId() != null && !alreadySent.contains(duty.getEmployeeId())) {
                receivers.add(duty.getEmployeeId());
            }
        }
        if (receivers.isEmpty()) {
            // 阶梯的末级：总值班也催过了（或今天压根没排总值班），才落到系统参数兜底人，
            // 而不是继续沉默。每轮只对「还没通知过的人」发信，所以这条链是有界的：
            // 医生 → 主任 → 总值班 → 急诊台，四级都催过之后该轮返回 0，不会把收件箱刷爆。
            Receiver fallback = fallbackReceiver();
            if (fallback != null && !alreadySent.contains(fallback.employeeId())) {
                receivers.add(fallback.employeeId());
            }
        }
        if (receivers.isEmpty()) {
            return 0;
        }

        String levelText = EmergencyTriageLevelEnum.getLabel(emergency.getTriageLevel());
        String title = "急诊候诊超时：" + emergency.getPatientName() + "（" + levelText + "）";
        String content = String.format(
                "急诊 %s 已候诊 %s，应接诊时限 %s 分钟（分诊 %s，就诊科室 %s）。请立即接诊；"
                        + "本人无法处理时请在急诊台改派，不要让它留在候诊队列里。"
                        + "本科室无人响应时，本待办会自动升级到当日总值班做全院协调。",
                emergency.getEmergencyNo(), humanWait(waitMinutes), target, levelText,
                TextUtil.hasText(emergency.getDeptName()) ? emergency.getDeptName() : "");

        int sent = 0;
        for (Long receiverId : receivers) {
            if (sendWaitTodo(receiverId, title, content, emergency, waitMinutes, target, levelText)) {
                sent++;
            }
        }
        return sent;
    }

    /**
     * 催办文本里的时长用「3小时12分钟」而不是 192 分钟 —— 收消息的人要在两秒内感到严重性
     */
    private String humanWait(long minutes) {
        if (minutes < 60) {
            return minutes + " 分钟";
        }
        return minutes / 60 + " 小时 " + minutes % 60 + " 分钟";
    }

    /**
     * 发一条待办。收件人名取自员工档案，查不到档案也要发（收件人 ID 才是事实，名字只是显示）
     */
    private boolean sendWaitTodo(Long receiverId, String title, String content, Emergency emergency,
                                 long waitMinutes, int targetMinutes, String levelText) {
        String receiverName = "站内用户";
        try {
            EmployeeBriefVO emp = systemFacadeService.findEmployee(receiverId);
            if (emp != null && TextUtil.hasText(emp.getEmpName())) {
                receiverName = emp.getEmpName();
            }
        } catch (Exception ignored) {
            // 名字查不到不影响投递
        }
        EmergencyWaitTodoPayloadVO payload = new EmergencyWaitTodoPayloadVO();
        payload.setPatientName(emergency.getPatientName());
        payload.setPatientId(emergency.getPatientId() == null ? null : String.valueOf(emergency.getPatientId()));
        payload.setEmergencyNo(emergency.getEmergencyNo());
        payload.setTriageLevelText(levelText);
        payload.setDeptName(emergency.getDeptName());
        payload.setWaitMinutes(waitMinutes);
        payload.setTargetSeeMinutes(targetMinutes);
        return sysMessageService.sendSystemMessage(
                receiverId, receiverName, title, content,
                BizTypeEnum.EMERGENCY_WAIT.getType(), emergency.getId(),
                // warning 不是 urgent：全站 urgent 只留给危急值，催办把它挤占掉就等于把危急值埋了
                "warning", cn.hutool.json.JSONUtil.toJsonStr(payload), 0);
    }

    /**
     * 同科室的副高及以上职称在职员工（301~304 副主任、401~404 主任，
     * 口径单点在 {@link EmpTitleCode#SENIOR}）。
     *
     * <p>⚠ 2026-09-28（sql/174）：职称已从中文自由文本改为职称字典码，
     * 这里原来是 likeRight(title, "主任")，改完之后会**静默永远查不到人**
     * —— 候诊超时催办从此不再通知科里任何上级，且不报错。
     */
    private List<Long> deptLeaderIds(Long deptId) {
        if (deptId == null) {
            return List.of();
        }
        return systemFacadeService.listActiveEmployeesByTitles(deptId, EmpTitleCode.SENIOR)
                .stream().map(EmployeeBriefVO::getId).filter(Objects::nonNull).distinct().collect(Collectors.toList());
    }

    /**
     * 兜底接收人，配置值可以是用户名，也可以直接是员工ID。
     * 读不到/解析不出来一律返回 null —— 兜底逻辑本身不能再有静默失败，
     * 返回 null 由调用方按「这条没发出去」处理（下一轮再试），不发假的成功。
     *
     * <p><b>解析出来的兜底人不得是系统管理员</b>：这条链的目的是「急诊台没人接时还有人知道」，
     * 而超管不是临床处置岗——它在收件箱里既处理不了复评、也点不了办结（缺 portal:messages:edit），
     * 待办只会一直挂着。参数被填成 admin 时按「本轮不发」处理并告警，绝不把临床待办转嫁给信息科。
     */
    private Receiver fallbackReceiver() {
        try {
            String raw = systemFacadeService.findConfigValue(SystemConfigKeyConst.EMERGENCY_WAIT_FALLBACK_RECEIVER);
            if (!TextUtil.hasText(raw)) {
                return null;
            }
            raw = raw.trim();
            Long employeeId;
            String name = "兜底接收人";
            UserBriefVO user = systemFacadeService.findUserByName(raw);
            if (user != null) {
                if (user.getEmpId() == null) {
                    log.warn("[急诊候诊] 兜底接收人 {} 没有关联员工档案，无法接收站内信", raw);
                    return null;
                }
                employeeId = user.getEmpId();
                name = TextUtil.hasText(user.getRealName()) ? user.getRealName() : user.getUserName();
            } else {
                employeeId = Long.parseLong(raw);
            }
            if (systemFacadeService.hasRoleCode(employeeId, SYSTEM_ADMIN_ROLE_CODE)) {
                log.warn("[急诊候诊] 兜底接收人 {} 是系统管理员账号，不是临床处置岗，本轮不发；"
                                + "请把 {} 改成急诊台负责人（留空则由当日总值班接住）",
                        raw, SystemConfigKeyConst.EMERGENCY_WAIT_FALLBACK_RECEIVER);
                return null;
            }
            return new Receiver(employeeId, name);
        } catch (Exception ex) {
            log.warn("[急诊候诊] 读取兜底接收人配置 {} 失败：{}", SystemConfigKeyConst.EMERGENCY_WAIT_FALLBACK_RECEIVER, ex.getMessage());
            return null;
        }
    }

    private String getZoneByLevel(Integer level) {
        return EmergencyZoneEnum.zoneText(level);
    }

    /**
     * 交班弹框里的「待交班清单」口径：本科室未闭环（候诊/诊治中/留观）里
     * <b>无人指派的</b> + <b>挂在我名下的</b>。
     * <p>
     * 为什么不把"别人名下还在看的"也拉进来：那是他的交班内容，两张单混一张，
     * 事后就说不清"这个人到底是谁交出去的"。但<b>无主的行必须进清单</b> ——
     * 它谁都不交，正是 sql/145 之前那条急诊在池子里躺 288 小时的原因。
     */
    private LambdaQueryWrapper<Emergency> handoverScope(Long deptId, Long fromEmpId) {
        LambdaQueryWrapper<Emergency> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Emergency::getDeptId, deptId)
                .in(Emergency::getEmergencyStatus,
                        EmergencyStatusEnum.WAITING.getCode(),
                        EmergencyStatusEnum.TREATING.getCode(),
                        EmergencyStatusEnum.OBSERVATION.getCode());
        // fromEmpId 为 null = 科室级口径（班次交班要交代全科，含别人名下的），不过滤医生
        if (fromEmpId != null) {
            wrapper.and(w -> w.isNull(Emergency::getDoctorId).or().eq(Emergency::getDoctorId, fromEmpId));
        }
        // 无主的排最前：它是交班要解决的第一件事；同类里等得最久的排前
        wrapper.last("ORDER BY (doctor_id IS NULL) DESC, admission_time ASC");
        return wrapper;
    }

    // 留观时限（sql/153）：读时算两档，不落列

    @Override
    public List<EmergencyHandoverPendingVO> handoverPendingList(Long deptId, Boolean deptWide) {
        Long fromEmpId = requireCurrentEmployee();
        Long scopeDeptId = resolveHandoverDeptId(deptId);
        deptScopeService.assertDeptAccessible(scopeDeptId);
        // deptWide=true 只给班次交班用：那一张单交代的是全科病人，清单若仍按「我名下」出，
        // 弹框里看到的和后台要校验的就不是同一批人，提交必被「还有 N 条未点名」打回。
        return this.list(handoverScope(scopeDeptId, Boolean.TRUE.equals(deptWide) ? null : fromEmpId)).stream()
                .map(this::toPendingVO)
                .collect(Collectors.toList());
    }

    /**
     * 清单行出参。候诊时长/留观时长/两个档位<b>一律复用 {@link #toVO} 的算法</b>：
     * 同一件事在弹框和列表里算出两个数，值日的人第一个反应是"哪个是假的"。
     */
    private EmergencyHandoverPendingVO toPendingVO(Emergency entity) {
        BizEmergencyVO computed = toVO(entity);
        EmergencyHandoverPendingVO vo = new EmergencyHandoverPendingVO();
        vo.setEmergencyId(entity.getId());
        vo.setEmergencyNo(entity.getEmergencyNo());
        vo.setPatientId(entity.getPatientId());
        vo.setPatientName(entity.getPatientName());
        vo.setGender(entity.getGender());
        vo.setAge(entity.getAge());
        vo.setTriageLevel(entity.getTriageLevel());
        vo.setTriageLevelText(EmergencyTriageLevelEnum.getLabel(entity.getTriageLevel()));
        vo.setMewsScore(entity.getMewsScore());
        vo.setReevalDue(computed.getReevalDue());
        vo.setEmergencyStatus(entity.getEmergencyStatus());
        vo.setEmergencyStatusText(EmergencyStatusEnum.getLabel(entity.getEmergencyStatus()));
        vo.setDeptName(entity.getDeptName());
        vo.setChiefComplaint(entity.getChiefComplaint());
        vo.setDiagnosis(entity.getDiagnosis());
        vo.setDoctorId(entity.getDoctorId());
        vo.setDoctorName(entity.getDoctorName());
        vo.setPoolFlag(entity.getDoctorId() == null);
        vo.setAdmissionTime(entity.getAdmissionTime());
        vo.setTargetSeeMinutes(entity.getTargetSeeMinutes());
        vo.setWaitMinutes(computed.getWaitMinutes());
        vo.setOverdueLevel(computed.getOverdueLevel());
        vo.setOverdueText(computed.getOverdueText());
        vo.setObservationBed(entity.getObservationBed());
        vo.setObservationStartTime(entity.getObservationStartTime());
        vo.setObsHours(computed.getObsHours());
        vo.setObsLevel(computed.getObsLevel());
        vo.setObsLevelText(computed.getObsLevelText());
        return vo;
    }

    /**
     * 交班弹框的「本次口径」：类型、依据的班次、收尾窗口、可选的接班人、以及降级原因。
     *
     * <p>与 {@link #submitHandover} 共用 {@link #decideHandoverMode} 与两个候选人取数方法，
     * 所以「弹框说的」和「提交认的」不会各说一套（这类双份口径漂移过一次：下拉里全是本科室员工，
     * 提交时才被「接班人不在岗」打回）。
     */
    @Override
    public EmergencyHandoverContextVO handoverSubmitContext(Long deptId) {
        Long fromEmpId = requireCurrentEmployee();
        Long scopeDeptId = resolveHandoverDeptId(deptId);
        deptScopeService.assertDeptAccessible(scopeDeptId);
        DeptBriefVO dept = systemFacadeService.findDepartment(scopeDeptId);
        LocalDateTime now = LocalDateTime.now();
        ShiftSlot slot = resolveShift(scopeDeptId, fromEmpId, now);
        HandoverMode mode = decideHandoverMode(scopeDeptId, slot, now);
        boolean shiftType = mode.type() == EmergencyHandoverTypeEnum.SHIFT;

        EmergencyHandoverContextVO vo = new EmergencyHandoverContextVO();
        vo.setDeptId(scopeDeptId);
        vo.setDeptName(dept == null ? null : dept.getDeptName());
        vo.setHandoverType(mode.type().getCode());
        vo.setHandoverTypeText(mode.type().getLabel());
        vo.setDeptWide(shiftType);
        if (mode.slot() != null) {
            vo.setShiftId(mode.slot().shiftId());
            vo.setShiftName(mode.slot().name());
            vo.setScheduleDate(mode.slot().scheduleDate());
            vo.setShiftBegin(mode.slot().begin());
            vo.setShiftEnd(mode.slot().finish());
            vo.setWindowBegin(mode.slot().finish().minusMinutes(SHIFT_HANDOVER_LEAD_MINUTES));
            vo.setWindowEnd(mode.slot().finish().plusMinutes(SHIFT_HANDOVER_GRACE_MINUTES));
        }

        List<StaffScheduleBriefVO> pool = shiftType
                ? nextShiftDoctors(scopeDeptId, mode.slot())
                : dutyRosterFacadeService.listOnDutyStaff(now, 1, scopeDeptId, StaffTypeEnum.DOCTOR.getCode());
        String sourceText = shiftType ? "下一班在岗" : "当前在岗";
        LinkedHashMap<Long, EmergencyTakeCandidateVO> candidates = new LinkedHashMap<>();
        for (StaffScheduleBriefVO row : pool) {
            if (row.getEmployeeId() == null || Objects.equals(row.getEmployeeId(), fromEmpId)) {
                continue;
            }
            EmergencyTakeCandidateVO candidate = new EmergencyTakeCandidateVO();
            candidate.setEmpId(row.getEmployeeId());
            candidate.setEmpName(row.getEmployeeName());
            candidate.setDeptName(dept == null ? null : dept.getDeptName());
            candidate.setSourceText(sourceText);
            candidates.putIfAbsent(row.getEmployeeId(), candidate);
        }
        vo.setTakerCandidates(new ArrayList<>(candidates.values()));
        return vo;
    }

    /**
     * 近 N 天「该有班次交班单而没有」的班次清单。
     *
     * <p>缺班在库里没有任何痕迹（没有人点交班就不会有行），只能靠排班反推：
     * 该班排在岗医生 &gt; 0 人 ∧ 已过班次收尾窗口 ∧ 该班次没有 type=0 的单 ⇒ 缺班。
     * 排班为 0 人的班次（门诊班次挂在急诊科室名下这类）直接跳过，不制造假缺班。
     */
    @Override
    public List<EmergencyHandoverMissedVO> handoverMissedList(Integer days, Long deptId) {
        List<Long> scopeDeptIds = missedScopeDeptIds(deptId);
        if (scopeDeptIds.isEmpty()) {
            return List.of();
        }
        int span = days == null || days < 1 ? 7 : Math.min(days, 31);
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(span - 1L);
        LocalDateTime now = LocalDateTime.now();

        List<BizSchedule> schedules = bizScheduleMapper.selectList(new LambdaQueryWrapper<BizSchedule>()
                .eq(BizSchedule::getOrgType, 1)
                .in(BizSchedule::getOrgId, scopeDeptIds)
                .eq(BizSchedule::getStaffType, StaffTypeEnum.DOCTOR.getCode())
                .eq(BizSchedule::getDutyStatus, StaffDutyStatusEnum.WORK.getCode())
                // 只用生效的排班（已发布/已变更），与 onDutyAt 同一口径
                .in(BizSchedule::getPublishStatus,
                        PublishStatusEnum.PUBLISHED.getCode(), PublishStatusEnum.CHANGED.getCode())
                .between(BizSchedule::getScheduleDate, from, today)
                .isNotNull(BizSchedule::getShiftId)
                .orderByAsc(BizSchedule::getScheduleDate));
        if (schedules.isEmpty()) {
            return List.of();
        }

        Map<String, EmergencyHandover> handed = emergencyHandoverMapper.selectList(
                        new LambdaQueryWrapper<EmergencyHandover>()
                                .in(EmergencyHandover::getDeptId, scopeDeptIds)
                                .eq(EmergencyHandover::getHandoverType, EmergencyHandoverTypeEnum.SHIFT.getCode())
                                .between(EmergencyHandover::getScheduleDate, from, today))
                .stream()
                .collect(Collectors.toMap(
                        h -> shiftKey(h.getDeptId(), h.getShiftId(), h.getScheduleDate()), h -> h, (a, b) -> a));

        Map<String, List<BizSchedule>> groups = new LinkedHashMap<>();
        for (BizSchedule row : schedules) {
            if (row.getEmployeeId() == null) {
                continue;
            }
            groups.computeIfAbsent(shiftKey(row.getOrgId(), row.getShiftId(), row.getScheduleDate()),
                    k -> new ArrayList<>()).add(row);
        }

        List<EmergencyHandoverMissedVO> result = new ArrayList<>();
        Map<Long, String> deptNameCache = new HashMap<>();
        for (Map.Entry<String, List<BizSchedule>> entry : groups.entrySet()) {
            BizSchedule head = entry.getValue().get(0);
            LocalTime start = ShiftCoverUtil.parseShiftTime(head.getStartTime());
            LocalTime end = ShiftCoverUtil.parseShiftTime(head.getEndTime());
            if (start == null || end == null) {
                continue;
            }
            LocalDate day = head.getScheduleDate();
            LocalDateTime finish = end.isAfter(start) ? day.atTime(end) : day.plusDays(1).atTime(end);
            // 还没开放交班的班次不算缺：今天 16:00 的白班，11:00 就报缺班是噪声
            if (now.isBefore(finish.minusMinutes(SHIFT_HANDOVER_LEAD_MINUTES))) {
                continue;
            }
            long onDuty = entry.getValue().stream().map(BizSchedule::getEmployeeId).distinct().count();
            if (onDuty == 0) {
                continue;
            }
            String deptName = deptNameCache.computeIfAbsent(head.getOrgId(), id -> {
                DeptBriefVO d = systemFacadeService.findDepartment(id);
                return d == null ? null : d.getDeptName();
            });
            result.add(toMissedRow(head, deptName, (int) onDuty, handed.get(entry.getKey())));
        }
        result.sort(Comparator.comparing(EmergencyHandoverMissedVO::getScheduleDate)
                .thenComparing(EmergencyHandoverMissedVO::getStartTime).reversed());
        return result;
    }

    /**
     * 缺班对账的科室范围。
     *
     * <p>不传科室时不能取「读者本人的科室」：台账的读者是科主任/医务科/质控，
     * 他们挂在临床或职能科室，按本人科室算出来的缺班列表永远是空的（实测：医务科视角 0 条，
     * 而急诊医学科同期有 9 个班次没做班次交班）。缺班范围取「交班台账里出现过的科室」＝有急诊交班业务的科室。
     */
    private List<Long> missedScopeDeptIds(Long deptId) {
        if (deptId != null) {
            deptScopeService.assertDeptAccessible(deptId);
            return List.of(deptId);
        }
        LinkedHashSet<Long> ids = new LinkedHashSet<>(emergencyHandoverMapper.selectHandoverDeptIds());
        var user = UserUtils.getCurrentUser();
        if (user != null && user.getDeptId() != null) {
            ids.add(user.getDeptId());
        }
        return new ArrayList<>(ids);
    }

    private EmergencyHandoverMissedVO toMissedRow(BizSchedule head, String deptName, int onDuty,
                                                  EmergencyHandover handover) {
        EmergencyHandoverMissedVO vo = new EmergencyHandoverMissedVO();
        vo.setDeptId(head.getOrgId());
        vo.setDeptName(deptName);
        vo.setScheduleDate(head.getScheduleDate());
        vo.setShiftId(head.getShiftId());
        vo.setShiftName(clinicSourceFacadeService.findShiftName(head.getShiftId()));
        vo.setStartTime(head.getStartTime());
        vo.setEndTime(head.getEndTime());
        vo.setOnDutyCount(onDuty);
        vo.setSubmitted(handover != null);
        if (handover != null) {
            vo.setHandoverNo(handover.getHandoverNo());
            vo.setFromEmpName(handover.getFromEmpName());
            vo.setPeriodEnd(handover.getPeriodEnd());
        }
        return vo;
    }

    private static String shiftKey(Long deptId, Long shiftId, LocalDate day) {
        return deptId + "-" + shiftId + "-" + day;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submitHandover(EmergencyHandoverUpsertDTO submitDTO) {
        Long fromEmpId = requireCurrentEmployee();
        String fromEmpName = UserUtils.getCurrentUser().getRealName();
        if (!TextUtil.hasText(fromEmpName)) {
            EmployeeBriefVO me = systemFacadeService.findEmployee(fromEmpId);
            fromEmpName = me == null ? String.valueOf(fromEmpId) : me.getEmpName();
        }
        Long deptId = resolveHandoverDeptId(submitDTO.getDeptId());
        deptScopeService.assertDeptAccessible(deptId);
        DeptBriefVO dept = systemFacadeService.findDepartment(deptId);
        if (dept == null) {
            throw new BusinessException("交班科室不存在：" + deptId);
        }
        // 先判"是不是交给自己"再查员工状态：对着自己报"该员工已停用"是把人往错的方向查
        if (submitDTO.getTakeEmpId() != null && submitDTO.getTakeEmpId().equals(fromEmpId)) {
            throw new BusinessException("接班人不能是交出人本人：交给自己等于没有交接");
        }
        EmployeeBriefVO takeEmp = requireActiveEmployee(submitDTO.getTakeEmpId(), "接班人");

        LocalDateTime now = LocalDateTime.now();
        ShiftSlot slot = resolveShift(deptId, fromEmpId, now);
        // 类型不让前端传：同一个人 15:30 提交是班次交班，17:59 补点就是班内过户。
        // 判据全在服务端（是否处在本班收尾窗口 + 本班是否已交 + 下一班有没有在岗医生）。
        HandoverMode mode = decideHandoverMode(deptId, slot, now);
        // 班次交班是科室级的：覆盖全科未闭环（含别人名下的），否则「本班这一张」只交代了一半病人
        LinkedHashMap<Long, Emergency> scope = this.list(
                        handoverScope(deptId, mode.type() == EmergencyHandoverTypeEnum.SHIFT ? null : fromEmpId))
                .stream()
                .collect(Collectors.toMap(Emergency::getId, e -> e, (a, b) -> a, LinkedHashMap::new));
        List<EmergencyHandoverItemDTO> items = submitDTO.getItems() == null ? List.of() : submitDTO.getItems();
        // 业务规则（§4.3 第三类）：班次交班可以交空班——交班本是每班必签的制度记录，
        // 那一班确实没有未闭环患者时记「本班无未闭环患者」，否则每班都永远算缺班、缺班对账永远在报警。
        // 班内过户是给病人过户，没有病人就没有要交的东西，不能凭空造一条。
        if (items.isEmpty() && mode.type() == EmergencyHandoverTypeEnum.TRANSFER) {
            throw new BusinessException("班内过户没有需要移交的未闭环患者，无需交班；"
                    + "班次交班（本班收尾）才可以交空班");
        }
        LinkedHashMap<Long, EmergencyHandoverItemDTO> submitted = matchHandoverItems(items, scope);

        // 接续责任人：明细没单独指定就归整单接班人
        LinkedHashMap<Long, EmployeeBriefVO> takers = new LinkedHashMap<>();
        takers.put(takeEmp.getId(), takeEmp);
        LinkedHashMap<Long, Long> takeOf = new LinkedHashMap<>();
        for (EmergencyHandoverItemDTO item : items) {
            Long takeId = item.getTakeDoctorId() == null ? takeEmp.getId() : item.getTakeDoctorId();
            if (takeId.equals(fromEmpId)) {
                throw new BusinessException("接续责任人不能是交出人本人：" + scope.get(item.getEmergencyId()).getPatientName());
            }
            takers.computeIfAbsent(takeId, id -> requireActiveEmployee(id, "接续医生"));
            takeOf.put(item.getEmergencyId(), takeId);
        }

        if (mode.type() == EmergencyHandoverTypeEnum.SHIFT) {
            assertTakerIsNextShift(deptId, mode.slot(), takeEmp);
        } else {
            assertTakerOnDutyNow(deptId, takeEmp, now);
        }

        EmergencyHandover handover = new EmergencyHandover();
        handover.setHandoverNo(generateHandoverNo());
        handover.setDeptId(deptId);
        handover.setDeptName(dept.getDeptName());
        handover.setFromEmpId(fromEmpId);
        handover.setFromEmpName(fromEmpName);
        handover.setTakeEmpId(takeEmp.getId());
        handover.setTakeEmpName(takeEmp.getEmpName());
        handover.setHandoverType(mode.type().getCode());
        handover.setShiftId(mode.slot() == null ? null : mode.slot().shiftId());
        handover.setScheduleDate(mode.slot() == null ? null : mode.slot().scheduleDate());
        handover.setShiftName(mode.slot() == null ? null : mode.slot().name());
        // 班次交班的时段就是这一整班（08:00~16:00），个人过户才按「上一段责任终点 ~ 此刻」接续
        handover.setPeriodBegin(mode.type() == EmergencyHandoverTypeEnum.SHIFT
                ? mode.slot().begin()
                : handoverPeriodBegin(fromEmpId, deptId, mode.slot(), now));
        handover.setPeriodEnd(now);
        handover.setRemark(cutText(submitDTO.getRemark(), 500));
        handover.setPendingCount(scope.size());
        handover.setPoolCount((int) scope.values().stream().filter(e -> e.getDoctorId() == null).count());
        handover.setOverdueCount((int) scope.values().stream()
                .filter(e -> overdueOf(e) > 0).count());
        handover.setObservationCount((int) scope.values().stream()
                .filter(e -> Objects.equals(e.getEmergencyStatus(), EmergencyStatusEnum.OBSERVATION.getCode())).count());
        handover.setObsOverLimitCount((int) scope.values().stream()
                .filter(e -> obsLevelOf(e) >= 2).count());
        try {
            emergencyHandoverMapper.insert(handover);
        } catch (DuplicateKeyException dup) {
            // 「一班一张」的最终裁判是库里的 uk_shift_handover：两人同时判出班次交班时，
            // 后到的那张必撞唯一键，转成业务提示而不是 500。
            throw new BusinessException("本班次（" + shiftWindowText(mode.slot())
                    + "）的班次交班已被他人提交，请改按班内过户重新提交");
        }

        for (Emergency emergency : scope.values()) {
            EmergencyHandoverItemDTO item = submitted.get(emergency.getId());
            EmployeeBriefVO taker = takers.get(takeOf.get(emergency.getId()));
            emergencyHandoverItemMapper.insert(toHandoverItem(handover, emergency, item, taker, fromEmpId));
            transferResponsibility(emergency, taker, fromEmpId);
        }
        notifyTakers(handover, scope, submitted, takeOf, takers);
        log.info("[急诊交班] {} 向 {} 移交 {} 科室 {} 人（其中无主 {} 人），类型 {}，单号 {}{}",
                fromEmpName, takeEmp.getEmpName(), dept.getDeptName(), scope.size(),
                handover.getPoolCount(), mode.type().getLabel(), handover.getHandoverNo(),
                mode.fallbackReason() == null ? "" : "（降级原因：" + mode.fallbackReason() + "）");
        return handover.getId();
    }

    /**
     * 班次自动承接（定时任务入口，每轮跑一次，天然幂等：接完的行不再满足条件）。
     *
     * <p>三个判定条件，窄到不会抢人：
     * <ol>
     *   <li>该医生此刻在<b>全院任何科室</b>都不在岗 —— 跨科支援的医生不能被本科室抢走；</li>
     *   <li>本科室此刻在岗医生<b>恰好 1 人</b> —— 0 人没人接、多人分不清谁接，两种都不猜，留给人工交班；</li>
     *   <li>只动未闭环（候诊 / 诊治中 / 留观）的行，已转归、已离院的永不触碰。</li>
     * </ol>
     * 科室之间互相不影响：一个科室出错只记日志，其余照跑（承接本身可重入，下一轮会重试）。
     */
    @Override
    public int autoTakeOverByShift() {
        LocalDateTime now = LocalDateTime.now();
        List<Emergency> open = this.list(new LambdaQueryWrapper<Emergency>()
                .in(Emergency::getEmergencyStatus, EmergencyStatusEnum.WAITING.getCode(),
                        EmergencyStatusEnum.TREATING.getCode(), EmergencyStatusEnum.OBSERVATION.getCode())
                .orderByAsc(Emergency::getAdmissionTime));
        if (open.isEmpty()) {
            return 0;
        }
        // 全院在岗医生一次取全：判「他是不是真的走了」不能只看本科室排班
        Set<Long> onDutyAnywhere = dutyRosterFacadeService
                .listOnDutyStaff(now, null, null, StaffTypeEnum.DOCTOR.getCode()).stream()
                .map(StaffScheduleBriefVO::getEmployeeId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, List<Emergency>> byDept = open.stream()
                .filter(e -> e.getDeptId() != null)
                .collect(Collectors.groupingBy(Emergency::getDeptId, LinkedHashMap::new, Collectors.toList()));

        int moved = 0;
        for (Map.Entry<Long, List<Emergency>> entry : byDept.entrySet()) {
            Long deptId = entry.getKey();
            List<Emergency> orphan = entry.getValue().stream()
                    .filter(e -> e.getDoctorId() == null || !onDutyAnywhere.contains(e.getDoctorId()))
                    .collect(Collectors.toList());
            if (orphan.isEmpty()) {
                continue;
            }
            List<StaffScheduleBriefVO> onDuty = dutyRosterFacadeService
                    .listOnDutyStaff(now, 1, deptId, StaffTypeEnum.DOCTOR.getCode());
            if (onDuty.size() != 1) {
                log.info("[急诊交班] 科室 {} 有 {} 条待承接，但在岗医生 {} 人，不自动派，留人工交班",
                        deptId, orphan.size(), onDuty.size());
                continue;
            }
            Long takeId = onDuty.get(0).getEmployeeId();
            if (takeId == null) {
                continue;
            }
            try {
                EmployeeBriefVO taker = requireActiveEmployee(takeId, "当班医生");
                moved += autoTakeOverDept(deptId, orphan, taker, now);
            } catch (Exception e) {
                log.error("[急诊交班] 科室 {} 自动承接失败：{}", deptId, e.getMessage(), e);
            }
        }
        return moved;
    }

    /**
     * 一个科室一次承接：落一张交班单（交出人记「上一班」）+ 逐条明细 + 责任人/叫号/挂号单换人 + 接收待办。
     * 与 {@link #submitHandover} 共用同一套明细与转移逻辑，避免「自动承接」变成第二套事实。
     */
    private int autoTakeOverDept(Long deptId, List<Emergency> rows, EmployeeBriefVO taker, LocalDateTime now) {
        DeptBriefVO dept = systemFacadeService.findDepartment(deptId);
        String deptName = dept == null ? "急诊" : dept.getDeptName();

        Set<Long> fromIds = rows.stream().map(Emergency::getDoctorId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        boolean singleFrom = fromIds.size() == 1;
        Long fromEmpId = singleFrom ? fromIds.iterator().next() : 0L;
        String fromEmpName = singleFrom
                ? rows.stream().map(Emergency::getDoctorName).filter(TextUtil::hasText).findFirst().orElse("上一班医生")
                : "上一班（多人）";

        int pool = (int) rows.stream().filter(e -> e.getDoctorId() == null).count();
        EmergencyHandover handover = new EmergencyHandover();
        handover.setHandoverNo(generateHandoverNo());
        handover.setDeptId(deptId);
        handover.setDeptName(deptName);
        handover.setFromEmpId(fromEmpId);
        handover.setFromEmpName(fromEmpName);
        handover.setTakeEmpId(taker.getId());
        handover.setTakeEmpName(taker.getEmpName());
        // 系统开单没有「交出人当班排班」，班次名留空，不编造
        handover.setShiftName(null);
        // 自动承接按班内过户记账：它是多来源拼单（from_emp_id 可能是 0 = 上一班多人），
        // 不满足「一科一班一张」的口径，写进班次交班会让台账把「没人交班」记成「已交」。
        handover.setHandoverType(EmergencyHandoverTypeEnum.TRANSFER.getCode());
        handover.setShiftId(null);
        handover.setScheduleDate(null);
        LocalDateTime lastEnd = singleFrom ? emergencyHandoverMapper.selectLastPeriodEnd(fromEmpId, deptId) : null;
        handover.setPeriodBegin(lastEnd == null ? TimeUtil.dayStart(now.toLocalDate()) : lastEnd);
        handover.setPeriodEnd(now);
        handover.setPendingCount(rows.size());
        handover.setPoolCount(pool);
        handover.setOverdueCount((int) rows.stream().filter(e -> overdueOf(e) > 0).count());
        handover.setObservationCount((int) rows.stream()
                .filter(e -> Objects.equals(e.getEmergencyStatus(), EmergencyStatusEnum.OBSERVATION.getCode())).count());
        handover.setObsOverLimitCount((int) rows.stream().filter(e -> obsLevelOf(e) >= 2).count());
        handover.setRemark(cutText("班次自动承接：上一班下班后未闭环 " + rows.size() + " 人（其中无人负责 " + pool
                + " 人）已自动转给当班医生 " + taker.getEmpName() + "；如与实情不符，在医生站重新交班更正。", 500));
        emergencyHandoverMapper.insert(handover);

        LinkedHashMap<Long, Emergency> scope = new LinkedHashMap<>();
        LinkedHashMap<Long, EmergencyHandoverItemDTO> submitted = new LinkedHashMap<>();
        LinkedHashMap<Long, Long> takeOf = new LinkedHashMap<>();
        LinkedHashMap<Long, EmployeeBriefVO> takers = new LinkedHashMap<>();
        takers.put(taker.getId(), taker);

        for (Emergency emergency : rows) {
            EmergencyHandoverItemDTO item = new EmergencyHandoverItemDTO();
            item.setEmergencyId(emergency.getId());
            item.setDisposition("班次自动承接，接班后核对病情与去向");
            // 明细定格「转移前」的原负责医生，所以必须先落明细再改责任人
            emergencyHandoverItemMapper.insert(
                    toHandoverItem(handover, emergency, item, taker, emergency.getDoctorId()));
            transferResponsibility(emergency, taker, emergency.getDoctorId());
            scope.put(emergency.getId(), emergency);
            submitted.put(emergency.getId(), item);
            takeOf.put(emergency.getId(), taker.getId());
        }
        notifyTakers(handover, scope, submitted, takeOf, takers);
        log.info("[急诊交班] 班次自动承接：{} 科室 {} 人（其中无主 {} 人）→ {}，单号 {}",
                deptName, rows.size(), pool, taker.getEmpName(), handover.getHandoverNo());
        return rows.size();
    }

    /**
     * 明细完整性核对：多交、重交、少交都在此拦住。
     * <p>
     * <b>"少交就拒绝"是本功能的支点</b>。原先急诊的池子之所以永远清不掉，
     * 就是因为交班是口头动作 —— 没人需要为"这条我漏了"负责。现在漏一条就提交不了，
     * 并且台账上留下了每一条的接续责任人。
     */
    private LinkedHashMap<Long, EmergencyHandoverItemDTO> matchHandoverItems(
            List<EmergencyHandoverItemDTO> items, LinkedHashMap<Long, Emergency> scope) {
        LinkedHashMap<Long, EmergencyHandoverItemDTO> submitted = new LinkedHashMap<>();
        for (EmergencyHandoverItemDTO item : items) {
            Emergency emergency = scope.get(item.getEmergencyId());
            if (emergency == null) {
                throw new BusinessException("记录 " + item.getEmergencyId()
                        + " 不在待交班清单（已闭环、已移交，或不属于本科室），请刷新清单后重试");
            }
            if (submitted.put(item.getEmergencyId(), item) != null) {
                throw new BusinessException("同一条急诊重复提交：" + emergency.getPatientName());
            }
        }
        List<String> missing = scope.values().stream()
                .filter(e -> !submitted.containsKey(e.getId()))
                .map(e -> e.getPatientName() + "(" + e.getEmergencyNo() + ")")
                .collect(Collectors.toList());
        if (!missing.isEmpty()) {
            throw new BusinessException("还有 " + missing.size() + " 条未点名移交："
                    + String.join("、", missing.stream().limit(10).collect(Collectors.toList()))
                    + (missing.size() > 10 ? " 等" : ""));
        }
        return submitted;
    }

    private EmergencyHandoverItem toHandoverItem(EmergencyHandover handover, Emergency emergency,
                                                 EmergencyHandoverItemDTO item, EmployeeBriefVO taker, Long fromEmpId) {
        EmergencyHandoverItem row = new EmergencyHandoverItem();
        row.setHandoverId(handover.getId());
        row.setEmergencyId(emergency.getId());
        row.setEmergencyNo(emergency.getEmergencyNo());
        row.setPatientId(emergency.getPatientId());
        row.setPatientName(emergency.getPatientName());
        row.setTriageLevel(emergency.getTriageLevel());
        row.setMewsScore(emergency.getMewsScore());
        // 交班时待复评的行要显式定格：接班的人第一件事是去复评，不是接着等
        row.setReevalDue(reevalDueOf(emergency, waitMinutesOf(emergency)));
        row.setEmergencyStatus(emergency.getEmergencyStatus());
        row.setFromDoctorId(emergency.getDoctorId());
        row.setFromDoctorName(emergency.getDoctorName());
        row.setTakeDoctorId(taker.getId());
        row.setTakeDoctorName(taker.getEmpName());
        // 文本先截后存：入参层不设 @Size，超长写库会撞 Data too long → 交班失败还看不出原因
        row.setDisposition(cutText(item.getDisposition().trim(), 100));
        row.setHandoverNote(TextUtil.hasText(item.getHandoverNote()) ? cutText(item.getHandoverNote().trim(), 300) : null);
        row.setWaitMinutes(waitMinutesOf(emergency));
        row.setObsHours(obsHoursOf(emergency));
        row.setOverdueLevel(overdueOf(emergency));
        return row;
    }

    /**
     * 责任转移：把这条急诊的负责医生换成接续责任人，并带上 assign_type=5-交班承接。
     * <p>
     * 只动「无主的」和「交出人名下的」两行（清单口径本身就只能查出这两类，这里是二次收口），
     * 别人的行不碰。挂号单与叫号队列同步换人 —— 医生站叫号按候诊队列的医师ID=我收口，
     * 只改急诊记录的话接班人在工作站上看不见接手的人，"交到了他手上"就是空话。
     */
    private void transferResponsibility(Emergency emergency, EmployeeBriefVO taker, Long fromEmpId) {
        if (emergency.getDoctorId() != null && !emergency.getDoctorId().equals(fromEmpId)) {
            return;
        }
        emergency.setDoctorId(taker.getId());
        emergency.setDoctorName(taker.getEmpName());
        emergency.setAssignType(EmergencyAssignTypeEnum.HANDOVER_TAKE.getCode());
        // 「未派单原因」是入池那一刻的事实，但这一列的界面语义是"现在为什么还没人负责"；
        // 人已经落定还留着它，列表上就会出现「有医生 + 写着无主原因」的自相矛盾行。留痕在台账的明细里。
        // 必须用 UpdateWrapper 显式 set null：updateById 默认跳过实体里的 null 字段，置空根本不落库。
        this.update(new LambdaUpdateWrapper<Emergency>()
                .eq(Emergency::getId, emergency.getId())
                .set(Emergency::getDoctorId, taker.getId())
                .set(Emergency::getDoctorName, taker.getEmpName())
                .set(Emergency::getAssignType, EmergencyAssignTypeEnum.HANDOVER_TAKE.getCode())
                .set(Emergency::getUnassignedReason, null));
        emergency.setUnassignedReason(null);

        // 挂号单与叫号队列同步换人。这里<b>不能</b>复用 findEmergencyAppoint(patientId)：
        // 它取的是「该患者最近一张急诊号」，同一个人第二次进急诊就会错抓到上一次那趟就诊，
        // 交班会把不该动的历史记录改掉医生。登记时队列短号固定是「急 + 急诊号后 5 位」，
        // 按它加患者定位出来的才是本次就诊。
        Queue queue = findEmergencyQueueOf(emergency);
        if (queue == null) {
            return;
        }
        if (queue.getDoctorId() == null || queue.getDoctorId().equals(fromEmpId)) {
            queue.setDoctorId(taker.getId());
            queue.setDoctorName(taker.getEmpName());
            queueMapper.updateById(queue);
        }
        AppointInfo appointInfo = appointInfoMapper.selectById(queue.getRegistId());
        if (appointInfo != null && (appointInfo.getDoctorId() == null || appointInfo.getDoctorId().equals(fromEmpId))) {
            appointInfo.setDoctorId(taker.getId());
            appointInfo.setDoctorName(taker.getEmpName());
            appointInfoMapper.updateById(appointInfo);
        }
    }

    /**
     * 本次急诊对应的叫号队列行（按「急+急诊号后 5 位」+ 患者定位，不是"该患者最近一张号"）
     */
    private Queue findEmergencyQueueOf(Emergency emergency) {
        String erNo = emergency.getEmergencyNo();
        if (!TextUtil.hasText(erNo) || erNo.length() < 5) {
            return null;
        }
        return queueMapper.selectOne(new LambdaQueryWrapper<Queue>()
                .eq(Queue::getQueueNo, "急" + erNo.substring(erNo.length() - 5))
                .eq(Queue::getPatientId, emergency.getPatientId())
                .orderByDesc(Queue::getId)
                .last("LIMIT 1"));
    }

    /**
     * 每位接续医生一条待办（同一人接手多条不刷屏）：交班的闭环点是"他知道有人被交给他了"
     */
    private void notifyTakers(EmergencyHandover handover, LinkedHashMap<Long, Emergency> scope,
                              LinkedHashMap<Long, EmergencyHandoverItemDTO> submitted,
                              LinkedHashMap<Long, Long> takeOf, LinkedHashMap<Long, EmployeeBriefVO> takers) {
        LinkedHashMap<Long, List<Emergency>> byTaker = new LinkedHashMap<>();
        scope.values().forEach(e -> byTaker
                .computeIfAbsent(takeOf.get(e.getId()), id -> new ArrayList<>()).add(e));
        byTaker.forEach((takerId, list) -> {
            EmployeeBriefVO taker = takers.get(takerId);
            String detail = list.stream()
                    .map(e -> {
                        BizEmergencyVO computed = toVO(e);
                        String stay = computed.getWaitMinutes() != null ? "候诊 " + computed.getWaitMinutes() + " 分钟" : "";
                        if (computed.getObsHours() != null) {
                            stay = (TextUtil.hasText(stay) ? stay + "，" : "") + "留观 " + computed.getObsHours() + " 小时";
                        }
                        return e.getPatientName() + "(" + e.getEmergencyNo() + ")："
                                + submitted.get(e.getId()).getDisposition()
                                + (TextUtil.hasText(stay) ? "；" + stay : "");
                    })
                    .collect(Collectors.joining("\n"));
            String content = handover.getFromEmpName() + " 在 " + handover.getDeptName()
                    + " 交班，共移交 " + list.size() + " 人，请立即查看病历确认接手：\n" + detail;
            EmergencyHandoverPayloadVO payload = new EmergencyHandoverPayloadVO();
            payload.setHandoverNo(handover.getHandoverNo());
            payload.setDeptName(handover.getDeptName());
            payload.setFromEmpName(handover.getFromEmpName());
            payload.setCount(list.size());
            sysMessageService.sendSystemMessage(takerId,
                    taker == null ? "站内用户" : taker.getEmpName(),
                    "急诊交班接收：" + handover.getFromEmpName() + " → "
                            + (taker == null ? "接续医生" : taker.getEmpName()) + "（" + list.size() + " 人）",
                    content, BizTypeEnum.EMERGENCY_HANDOVER.getType(), handover.getId(),
                    // warning：交班接收要当天处理，但不至于和危急值抢 urgent 这一档
                    "warning", cn.hutool.json.JSONUtil.toJsonStr(payload), 0);
        });
    }

    @Override
    public PageResult<EmergencyHandoverVO> handoverListPage(EmergencyHandoverPageQueryDTO queryDTO) {
        LambdaQueryWrapper<EmergencyHandover> wrapper = new LambdaQueryWrapper<>();
        List<Long> scoped = deptScopeService.scopedDeptIds(queryDTO.getDeptId());
        wrapper.in(scoped != null, EmergencyHandover::getDeptId, scoped)
                .eq(queryDTO.getHandoverType() != null, EmergencyHandover::getHandoverType, queryDTO.getHandoverType())
                .and(TextUtil.hasText(queryDTO.getKeyword()), w -> w
                        .like(EmergencyHandover::getHandoverNo, queryDTO.getKeyword())
                        .or().like(EmergencyHandover::getFromEmpName, queryDTO.getKeyword())
                        .or().like(EmergencyHandover::getTakeEmpName, queryDTO.getKeyword())
                        // 交过的患者也要能搜到：台账最常见的用法是"这个人上次是谁交的"
                        .or().apply("EXISTS (SELECT 1 FROM biz_emergency_handover_item i "
                                        + "WHERE i.handover_id = biz_emergency_handover.id AND i.del_flag = 0 "
                                        + "AND (i.patient_name LIKE CONCAT('%', {0}, '%') OR i.emergency_no LIKE CONCAT('%', {0}, '%')))",
                                queryDTO.getKeyword()))
                .orderByDesc(EmergencyHandover::getPeriodEnd);
        Page<EmergencyHandover> page = emergencyHandoverMapper.selectPage(
                new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize()), wrapper);
        List<EmergencyHandoverVO> records = page.getRecords() == null ? List.of()
                : page.getRecords().stream().map(this::toHandoverVO)
                .collect(Collectors.toList());
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    /**
     * 台账行出参：类型文案由枚举出。
     * 历史行（sql/636 之前）handover_type 一律回填 1，不会被当成「班次交班」混进节拍。
     */
    private EmergencyHandoverVO toHandoverVO(EmergencyHandover handover) {
        EmergencyHandoverVO vo = BeanUtil.copyProperties(handover, EmergencyHandoverVO.class);
        vo.setHandoverTypeText(EmergencyHandoverTypeEnum.getLabel(handover.getHandoverType()));
        return vo;
    }

    @Override
    public EmergencyHandoverDetailVO handoverDetailById(Long id) {
        EmergencyHandover handover = emergencyHandoverMapper.selectById(id);
        if (handover == null) {
            throw new BusinessException("交班单不存在");
        }
        deptScopeService.assertDeptAccessible(handover.getDeptId());
        EmergencyHandoverDetailVO detail = new EmergencyHandoverDetailVO();
        detail.setHandover(toHandoverVO(handover));
        detail.setItems(emergencyHandoverItemMapper.selectList(new LambdaQueryWrapper<EmergencyHandoverItem>()
                        .eq(EmergencyHandoverItem::getHandoverId, id)
                        .orderByAsc(EmergencyHandoverItem::getId))
                .stream().map(this::toItemVO).collect(Collectors.toList()));
        return detail;
    }

    private EmergencyHandoverItemVO toItemVO(EmergencyHandoverItem item) {
        EmergencyHandoverItemVO vo = BeanUtil.copyProperties(item, EmergencyHandoverItemVO.class);
        vo.setTriageLevelText(EmergencyTriageLevelEnum.getLabel(item.getTriageLevel()));
        vo.setEmergencyStatusText(EmergencyStatusEnum.getLabel(item.getEmergencyStatus()));
        vo.setOverdueText(EmergencyWaitPolicy.overdueText(item.getOverdueLevel() == null ? 0 : item.getOverdueLevel()));
        return vo;
    }

    /**
     * 扫描「留观中且已超过上限档」的急诊，向该负责的人写站内信待办。
     * <p>
     * 只催上限档（默认 72 小时），不催预警档（48 小时）：预警在榜单上看得见就够，
     * 提前 24 小时发信会让同一个人被催两次，收敛链白白拉长一倍。
     * 阶梯与判重完全沿用候诊升级那一套（医生 → 当班 → 主任 → 急诊台兜底，每人只催一次）。
     */
    @Override
    public int escalateObservation() {
        LambdaQueryWrapper<Emergency> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Emergency::getEmergencyStatus, EmergencyStatusEnum.OBSERVATION.getCode())
                .isNotNull(Emergency::getObservationStartTime)
                .apply(OBS_OVER_SQL, obsThresholdOfMax())
                .orderByAsc(Emergency::getObservationStartTime);
        List<Emergency> overdue = this.list(wrapper);
        int sent = 0;
        for (Emergency emergency : overdue) {
            try {
                sent += escalateObservationOne(emergency);
            } catch (Exception ex) {
                log.error("[急诊留观] {} 超时限催办失败：{}", emergency.getEmergencyNo(), ex.getMessage(), ex);
            }
        }
        if (sent > 0) {
            log.warn("[急诊留观] 超时限催办完成：本次发出 {} 条待办", sent);
        }
        return sent;
    }

    // 留观超时限升级（第 3 步的另一半：让长期占用留观床的人被追问去向）

    private int escalateObservationOne(Emergency emergency) {
        Long obsHours = obsHoursOf(emergency);
        if (obsHours == null || obsLevelOf(emergency) < 2) {
            return 0;
        }
        Set<Long> receivers = new LinkedHashSet<>();
        if (emergency.getDoctorId() != null) {
            receivers.add(emergency.getDoctorId());
        }
        // 留观患者往往由值班组共管：主管医生不在（换班/下班）时，当班医生与科室主任一并进阶梯
        onDutyErSchedules(emergency.getDeptId()).forEach(s -> receivers.add(s.getDoctorId()));
        receivers.addAll(deptLeaderIds(emergency.getDeptId()));

        List<Long> alreadySent = sysMessageService.receiverIdsOfBiz(BizTypeEnum.EMERGENCY_OBS.getType(), emergency.getId());
        receivers.removeAll(alreadySent);
        if (receivers.isEmpty()) {
            // 与候诊升级同一条阶梯的倒数第二级：本科室（主管医生/当班医生/科主任）都催过了，
            // 留给床位的争议（"该转哪个科""哪个科肯收"）只有总值班能跨科拍板。
            DutyOfficerVO officer = dutyRosterService.current();
            DutyOfficerBriefVO duty = null;
            if (officer != null) {
                duty = new DutyOfficerBriefVO();
                duty.setEmployeeId(officer.getEmployeeId());
                duty.setEmployeeName(officer.getEmployeeName());
            }
            if (duty != null && duty.getEmployeeId() != null && !alreadySent.contains(duty.getEmployeeId())) {
                receivers.add(duty.getEmployeeId());
            }
        }
        if (receivers.isEmpty()) {
            Receiver fallback = fallbackReceiver();
            if (fallback != null && !alreadySent.contains(fallback.employeeId())) {
                receivers.add(fallback.employeeId());
            }
        }
        if (receivers.isEmpty()) {
            return 0;
        }

        String content = String.format(
                "急诊 %s 患者 %s 已留观 %s 小时（本科上限 %d 小时），床位被长期占用。"
                        + "请立即评估去向：转住院、离院，或写明继续留观的理由。",
                emergency.getEmergencyNo(), emergency.getPatientName(), obsHours, obsPolicy.maxHours());
        int sent = 0;
        for (Long receiverId : receivers) {
            EmergencyObsTimeoutPayloadVO payload = new EmergencyObsTimeoutPayloadVO();
            payload.setPatientName(emergency.getPatientName());
            payload.setEmergencyNo(emergency.getEmergencyNo());
            payload.setDeptName(emergency.getDeptName());
            payload.setObsHours(obsHours);
            payload.setObservationBed(emergency.getObservationBed());
            if (sysMessageService.sendSystemMessage(receiverId, employeeNameOf(receiverId),
                    "急诊留观超时限：" + emergency.getPatientName() + "（已 " + obsHours + " 小时）",
                    content, BizTypeEnum.EMERGENCY_OBS.getType(), emergency.getId(),
                    "warning", cn.hutool.json.JSONUtil.toJsonStr(payload), 0)) {
                sent++;
            }
        }
        return sent;
    }

    private String employeeNameOf(Long empId) {
        EmployeeBriefVO emp = systemFacadeService.findEmployee(empId);
        return emp != null && TextUtil.hasText(emp.getEmpName()) ? emp.getEmpName() : "站内用户";
    }

    // ==================== 分诊复评（MEWS + 候诊超时复评） ====================

    /**
     * MEWS 现算（登记与复评共用）：JSON/文本体征 + 意识码值 → 总分。
     * 解析失败/全缺项时按 0 分收口——评分是辅助，缺项不能把登记流程堵死，
     * 但界面必须提示「意识未采」，这件事由出参的 consciousnessMissing 负责。
     */
    private int mewsScoreOf(String vitalSigns, Integer consciousness) {
        return EmergencyMewsRules.score(new EmergencyMewsRules.MewsInput(
                EmergencyTriageRules.parse(vitalSigns), consciousness)).score();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reevaluate(EmergencyReevalDTO reevalDTO) {
        Emergency emergency = this.getById(reevalDTO.getId());
        if (emergency == null) {
            throw new BusinessException("急诊记录不存在");
        }
        deptScopeService.assertDeptAccessible(emergency.getDeptId());
        if (!waitingNow(emergency)) {
            // 只给候诊中的人复评：已接诊的患者归医生管（级别调整走医生站），
            // 已闭环的再改级别是在篡改历史定级
            throw new BusinessException("仅候诊中的急诊可以复评分级（已接诊或已闭环的记录不能改级）");
        }
        Integer before = emergency.getTriageLevel();
        Integer after = reevalDTO.getTriageLevel();
        // 只升不降：数字越小越危重，「升级」= 新级别数值 ≤ 原级别。
        // 前端禁用降级选项只是第一道，这里是无路可绕的第二道（API 直连、脚本调用都拦得住）
        if (after == null || before != null && after > before) {
            throw new BusinessException("复评只升不降：不能将分诊级别调轻（当前 "
                    + EmergencyTriageLevelEnum.getLabel(before) + "）");
        }

        // 体征：传了用新的（复测），没传沿用登记的——两种情况都写进流水，台账能看出有没有复测
        String vitalSigns = TextUtil.hasText(reevalDTO.getVitalSigns())
                ? reevalDTO.getVitalSigns() : emergency.getVitalSigns();
        int mews = mewsScoreOf(vitalSigns, reevalDTO.getConsciousness());

        boolean upgraded = before == null || after < before;
        emergency.setTriageLevel(after);
        emergency.setZone(getZoneByLevel(after));
        // 时限快照跟着新级别重算：III 级等成 I 级，应接诊时限从 30 分钟变 0（即刻），
        // 不重算的话升级了个寂寞——超时判定还在按老级别放水
        emergency.setTargetSeeMinutes(waitPolicy.deadlineMinutes(after));
        emergency.setConsciousness(reevalDTO.getConsciousness());
        emergency.setVitalSigns(vitalSigns);
        emergency.setMewsScore(mews);
        emergency.setLastReevalTime(LocalDateTime.now());
        emergency.setReevalCount((emergency.getReevalCount() == null ? 0 : emergency.getReevalCount()) + 1);
        // 守卫下沉到 WHERE：仅候诊中可复评，并发接诊时后到者 0 行失败
        boolean changed = this.update(emergency, new LambdaUpdateWrapper<Emergency>()
                .eq(Emergency::getId, emergency.getId())
                .eq(Emergency::getEmergencyStatus, EmergencyStatusEnum.WAITING.getCode()));
        if (!changed) {
            throw new BusinessException("该急诊记录状态已变更（可能已被接诊），请刷新后重试");
        }

        EmergencyReeval history = new EmergencyReeval();
        history.setEmergencyId(emergency.getId());
        history.setEmergencyNo(emergency.getEmergencyNo());
        history.setPatientName(emergency.getPatientName());
        history.setTriageLevelBefore(before);
        history.setTriageLevelAfter(after);
        history.setMewsScore(mews);
        history.setConsciousness(reevalDTO.getConsciousness());
        history.setVitalSigns(vitalSigns);
        // 原因先截后存：入参层不加 @Size，超长写库会撞 Data too long → 复评失败还看不出原因
        history.setReason(TextUtil.cut(reevalDTO.getReason().trim(), 500));
        emergencyReevalMapper.insert(history);

        // 队列行的分级同步：医生站叫号按 triage_level 排序，级别调了队列不调，
        // 「I 级心梗排在 IV 级扭伤前面」在升级这一刻就悄悄失效了
        syncQueueTriageLevel(emergency, after);

        if (upgraded) {
            notifyLevelUpgrade(emergency, before, after, history.getReason());
        }
        // 复评做完了，「复评到期」催办就该从分诊台收件箱消失：不管是从待办弹框复评，
        // 还是直接在分诊工作台复评，留一条「请复评」在那里等于让下一个人再空跑一次
        sysMessageService.closeTodoByBiz(BizTypeEnum.EMERGENCY_REEVAL.getType(), emergency.getId(),
                MessageHandleStatusEnum.PROCESSED.getCode());
        log.info("[急诊分诊] 复评：{} {}（{} → {}，MEWS {}），原因：{}",
                emergency.getEmergencyNo(), emergency.getPatientName(),
                EmergencyTriageLevelEnum.getLabel(before), EmergencyTriageLevelEnum.getLabel(after),
                mews, history.getReason());
    }

    /**
     * 复评后把叫号队列行的分级改掉（只改候诊中的队列行；已接诊的队列行不碰）
     */
    private void syncQueueTriageLevel(Emergency emergency, Integer after) {
        Queue queue = findEmergencyQueueOf(emergency);
        if (queue == null || !Objects.equals(queue.getQueueStatus(), QueueStatusEnum.WAITING.getCode())) {
            return;
        }
        queue.setTriageLevel(after);
        queue.setTriageStatus(after != null ? 1 : 0);
        queueMapper.updateById(queue);
    }

    @Override
    public List<EmergencyReevalVO> reevalList(Long emergencyId) {
        if (emergencyId == null) {
            return List.of();
        }
        return emergencyReevalMapper.selectList(new LambdaQueryWrapper<EmergencyReeval>()
                        .eq(EmergencyReeval::getEmergencyId, emergencyId)
                        .orderByAsc(EmergencyReeval::getId))
                .stream().map(this::toReevalVO).collect(Collectors.toList());
    }

    private EmergencyReevalVO toReevalVO(EmergencyReeval row) {
        EmergencyReevalVO vo = new EmergencyReevalVO();
        vo.setId(row.getId());
        vo.setEmergencyId(row.getEmergencyId());
        vo.setEmergencyNo(row.getEmergencyNo());
        vo.setPatientName(row.getPatientName());
        vo.setTriageLevelBefore(row.getTriageLevelBefore());
        vo.setTriageLevelBeforeText(EmergencyTriageLevelEnum.getLabel(row.getTriageLevelBefore()));
        vo.setTriageLevelAfter(row.getTriageLevelAfter());
        vo.setTriageLevelAfterText(EmergencyTriageLevelEnum.getLabel(row.getTriageLevelAfter()));
        vo.setUpgraded(row.getTriageLevelBefore() == null
                || row.getTriageLevelAfter() != null && row.getTriageLevelAfter() < row.getTriageLevelBefore());
        vo.setMewsScore(row.getMewsScore());
        vo.setConsciousness(row.getConsciousness());
        vo.setConsciousnessText(EmergencyConsciousnessEnum.getLabel(row.getConsciousness()));
        vo.setVitalSigns(row.getVitalSigns());
        vo.setReason(row.getReason());
        vo.setCreateBy(row.getCreateBy());
        vo.setCreateTime(row.getCreateTime());
        return vo;
    }

    /**
     * 复评到期待办：受众是**当班护理**（分诊台），不是医生。
     * <p>与 {@link #escalateOverdue} 的分工：那条催「有人来接诊」，这条催「该重新分级了」。
     * 分诊规范要求候诊超时须再次评估——没人接诊和没人复评是两条独立的失职，
     * 合成一条信只会让分诊台以为医生那边在动。
     * <p>可重入：同一条急诊对同一收件人只催一次（{@code receiverIdsOfBiz} 判重）。
     * 真正的闭环动作是「复评」——复评后 last_reeval_time 刷新，这条自然不再被扫到。
     */
    @Override
    public int escalateReeval() {
        LambdaQueryWrapper<Emergency> wrapper = waitingBase();
        wrapper.apply(REEVAL_DUE_SQL, waitPolicy.deadlineMinutes(null))
                .orderByAsc(Emergency::getAdmissionTime);
        List<Emergency> due = this.list(wrapper);
        int sent = 0;
        for (Emergency emergency : due) {
            try {
                sent += escalateReevalOne(emergency);
            } catch (Exception ex) {
                // 单条失败不中断整批：与候诊升级同一姿态，一条炸了不能拖累其他条
                log.error("[急诊分诊] {} 复评到期提醒失败：{}", emergency.getEmergencyNo(), ex.getMessage(), ex);
            }
        }
        if (sent > 0) {
            log.warn("[急诊分诊] 复评到期提醒完成：本次发出 {} 条待办", sent);
        }
        return sent;
    }

    @Override
    public void updateGreenChannel(EmergencyGreenChannelDTO dto) {
        Emergency emergency = this.getById(dto.getId());
        if (emergency == null) {
            throw new BusinessException("急诊记录不存在");
        }
        deptScopeService.assertDeptAccessible(emergency.getDeptId());
        int current = emergency.getEmergencyStatus() == null ? 1 : emergency.getEmergencyStatus();
        if (current >= 4) {
            throw new BusinessException("该急诊记录已结束（转住院/离院/死亡），不能再变更绿色通道");
        }
        String before = emergency.getGreenChannel();
        emergency.setGreenChannel(dto.getGreenChannel());
        this.updateById(emergency);
        log.info("[急诊绿色通道] {} {}：{} -> {}（操作人随 update_by 落库）",
                emergency.getEmergencyNo(), emergency.getPatientName(), before, dto.getGreenChannel());
    }

    private int escalateReevalOne(Emergency emergency) {
        long waitMinutes = emergency.getAdmissionTime() == null ? 0
                : Duration.between(emergency.getAdmissionTime(), LocalDateTime.now()).toMinutes();
        int target = emergency.getTargetSeeMinutes() == null
                ? waitPolicy.deadlineMinutes(emergency.getTriageLevel()) : emergency.getTargetSeeMinutes();

        // 当班护理（排班端口 staff_type=2）。没有护理排班的科室直接落空，
        // 由下面的兜底接收人接住——不编造「分诊台」这个人
        Set<Long> receivers = new LinkedHashSet<>();
        onDutyStaffSchedules(emergency.getDeptId(), StaffTypeEnum.NURSE.getCode())
                .forEach(s -> receivers.add(s.getDoctorId()));

        List<Long> alreadySent = sysMessageService.receiverIdsOfBiz(BizTypeEnum.EMERGENCY_REEVAL.getType(), emergency.getId());
        receivers.removeAll(alreadySent);
        if (receivers.isEmpty()) {
            // 阶梯第二级：分诊台当班护理催过还没复评 → 交**当日总值班**。复评是临床判断，
            // 不能因为护理排班为空就整条链断在「公司员工里找一个能收信的人」上。
            DutyOfficerVO officer = dutyRosterService.current();
            if (officer != null && officer.getEmployeeId() != null && !alreadySent.contains(officer.getEmployeeId())) {
                receivers.add(officer.getEmployeeId());
            }
        }
        if (receivers.isEmpty()) {
            Receiver fallback = fallbackReceiver();
            if (fallback != null && !alreadySent.contains(fallback.employeeId())) {
                receivers.add(fallback.employeeId());
            }
        }
        if (receivers.isEmpty()) {
            return 0;
        }

        String levelText = EmergencyTriageLevelEnum.getLabel(emergency.getTriageLevel());
        String title = "急诊待复评：" + emergency.getPatientName() + "（" + levelText + "）";
        String content = String.format(
                "急诊 %s 已候诊 %s，超过应接诊时限 %s 分钟仍未接诊，按分诊规范应再次评估分级。"
                        + "请到分诊台复评：重采意识与生命体征，级别只升不降；"
                        + "若已接诊请忽略本提醒。",
                emergency.getEmergencyNo(), humanWait(waitMinutes), target);

        EmergencyReevalDuePayloadVO payload = new EmergencyReevalDuePayloadVO();
        payload.setPatientName(emergency.getPatientName());
        payload.setPatientId(emergency.getPatientId() == null ? null : String.valueOf(emergency.getPatientId()));
        payload.setEmergencyNo(emergency.getEmergencyNo());
        payload.setTriageLevelText(levelText);
        payload.setTriageLevel(emergency.getTriageLevel());
        payload.setLevelOptions(reevalLevelOptions(emergency.getTriageLevel()));
        payload.setConsciousnessOptions(reevalConsciousnessOptions());
        payload.setDeptName(emergency.getDeptName());
        payload.setWaitMinutes(waitMinutes);
        payload.setTargetSeeMinutes(target);
        payload.setMewsScore(emergency.getMewsScore());

        int sent = 0;
        for (Long receiverId : receivers) {
            if (sysMessageService.sendSystemMessage(
                    receiverId, employeeNameOf(receiverId), title, content,
                    BizTypeEnum.EMERGENCY_REEVAL.getType(), emergency.getId(),
                    // warning：当天必须处理，但不与危急值抢 urgent
                    "warning", cn.hutool.json.JSONUtil.toJsonStr(payload), 0)) {
                sent++;
            }
        }
        return sent;
    }

    /**
     * 复评可选级别：只升不降 → 只给「同级或更危重」的档位（码值 ≤ 当前级别）。
     * <p>选项文案与码值同源 {@link EmergencyTriageLevelEnum}，前端不再各写一份级别映射；
     * 「不能降级」的最终判定仍在 {@link #reevaluate} 里，这里只是把不可选项提前拿掉。
     */
    private List<EmergencyReevalOptionVO> reevalLevelOptions(Integer currentLevel) {
        List<EmergencyReevalOptionVO> options = new ArrayList<>();
        for (EmergencyTriageLevelEnum level : EmergencyTriageLevelEnum.values()) {
            if (currentLevel != null && level.getCode() > currentLevel) {
                continue;
            }
            options.add(new EmergencyReevalOptionVO(level.getCode(), level.getLabel()));
        }
        return options;
    }

    /**
     * 复评可选意识状态：AVPU 四档全量（意识可以变好也可以变差，不做过滤）
     */
    private List<EmergencyReevalOptionVO> reevalConsciousnessOptions() {
        List<EmergencyReevalOptionVO> options = new ArrayList<>();
        for (EmergencyConsciousnessEnum item : EmergencyConsciousnessEnum.values()) {
            options.add(new EmergencyReevalOptionVO(item.getCode(), item.getLabel()));
        }
        return options;
    }

    /**
     * 级别上调通知：受众是**医生**（负责医生，无主则当班医生）。
     * <p>III 级等成 I 级意味着处置方式从「排队」变成「立即抢救」——这条信等不得，
     * 所以它和给护士的「到期待办」分成两个 BizType，避免判重时互相吞掉。
     */
    private void notifyLevelUpgrade(Emergency emergency, Integer before, Integer after, String reason) {
        Set<Long> receivers = new LinkedHashSet<>();
        if (emergency.getDoctorId() != null) {
            receivers.add(emergency.getDoctorId());
        } else {
            onDutyErSchedules(emergency.getDeptId()).forEach(s -> receivers.add(s.getDoctorId()));
        }
        if (receivers.isEmpty()) {
            return;
        }
        List<Long> alreadySent = sysMessageService.receiverIdsOfBiz(
                BizTypeEnum.EMERGENCY_REEVAL_UPGRADE.getType(), emergency.getId());
        receivers.removeAll(alreadySent);
        if (receivers.isEmpty()) {
            return;
        }
        String content = String.format(
                "急诊 %s 患者 %s 的分诊级别由 %s 上调为 %s（MEWS %s 分）。原因：%s。"
                        + "请立即评估处置优先级。",
                emergency.getEmergencyNo(), emergency.getPatientName(),
                EmergencyTriageLevelEnum.getLabel(before), EmergencyTriageLevelEnum.getLabel(after),
                emergency.getMewsScore() == null ? "" : emergency.getMewsScore(), reason);

        EmergencyLevelUpgradePayloadVO payload = new EmergencyLevelUpgradePayloadVO();
        payload.setPatientName(emergency.getPatientName());
        payload.setPatientId(emergency.getPatientId() == null ? null : String.valueOf(emergency.getPatientId()));
        payload.setEmergencyNo(emergency.getEmergencyNo());
        payload.setDeptName(emergency.getDeptName());
        payload.setBeforeLevelText(EmergencyTriageLevelEnum.getLabel(before));
        payload.setAfterLevelText(EmergencyTriageLevelEnum.getLabel(after));
        payload.setMewsScore(emergency.getMewsScore());
        payload.setStatusText(EmergencyStatusEnum.getLabel(emergency.getEmergencyStatus()));
        String payloadJson = cn.hutool.json.JSONUtil.toJsonStr(payload);

        for (Long receiverId : receivers) {
            sysMessageService.sendSystemMessage(
                    receiverId, employeeNameOf(receiverId),
                    "急诊分诊升级：" + emergency.getPatientName() + "（"
                            + EmergencyTriageLevelEnum.getLabel(before) + " → "
                            + EmergencyTriageLevelEnum.getLabel(after) + "）",
                    content, BizTypeEnum.EMERGENCY_REEVAL_UPGRADE.getType(), emergency.getId(),
                    // 升级到 I/II 级是 urgent：这已经不是催办，是抢救令
                    EmergencyTriageLevelEnum.isRedZone(after) ? "urgent" : "warning",
                    payloadJson, 0);
        }
    }

    /**
     * 按岗位类别取此刻在岗排班（医生/护理共用）。急诊派单、复评提醒两处消费同一出口，
     * 免得「谁在岗」在同一个时刻算出两份名单。
     *
     * <p>⚠ 只认<b>科室单元</b>（orgType=1），不要改成「按 dept_id 跨单元取」：急诊护理排班整体挂在
     * 六个病区单元（org_type=2）上，那是住院病区护士，不是分诊台护士。跨单元取会把这个科室
     * 20 多名病区护士全部算成「当班分诊护理」，复评催办当场变成群发。
     * 科室单元这一侧没有护理排班时，宁可让上层落「当日总值班」，也不跨单元捞人。
     * 真三分诊要的是「分诊台」独立排班单元，那是排班数据侧的事，不在查询口径里将就。
     */
    private List<ErDuty> onDutyStaffSchedules(Long deptId, Integer staffType) {
        if (deptId == null) {
            return List.of();
        }
        List<com.his.spi.vo.StaffScheduleBriefVO> rows = dutyRosterFacadeService.listOnDutyStaff(
                LocalDateTime.now(), 1, deptId, staffType);
        List<ErDuty> result = new ArrayList<>(rows.size());
        for (com.his.spi.vo.StaffScheduleBriefVO row : rows) {
            if (row.getEmployeeId() == null) {
                continue;
            }
            result.add(new ErDuty(row.getEmployeeId(), row.getEmployeeName(),
                    row.getShiftId(), row.getStartTime(), row.getEndTime()));
        }
        return result;
    }

    /**
     * 已留观小时数（向下取整）；不在留观态且没有结束时间时返回 null（不编造时长）
     */
    private Long obsHoursOf(Emergency entity) {
        if (entity.getObservationStartTime() == null) {
            return null;
        }
        boolean observing = Objects.equals(entity.getEmergencyStatus(), EmergencyStatusEnum.OBSERVATION.getCode());
        LocalDateTime endAt = observing ? LocalDateTime.now() : entity.getObservationEndTime();
        if (endAt == null) {
            return null;
        }
        return Math.max(0, Duration.between(entity.getObservationStartTime(), endAt).toHours());
    }

    // 留观/候诊时长的现算入口（列表、清单、台账共用）

    /**
     * 留观档位：只有"还在观"的行才报警，已经离院的人挂在榜上是骗人
     */
    private int obsLevelOf(Emergency entity) {
        if (!Objects.equals(entity.getEmergencyStatus(), EmergencyStatusEnum.OBSERVATION.getCode())) {
            return 0;
        }
        Long hours = obsHoursOf(entity);
        return hours == null ? 0 : obsPolicy.levelOf(hours);
    }

    private Long waitMinutesOf(Emergency entity) {
        BizEmergencyVO computed = toVO(entity);
        return computed.getWaitMinutes();
    }

    private int overdueOf(Emergency entity) {
        Integer level = toVO(entity).getOverdueLevel();
        return level == null ? 0 : level;
    }

    /**
     * 上限档与预警档的较大者：配置被写反时判定仍然单调（同 {@link EmergencyObservationPolicy#levelOf}）
     */
    private int obsThresholdOfMax() {
        return Math.max(obsPolicy.maxHours(), obsPolicy.warnHours());
    }

    private Long requireCurrentEmployee() {
        Long empId = UserUtils.getCurrentUser().getEmployeeId();
        if (empId == null) {
            throw new BusinessException("未获取到登录员工身份，无法办理交班");
        }
        return empId;
    }

    // 交班小工具

    /**
     * 交班科室：不传则用当前登录岗位所在科室；两者都没有就拒，绝不"默认全院"
     */
    private Long resolveHandoverDeptId(Long deptId) {
        if (deptId != null) {
            return deptId;
        }
        var user = UserUtils.getCurrentUser();
        Long myDeptId = user == null ? null : user.getDeptId();
        if (myDeptId == null) {
            throw new BusinessException("当前账号未挂科室，请在交班时选择科室");
        }
        return myDeptId;
    }

    private EmployeeBriefVO requireActiveEmployee(Long empId, String label) {
        // C-非 web 入参：整单接班人与明细推导出的接续医生共用此工具，后者不是 HTTP 参数绑定，Bean Validation 不覆盖，保留
        if (empId == null) {
            throw new BusinessException(label + "不能为空");
        }
        EmployeeBriefVO emp = systemFacadeService.findEmployee(empId);
        if (emp == null) {
            throw new BusinessException(label + "不存在：" + empId);
        }
        if (emp.getStatus() != null && !Objects.equals(emp.getStatus(), EnableStatusEnum.ENABLED.getCode())) {
            throw new BusinessException(label + "已停用：" + emp.getEmpName());
        }
        return emp;
    }

    /**
     * 交出人此刻所在班次（班次名 + 该班次的开始时刻）；查不到返回 null，不编。
     *
     * <p>起点取「班次开始」而不是「此刻」：台账上的本班时段要能被下一个班接上
     * （白班 08:00–16:00 → 前夜 16:00–00:00 → 后夜 00:00–08:00），
     * 取此刻只会得到一串互不相接的时间点。跨零点班按排班日期还原起点，
     * 次日零点后补点的那次交班仍归前一天的那一班。
     */
    private ShiftSlot resolveShift(Long deptId, Long empId, LocalDateTime at) {
        if (empId == null) {
            return null;
        }
        List<StaffScheduleBriefVO> rows = dutyRosterFacadeService.listOnDutyStaff(at, 1, deptId, null);
        for (StaffScheduleBriefVO row : rows) {
            if (!Objects.equals(row.getEmployeeId(), empId)) {
                continue;
            }
            LocalTime start = ShiftCoverUtil.parseShiftTime(row.getStartTime());
            LocalTime end = ShiftCoverUtil.parseShiftTime(row.getEndTime());
            if (start == null || end == null) {
                // 没有起止时刻就判不出班次边界，宁可不判，也不拿"此刻"冒充班次
                return null;
            }
            String shiftName = row.getShiftId() == null
                    ? null : clinicSourceFacadeService.findShiftName(row.getShiftId());
            LocalDate day = row.getScheduleDate() == null ? at.toLocalDate() : row.getScheduleDate();
            // 结束早于开始 = 跨零点，落到次日；急诊前夜班 16:00–00:00 的 00:00 是第二天
            LocalDateTime finish = end.isAfter(start) ? day.atTime(end) : day.plusDays(1).atTime(end);
            return new ShiftSlot(row.getShiftId(), shiftName, day, day.atTime(start), finish);
        }
        return null;
    }

    /**
     * 本次交班该记成「班次交班」还是「班内过户」—— 唯一判定口。
     *
     * <p>四个条件全中才算班次交班，缺一个就降级为过户，并把降级原因带出来（弹框与台账都要能解释）：
     * <ol>
     *   <li>交出人此刻在岗，能算出本班起止（不在岗 = 事后补点，只能记过户）；</li>
     *   <li>此刻落在本班收尾窗口 [结束-60 分, 结束+30 分] 内（提前一小时开始收，别卡死在 16:00 整）；</li>
     *   <li>本班次还没有班次交班单（一班一张，库层 uk_shift_handover 兜底）；</li>
     *   <li>下一班确有在岗医生可接（没人可接就只能是班内互助）。</li>
     * </ol>
     * 降级而不是硬拒：急诊到点病人不断，硬卡会把「交不出去」变成「拖着不交」，
     * 责任链反而断在最后一个班次边界上。
     */
    private HandoverMode decideHandoverMode(Long deptId, ShiftSlot slot, LocalDateTime now) {
        if (slot == null) {
            return new HandoverMode(EmergencyHandoverTypeEnum.TRANSFER, null, "此刻不在岗，按班内过户记账");
        }
        LocalDateTime open = slot.finish().minusMinutes(SHIFT_HANDOVER_LEAD_MINUTES);
        LocalDateTime close = slot.finish().plusMinutes(SHIFT_HANDOVER_GRACE_MINUTES);
        if (now.isBefore(open) || now.isAfter(close)) {
            return new HandoverMode(EmergencyHandoverTypeEnum.TRANSFER, slot,
                    "不在班次收尾窗口（" + shortTime(open) + "–" + shortTime(close) + "）内，按班内过户记账");
        }
        EmergencyHandover existed = handoverOfShift(deptId, slot);
        if (existed != null) {
            return new HandoverMode(EmergencyHandoverTypeEnum.TRANSFER, slot,
                    "本班次交班已由 " + existed.getFromEmpName() + " 于 " + shortTime(existed.getPeriodEnd())
                            + " 提交（" + existed.getHandoverNo() + "），本次按班内过户记账");
        }
        List<StaffScheduleBriefVO> next = nextShiftDoctors(deptId, slot);
        if (next.isEmpty()) {
            return new HandoverMode(EmergencyHandoverTypeEnum.TRANSFER, slot,
                    "下一班（" + shortTime(slot.finish()) + " 起）未排在岗医生，无法做班次交班，按班内过户记账");
        }
        return new HandoverMode(EmergencyHandoverTypeEnum.SHIFT, slot, null);
    }

    /** 下一班（= 本班结束时刻起在岗）的医生；空列表表示排班没排人，调用方按降级处理。 */
    private List<StaffScheduleBriefVO> nextShiftDoctors(Long deptId, ShiftSlot slot) {
        if (slot == null) {
            return List.of();
        }
        return dutyRosterFacadeService.listOnDutyStaff(slot.finish(), 1, deptId, StaffTypeEnum.DOCTOR.getCode());
    }

    /** 班次交班的接班人必须是下一班在岗医生：交给同班同事那是班内互助，不是班次交接。 */
    private void assertTakerIsNextShift(Long deptId, ShiftSlot slot, EmployeeBriefVO takeEmp) {
        List<StaffScheduleBriefVO> next = nextShiftDoctors(deptId, slot);
        boolean hit = next.stream().anyMatch(r -> Objects.equals(r.getEmployeeId(), takeEmp.getId()));
        if (hit) {
            return;
        }
        String names = nameList(next);
        throw new BusinessException("班次交班的接班人必须是下一班（" + shortTime(slot.finish()) + " 起）在岗医生；"
                + takeEmp.getEmpName() + " 不在该班排班内"
                + (names.isEmpty() ? "" : "，下一班在岗：" + names));
    }

    /** 班内过户的接班人必须此刻在岗：把病人塞给已下班的人，等于换了个名字的空档。 */
    private void assertTakerOnDutyNow(Long deptId, EmployeeBriefVO takeEmp, LocalDateTime now) {
        List<StaffScheduleBriefVO> onDuty = dutyRosterFacadeService
                .listOnDutyStaff(now, 1, deptId, StaffTypeEnum.DOCTOR.getCode());
        if (onDuty.stream().anyMatch(r -> Objects.equals(r.getEmployeeId(), takeEmp.getId()))) {
            return;
        }
        String names = nameList(onDuty);
        throw new BusinessException("班内过户只能交给此刻在岗的医生；" + takeEmp.getEmpName() + " 此刻不在岗"
                + (names.isEmpty() ? "，本科室此刻也没有在岗排班医生" : "，当前在岗：" + names));
    }

    private String nameList(List<StaffScheduleBriefVO> rows) {
        return rows.stream().map(StaffScheduleBriefVO::getEmployeeName)
                .filter(TextUtil::hasText).distinct().collect(Collectors.joining("、"));
    }

    /** 本班次已生成的班次交班单（一班一张；无则 null）。 */
    private EmergencyHandover handoverOfShift(Long deptId, ShiftSlot slot) {
        if (slot == null || slot.shiftId() == null || slot.scheduleDate() == null) {
            return null;
        }
        List<EmergencyHandover> rows = emergencyHandoverMapper.selectList(new LambdaQueryWrapper<EmergencyHandover>()
                .eq(EmergencyHandover::getDeptId, deptId)
                .eq(EmergencyHandover::getShiftId, slot.shiftId())
                .eq(EmergencyHandover::getScheduleDate, slot.scheduleDate())
                .eq(EmergencyHandover::getHandoverType, EmergencyHandoverTypeEnum.SHIFT.getCode())
                .orderByAsc(EmergencyHandover::getId));
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** 「08:00–16:00（12-21）」这类给人看的班次窗口文案。 */
    private String shiftWindowText(ShiftSlot slot) {
        if (slot == null) {
            return "无班次";
        }
        return shortTime(slot.begin()) + "–" + shortTime(slot.finish())
                + "（" + slot.scheduleDate().format(SHIFT_DAY_FORMAT) + "）";
    }

    private static final DateTimeFormatter SHIFT_DAY_FORMAT = DateTimeFormatter.ofPattern("MM-dd");

    private static String shortTime(LocalDateTime at) {
        return at == null ? "" : at.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm"));
    }

    /**
     * 本班时段起点 = max(我上一次交出的时刻, 我上一次接手的时刻, 本班班次的开始时刻)。
     *
     * <p>只认「上次交出」会把漏交的那几天整段算进这一班（实测 12-17 09:55 交过、
     * 下一次 12-21 10:06 才交，台账写成「本班 12-17 09:55 ~ 12-21 10:06」）；
     * 只认「班次开始」又会把同一班里的第二次交班记成与首班同起点（看起来像重复交接）。
     * 三者取较晚者：班内连续交班首尾相接，跨班次时以班次边界为准，已下班补点交班时
     * 退回本人上一次接手的时刻。
     */
    private LocalDateTime handoverPeriodBegin(Long fromEmpId, Long deptId, ShiftSlot slot, LocalDateTime now) {
        LocalDateTime begin = emergencyHandoverMapper.selectLastPeriodEnd(fromEmpId, deptId);
        begin = laterOf(begin, emergencyHandoverMapper.selectLastTakeEnd(fromEmpId, deptId));
        begin = laterOf(begin, slot == null ? null : slot.begin());
        return begin == null ? TimeUtil.dayStart(now.toLocalDate()) : begin;
    }

    private static LocalDateTime laterOf(LocalDateTime a, LocalDateTime b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return a.isAfter(b) ? a : b;
    }

    /** 交出人此刻所在班次：班次ID/名 + 排班日 + 起止（起止任一查不到即为 null）。 */
    private record ShiftSlot(Long shiftId, String name, LocalDate scheduleDate,
                             LocalDateTime begin, LocalDateTime finish) {
    }

    /**
     * 一次提交的交班口径：类型 + 判出该类型所依据的班次 + 降级原因（未降级为 null）。
     */
    private record HandoverMode(EmergencyHandoverTypeEnum type, ShiftSlot slot, String fallbackReason) {
    }

    /**
     * 交班单号：EJ + yyyyMMdd + 4 位流水（Redis 递增）。
     * 序列 key 直接传字面量而不进 {@code Constants}：号段只被本模块使用，
     * 进公共常量表反而让别的模块误以为可以复用同一串号。
     */
    private String generateHandoverNo() {
        String dateStr = LocalDate.now().toString().replace("-", "");
        long seq = redisSequenceService.next("EMERGENCY_HANDOVER");
        return "EJ" + dateStr + String.format("%04d", seq);
    }

    private String cutText(String text, int max) {
        if (!TextUtil.hasText(text)) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }

    /**
     * 急诊当班医生快照（由岗位排班在岗行映射而来）。
     *
     * <p>字段命名刻意对齐旧「门诊号源排班」消费点的 getter（getDoctorId/getDoctorName/
     * getShiftId/getStartTime/getEndTime），让急诊各消费点无需感知数据源切换。
     */
    private static class ErDuty {
        private final Long doctorId;
        private final String doctorName;
        private final Long shiftId;
        private final String startTime;
        private final String endTime;

        private ErDuty(Long doctorId, String doctorName, Long shiftId, String startTime, String endTime) {
            this.doctorId = doctorId;
            this.doctorName = doctorName;
            this.shiftId = shiftId;
            this.startTime = startTime;
            this.endTime = endTime;
        }

        public Long getDoctorId() {
            return doctorId;
        }

        public String getDoctorName() {
            return doctorName;
        }

        public Long getShiftId() {
            return shiftId;
        }

        public String getStartTime() {
            return startTime;
        }

        public String getEndTime() {
            return endTime;
        }
    }

    /**
     * 兜底接收人（员工ID + 姓名）
     */
    private record Receiver(Long employeeId, String name) {
    }
}
