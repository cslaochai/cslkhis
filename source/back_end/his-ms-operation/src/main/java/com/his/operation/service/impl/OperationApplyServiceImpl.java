package com.his.operation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.constant.DictTypeConst;
import com.his.common.constant.SystemConfigKeyConst;
import com.his.common.enums.*;
import com.his.common.enums.YesOrNoEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.DateFormats;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.operation.dto.*;
import com.his.operation.entity.BizOperationApply;
import com.his.operation.entity.BizOperationApproval;
import com.his.operation.entity.BizOperationCount;
import com.his.operation.entity.BizOperationSafetyCheck;
import com.his.operation.entity.BizOperationTeamChange;
import com.his.operation.entity.SysOperationRoom;
import com.his.common.enums.OperationAnesthesiaMethodEnum;
import com.his.common.enums.OperationApplyStatusEnum;
import com.his.common.enums.OperationTeamRoleEnum;
import com.his.operation.mapper.BizOperationApplyMapper;
import com.his.operation.mapper.BizOperationApprovalMapper;
import com.his.operation.mapper.BizOperationCountMapper;
import com.his.operation.mapper.BizOperationSafetyCheckMapper;
import com.his.operation.mapper.BizOperationTeamChangeMapper;
import com.his.operation.mapper.SysOperationRoomMapper;
import com.his.operation.service.OperationApplyService;
import com.his.operation.support.AnesthesiaCalcs;
import com.his.operation.support.OperationChargeBiller;
import com.his.operation.support.OperationCheckItems;
import com.his.operation.support.OperationGenderRule;
import com.his.operation.support.OperationIndicationRule;
import com.his.operation.support.OperationRoleConst;
import com.his.operation.support.SafetyCheckItems;
import com.his.operation.vo.OperationApplyVO;
import com.his.operation.vo.OperationMyCaseVO;
import com.his.operation.vo.OperationChargeSummaryVO;
import com.his.operation.vo.OperationScheduleCandidatesVO;
import com.his.operation.vo.OperationStaffOptionVO;
import com.his.operation.vo.OperationScheduleMatrixVO;
import com.his.operation.vo.OperationTeamChangeVO;
import com.his.operation.vo.AiSuggestResultVO;
import com.his.operation.vo.AiSuggestionVO;
import com.his.operation.vo.RoomUtilizationStatVO;
import com.his.operation.vo.RoomUtilizationVO;
import com.his.common.enums.InpatientRecordTypeEnum;
import com.his.spi.dto.ClosedLoopRecordDTO;
import com.his.spi.dto.CssdDemandGenerateDTO;
import com.his.spi.dto.SurgeryOperationDTO;
import com.his.spi.service.PatientFacadeService;
import com.his.spi.service.InpatientFacadeService;
import com.his.spi.vo.AdmissionVO;
import com.his.spi.vo.AdmissionBriefVO;
import com.his.spi.vo.ClosedLoopRecordVO;
import com.his.spi.vo.PatientMasterVO;
import com.his.spi.vo.SurgeryOperationVO;
import com.his.spi.vo.WardVO;
import com.his.spi.dto.TechAuthGateDTO;
import com.his.common.entity.CurrentUser;
import com.his.spi.service.DictCacheService;
import com.his.spi.service.EmployeeTechAuthFacadeService;
import com.his.spi.service.CssdDemandFacadeService;
import com.his.spi.service.OperationCatalogFacadeService;
import com.his.common.utils.UserUtils;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.SysMessageService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.EmployeeBriefVO;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 住院手术闭环服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OperationApplyServiceImpl extends ServiceImpl<BizOperationApplyMapper, BizOperationApply> implements OperationApplyService {

    private final RedisSequenceService redisSequenceService;
    /**
     * 术前核对完成后多久没结束算"卡住"（查询时算，不落状态列）
     */
    private static final long STALLED_HOURS = 24;

    /**
     * 占位保留时长：排台后多久未定版自动释放（小时）。
     */
    private static final long OCCUPY_HOURS = 24;

    /**
     * 跨日未完成台次自动结清的原因文案（写进 cancel_reason）。
     */
    private static final String STALE_CANCEL_REASON = "超期未执行（跨日自动作废）";

    /**
     * 待排期申请单的作废时长（小时）：申请了却一直没排上台。
     *
     * <p>择期手术的现实节奏是「当天申请、次日排台、48 小时内上台」。过了这个窗口还没排上的单，
     * 要么患者已经出院/改保守治疗，要么临床已改方案——留着只会把手术排班台堆成几百条废单
     * （2026-12-17~12-21 排台断链期间积了 700 条就是这样来的）。
     *
     * <p>注意与 {@link #OCCUPY_HOURS} 区分：那条管的是「排上台但没定版」的占位，
     * 这条管的是「根本没排上」的申请单，靠 apply_time 判，不看 planned_start_time。
     */
    private static final long PENDING_ABANDON_HOURS = 48;

    /** 待排期超时作废的原因文案。 */
    private static final String ABANDON_CANCEL_REASON = "超 48 小时未排台，自动作废（临床已无需手术或患者已出院）";

    private final BizOperationApplyMapper bizOperationApplyMapper;

    /** 手术人员改派留痕（换主刀/助手/麻醉/巡回/洗手护士各写一行） */
    private final BizOperationTeamChangeMapper bizOperationTeamChangeMapper;

    private final PatientFacadeService patientFacadeService;
    private final InpatientFacadeService inpatientFacadeService;

    private final EmployeeTechAuthFacadeService employeeTechAuthService;

    private final BizOperationCountMapper bizOperationCountMapper;

    private final SysOperationRoomMapper sysOperationRoomMapper;

    private final BizOperationSafetyCheckMapper bizOperationSafetyCheckMapper;

    private final BizOperationApprovalMapper bizOperationApprovalMapper;

    private final DictCacheService dictCacheService;

    private final OperationGenderRule operationGenderRule;

    private final OperationIndicationRule operationIndicationRule;

    private final DeptScopeService deptScopeService;

    private final OperationChargeBiller operationChargeBiller;

    private final SysMessageService sysMessageService;

    private final SystemFacadeService systemFacadeService;

    /**
     * 手术分级管理目录端口：术式级别与「本科室能不能做」的唯一口径来源。
     * <p>开单时按它回填级别与名称（不允许申请单自己写级别，否则四级台能填成二级绕过审批层级），
     * 目录维护归医务科，手术域只读。
     */
    private final OperationCatalogFacadeService operationCatalogFacadeService;

    /**
     * 器械包需求端口：排台定版后按术式目录挂的默认器械包，在消毒供应侧落备包任务。
     * <p>器械包不归手术域管——包里装什么、怎么灭菌、哪台锅，全在供应室；手术域只报「这台手术、这个术式」。
     */
    private final CssdDemandFacadeService cssdDemandFacadeService;

    /**
     * 清点登记权限码（手术室护士角色持有）：排台未指派洗手/巡回护士时，按此权限找清点待办的兜底收件人。
     */
    private static final String COUNT_EDIT_PERMISSION = "ipd:operationCount:edit";

    /**
     * 科主任级审批码：一~三级手术由科主任核准即终审（《医疗机构手术分级管理办法》第十七条，科室手术分级管理工作小组评估）。
     */
    private static final String DEPT_APPROVE_PERMISSION = "ipd:surgery:approveDept";

    /**
     * 医务科级审批码：只有四级手术才需要医务管理部门复核，且必须科主任先过（同办法第十七条「科室评估 → 医务管理部门复核」的顺序）。
     */
    private static final String MEDICAL_APPROVE_PERMISSION = "ipd:surgery:approve";

    /**
     * 当前登录人是否持有某权限码（多角色账号的授权集合已是并集，见 CurrentUser#getAuthorities）
     */
    private static boolean hasAuthority(String code) {
        CurrentUser user = UserUtils.getCurrentUser();
        return user != null && user.getAuthorities().stream()
                .anyMatch(authority -> code.equals(authority.getAuthority()));
    }

    /**
     * 系统管理员角色编码（sys_role.role_code）。超管为应急处置持有业务权限码（sql/412），
     * 按权限码圈清点待办收件人时必须按角色排除，否则每台手术的清点待办都会在信息科收件箱里多一条。
     */
    private static final String SYSTEM_ADMIN_ROLE_CODE = "10012";

    /**
     * 手术间单日运营窗口分钟数（08:00~18:00 = 600 分钟；利用率口径常量，如需按院方上下班配置改为读字典）。
     */
    private static final long ROOM_DAILY_CAPACITY_MINUTES = 600L;

    /**
     * 同一个人（主刀/助手/麻醉/巡回/洗手）相邻两台之间默认要留的接台间隔（分钟）。
     *
     * <p>「端点相接就算不冲突」只解决了不重叠，落到手术室是排不出来的：上一台关腹缝皮、清点器械、
     * 拔管送恢复室，下一台要下台、更衣、跨楼转运、重新外科洗手消毒再上台。三级医院实际口径 30~60 分钟，
     * 取 45 分钟（同楼层）；跨楼转运更久，需要时调大本参数而不是改代码。
     * 实际取值读系统参数 {@link SystemConfigKeyConst#OPERATION_PERSON_HANDOVER_MINUTES}，这里只是兜底。
     */
    private static final int FALLBACK_PERSON_HANDOVER_MINUTES = 45;

    /**
     * 同一手术间相邻两台之间默认要留的清场周转（分钟）：撤台、终末清洁消毒、层流自净、铺台、
     * 下一台器械与患者入室、麻醉诱导。
     *
     * <p>洁净手术室自净时间本身就要 15 分钟以上（GB 50333 对Ⅰ级洁净手术室的要求），叠加清洁与物表消毒、
     * 器械敷料更换，实测量级 45~60 分钟，取 60 分钟。与「人」的接台间隔分开取值——同一术者跨间受「人」约束，
     * 同一间连台受「房间清场」约束。急诊台不套这个间隔（由手术室现场协调）。实际取值读系统参数
     * {@link SystemConfigKeyConst#OPERATION_ROOM_TURNOVER_MINUTES}，这里只是兜底。
     */
    private static final int FALLBACK_ROOM_TURNOVER_MINUTES = 60;

    /**
     * 排台总表「待排期」池子一次最多返回多少条。
     * <p>排序是「急诊在前、申请早的在前」，截断后留下的正是最该先排的那批；
     * 全量条数由 {@code unscheduledTotal} 告诉前端，真实业务一天积压几十条，正常触不到这个上限。
     */
    private static final int UNSCHEDULED_POOL_LIMIT = 100;

    /**
     * AI 排台建议一次最多吃多少条待排期。
     * <p>与总表不同，这里不能只取 100：贪心排台要把池子里的单都过一遍，
     * 但真到几百条时人也排不完，500 是「给得出建议」与「不把一天算成十分钟」的折中。
     */
    private static final int AI_SUGGEST_POOL_LIMIT = 500;

    // 查询
    private static String textOr(String value, String fallback) {
        return TextUtil.hasText(value) ? value : fallback;
    }

    /**
     * 时间统一截到秒，保证「写进去的 = 读回来的」（库表是 DATETIME(0)，MySQL 会四舍五入）
     */
    /**
     * 下界宽松解析：{@code yyyy-MM-dd} → 当天 00:00:00；带时分秒则原样使用（含）。
     */
    private static String normalizeFrom(String raw) {
        Parsed p = parse(raw);
        return p == null ? null : p.from;
    }

    /**
     * 上界宽松解析：{@code yyyy-MM-dd} → <b>次日</b> 00:00:00（不含，这样能覆盖当天最后一秒）；
     * 带时分秒则原样使用（不含）。
     */
    private static String normalizeTo(String raw) {
        Parsed p = parse(raw);
        return p == null ? null : p.to;
    }

    private static Parsed parse(String raw) {
        if (!TextUtil.hasText(raw)) {
            return null;
        }
        String s = raw.trim();
        try {
            if (s.length() == 10) {
                LocalDate d = LocalDate.parse(s);
                return new Parsed(TimeUtil.dayStart(d).format(DateFormats.DATETIME),
                        TimeUtil.dayStart(d.plusDays(1)).format(DateFormats.DATETIME));
            }
            LocalDateTime t = LocalDateTime.parse(s, DateFormats.DATETIME);
            return new Parsed(t.format(DateFormats.DATETIME), t.format(DateFormats.DATETIME));
        } catch (DateTimeParseException e) {
            // 明确报格式问题，不静默忽略、也不让它变成 500
            throw new BusinessException("时间格式不正确：" + raw + "（应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss）");
        }
    }

    @Override
    public IPage<OperationApplyVO> listPage(OperationApplyPageQueryDTO query) {
        query.setPlannedDateFrom(normalizeFrom(query.getPlannedDateFrom()));
        query.setPlannedDateTo(normalizeTo(query.getPlannedDateTo()));
        IPage<OperationApplyVO> page = bizOperationApplyMapper.selectApplyPage(
                new Page<>(query.getPageNum(), query.getPageSize()), query,
                deptScopeService.scopedDeptIds(query.getApplyDeptId()), nurseSelfEmployeeId());
        ApprovalGate gate = approvalGate();
        page.getRecords().forEach(vo -> decorate(vo, gate));
        return page;
    }

    /**
     * 手术室护士只看「指派给自己」的台（巡回或洗手），不看全院排期。
     *
     * <p>护士是操作岗不是管理岗：这个页面对她就是「我今天要上哪几台」。
     * 全院列表既无用，还会让她在别人负责的台上点术前核对、开台。
     * 按<b>当前生效角色</b>判断而不是员工全部角色 —— 多岗位账号切到调度/护士长岗位时视角随之恢复。
     */
    private Long nurseSelfEmployeeId() {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null || user.getEmployeeId() == null) {
            return null;
        }
        return OperationRoleConst.THEATRE_NURSE_ROLE_CODE.equals(user.getCurrentRole())
                ? user.getEmployeeId() : null;
    }

    @Override
    public OperationApplyVO getDetailById(Long applyId) {
        // C-非 DTO 入参：校验对象是 @RequestParam 标量参数，Bean Validation 不覆盖，保留
        if (applyId == null) {
            throw new BusinessException("手术申请单ID不能为空");
        }
        OperationApplyVO vo = bizOperationApplyMapper.selectApplyById(applyId);
        if (vo == null) {
            throw new BusinessException("手术申请单不存在");
        }
        deptScopeService.assertDeptAccessible(vo.getApplyDeptId());
        decorate(vo, approvalGate());
        return vo;
    }

    // 一、申请（待排期）

    @Override
    public List<OperationMyCaseVO> listMyCases(String date) {
        CurrentUser operator = UserUtils.getCurrentUser();
        Long employeeId = operator == null ? null : operator.getEmployeeId();
        if (employeeId == null) {
            throw new BusinessException("未取到当前登录人，无法列出我的台次");
        }
        LocalDate day = resolveDay(date);
        LocalDateTime dayStart = TimeUtil.dayStart(day);
        LocalDateTime dayEnd = TimeUtil.dayStart(day.plusDays(1));

        List<OperationMyCaseVO> mine = bizOperationApplyMapper.selectMyCases(employeeId, dayStart, dayEnd);
        if (mine.isEmpty()) {
            return mine;
        }
        // 接台提示：同手术间当天全部台次在内存里排（一天一间 5~8 台，比窗口函数可解释）
        List<OperationMyCaseVO> dayCases = bizOperationApplyMapper.selectRoomDayCases(dayStart, dayEnd);
        // 姓名以 id 查回的实时值为准：历史台次的 name 快照与 id 有对不上的（造数直插遗留），
        // 直接渲染快照会出现「我是洗手，却写着别人在洗手」；接台条上的相邻台一并收进 map
        Map<Long, String> names = employeeNames(mine, dayCases);
        Map<String, List<OperationMyCaseVO>> byRoom = dayCases.stream()
                .filter(v -> TextUtil.hasText(v.getOperationRoom()))
                .collect(Collectors.groupingBy(OperationMyCaseVO::getOperationRoom));

        for (OperationMyCaseVO vo : mine) {
            decorateMine(vo, employeeId, names);
            List<OperationMyCaseVO> room = TextUtil.hasText(vo.getOperationRoom()) ? byRoom.get(vo.getOperationRoom()) : null;
            if (room == null || room.size() < 2) {
                continue;
            }
            int idx = -1;
            for (int i = 0; i < room.size(); i++) {
                if (Objects.equals(room.get(i).getId(), vo.getId())) {
                    idx = i;
                    break;
                }
            }
            if (idx > 0) {
                vo.setPrevHandoverText(handoverText("接上一台", room.get(idx - 1), names));
            }
            if (idx >= 0 && idx < room.size() - 1) {
                vo.setNextHandoverText(handoverText("交给下一台", room.get(idx + 1), names));
            }
        }
        return mine;
    }

    /**
     * 本次要展示的台次（我的台 + 接台用的当日同间台次）涉及的员工 id → 实时姓名。
     * 一张 IN 查完，查不到的不放进 map，由调用方回落快照。
     */
    private Map<Long, String> employeeNames(List<OperationMyCaseVO> mine, List<OperationMyCaseVO> dayCases) {
        Set<Long> ids = new HashSet<>();
        for (List<OperationMyCaseVO> group : List.of(mine, dayCases)) {
            for (OperationMyCaseVO vo : group) {
                for (Long id : new Long[]{vo.getSurgeonId(), vo.getAnesthetistId(), vo.getCirculatingNurseId(), vo.getScrubNurseId()}) {
                    if (id != null) {
                        ids.add(id);
                    }
                }
            }
        }
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> names = new HashMap<>(ids.size());
        for (EmployeeBriefVO e : bizOperationApplyMapper.selectEmployeeNames(new ArrayList<>(ids))) {
            if (e.getId() != null && TextUtil.hasText(e.getEmpName())) {
                names.put(e.getId(), e.getEmpName());
            }
        }
        return names;
    }

    /**
     * 日期口径：只在「我的台次」上宽进——空按今天，带时分只取日期段；格式错明确报，不兜成今天。
     */
    private static LocalDate resolveDay(String raw) {
        if (!TextUtil.hasText(raw)) {
            return LocalDate.now();
        }
        String s = raw.trim();
        try {
            return LocalDate.parse(s.length() > 10 ? s.substring(0, 10) : s);
        } catch (DateTimeParseException e) {
            throw new BusinessException("日期格式不正确：" + raw + "（应为 yyyy-MM-dd）");
        }
    }

    /**
     * 接台条：只说清「谁」——同一台次里巡回与洗手是接班时要找的人。
     */
    private static String handoverText(String label, OperationMyCaseVO adjacent, Map<Long, String> names) {
        String time = adjacent.getPlannedStartTime() == null ? ""
                : adjacent.getPlannedStartTime().format(DateFormats.TIME_MINUTE);
        return label + " " + time + " " + TextUtil.blankToDefault(adjacent.getPatientName(), "")
                + "：巡 " + nameOf(adjacent.getCirculatingNurseId(), adjacent.getCirculatingNurseName(), names)
                + " · 洗 " + nameOf(adjacent.getScrubNurseId(), adjacent.getScrubNurseName(), names);
    }

    private static String nameOf(Long id, String snapshot, Map<Long, String> names) {
        String live = id == null ? null : names.get(id);
        return TextUtil.blankToDefault(live != null ? live : snapshot, "未定");
    }

    /** 主刀/麻醉：没有「未定」这个概念（必须有），查不到就空串 */
    private static String nameOfOrSnapshot(Long id, String snapshot, Map<Long, String> names) {
        String live = id == null ? null : names.get(id);
        return live != null ? live : TextUtil.trimToEmpty(snapshot);
    }

    /** 巡回/洗手：可能没排，null 让前端渲染「未定」 */
    private static String nameOfOrNull(Long id, String snapshot, Map<Long, String> names) {
        String live = id == null ? null : names.get(id);
        if (live != null) {
            return live;
        }
        return TextUtil.hasText(snapshot) ? snapshot : null;
    }

    /**
     * 我的台次的文本装填 + 我在这一台的身份（一人可能同时是助手又被顶去巡回）。
     */
    private void decorateMine(OperationMyCaseVO vo, Long employeeId, Map<Long, String> names) {
        vo.setSurgeonName(nameOfOrSnapshot(vo.getSurgeonId(), vo.getSurgeonName(), names));
        vo.setAnesthetistName(nameOfOrSnapshot(vo.getAnesthetistId(), vo.getAnesthetistName(), names));
        vo.setCirculatingNurseName(nameOfOrNull(vo.getCirculatingNurseId(), vo.getCirculatingNurseName(), names));
        vo.setScrubNurseName(nameOfOrNull(vo.getScrubNurseId(), vo.getScrubNurseName(), names));

        vo.setOperationStatusText(OperationApplyStatusEnum.getLabel(vo.getOperationStatus()));
        vo.setOperationLevelText(dictCacheService.getDicDataLabel(DictTypeConst.OPERATION_LEVEL, vo.getOperationLevel()));
        vo.setAnesthesiaTypeText(OperationAnesthesiaMethodEnum.getLabel(vo.getAnesthesiaType()));
        vo.setGenderText(SysGenderEnum.getLabel(vo.getGender()));
        vo.setPreopCheckItemsText(OperationCheckItems.summaryText(vo.getPreopCheckItems()));

        // 卡片操作开关与手术排期 decorate 同口径：核对要求已定版（急诊豁免占位），
        // 开台要求已核对且未写开始时间，完成要求已核对。权限码仍由前端按钮与后端写接口各拦一道。
        boolean mineScheduled = Objects.equals(OperationApplyStatusEnum.SCHEDULED.getCode(), vo.getOperationStatus());
        boolean mineChecked = Objects.equals(OperationApplyStatusEnum.PREOP_CHECKED.getCode(), vo.getOperationStatus());
        int mineStage = vo.getScheduleStage() == null
                ? OperationScheduleStageEnum.UNSCHEDULED.getCode() : vo.getScheduleStage();
        boolean mineEmergency = Objects.equals(YesOrNoEnum.YES.getCode(), vo.getIsEmergency());
        vo.setCanPreopCheck(mineScheduled
                && (Objects.equals(OperationScheduleStageEnum.CONFIRMED.getCode(), mineStage) || mineEmergency));
        vo.setCanStart(mineChecked && vo.getOperationStartTime() == null);
        vo.setCanFinish(mineChecked);

        if (vo.getPlannedStartTime() != null) {
            vo.setPlannedTimeText(vo.getPlannedEndTime() == null
                    ? vo.getPlannedStartTime().format(DateFormats.TIME_MINUTE)
                    : vo.getPlannedStartTime().format(DateFormats.TIME_MINUTE) + "~"
                    + vo.getPlannedEndTime().format(DateFormats.TIME_MINUTE));
        }

        List<String> roles = new ArrayList<>(2);
        if (Objects.equals(employeeId, vo.getSurgeonId())) {
            roles.add("主刀");
        }
        if (TextUtil.hasText(vo.getAssistantIds()) && splitIds(vo.getAssistantIds()).contains(employeeId)) {
            roles.add("助手");
        }
        if (Objects.equals(employeeId, vo.getAnesthetistId())) {
            roles.add("麻醉");
        }
        if (Objects.equals(employeeId, vo.getCirculatingNurseId())) {
            roles.add("巡回");
        }
        if (Objects.equals(employeeId, vo.getScrubNurseId())) {
            roles.add("洗手");
        }
        vo.setMyRoles(roles);
    }

    private static Set<Long> splitIds(String raw) {
        Set<Long> ids = new HashSet<>();
        for (String part : raw.split(",")) {
            String s = part.trim();
            if (s.isEmpty()) {
                continue;
            }
            try {
                ids.add(Long.valueOf(s));
            } catch (NumberFormatException ignore) {
                // 历史数据里 assistant_ids 可能还是姓名文本，跳过而不是整条报错
            }
        }
        return ids;
    }

    @Override
    public List<OperationApplyVO> listByAdmission(Long admissionId) {
        // C-非 DTO 入参：校验对象是 @RequestParam 标量参数，Bean Validation 不覆盖，保留
        if (admissionId == null) {
            throw new BusinessException("入院ID不能为空");
        }
        AdmissionVO admission = inpatientFacadeService.getAdmission(admissionId);
        if (admission != null) {
            deptScopeService.assertDeptAccessible(admission.getDeptId());
        }
        List<OperationApplyVO> list = bizOperationApplyMapper.selectByAdmission(admissionId);
        ApprovalGate gate = approvalGate();
        list.forEach(vo -> decorate(vo, gate));
        return list;
    }

    // 二、排台（待排期 → 已排期；已排期可改期）

    @Override
    public long countUnfinished(Long admissionId) {
        return bizOperationApplyMapper.countUnfinished(admissionId, deptScopeService.scopedDeptIds(null));
    }

    // 三、术前核对（已排期 → 术前核对完成）

    @Override
    public List<String> roomList() {
        // 手术间主数据（启用）优先，再并入历史 distinct —— 老申请单用过的自由文本
        // 不能丢（否则改排一台历史手术时下拉里找不到它原来的手术间）。
        List<String> rooms = new ArrayList<>();
        sysOperationRoomMapper.selectList(new LambdaQueryWrapper<SysOperationRoom>()
                        .eq(SysOperationRoom::getStatus, 1)
                        .orderByAsc(SysOperationRoom::getSortOrder)
                        .orderByAsc(SysOperationRoom::getRoomCode))
                .forEach(r -> rooms.add(r.getRoomName()));
        for (String legacy : bizOperationApplyMapper.selectRoomList()) {
            if (!rooms.contains(legacy)) {
                rooms.add(legacy);
            }
        }
        return rooms;
    }

    /**
     * 手术间利用率：区间内各启用手术间已排台数/急诊数/占用分钟/可用分钟/利用率，末行是全院汇总。
     *
     * <p>口径（务实，注释声明）：可用分钟 = 单间每日运营窗口(08:00~18:00 常量) × 区间天数；
     * 占用分钟按排台计划起止计算，跨天台不截断；利用率 = 占用/可用保留 1 位百分比。
     * 未排台/无排台的启用手术间也出列（利用率 0），排到未登记手术间的手工名进汇总差额。
     */
    @Override
    public List<RoomUtilizationVO> roomUtilization(String from, String to) {
        LocalDate startDay = parseDay(from, "开始日期");
        LocalDate endDay = parseDay(to, "结束日期");
        if (endDay.isBefore(startDay)) {
            throw new BusinessException("结束日期不能早于开始日期");
        }
        long days = startDay.toEpochDay() == endDay.toEpochDay() ? 1
                : endDay.toEpochDay() - startDay.toEpochDay() + 1;
        long capacityMinutes = ROOM_DAILY_CAPACITY_MINUTES * days;

        LocalDateTime fromLdt = startDay.atStartOfDay();
        LocalDateTime toLdt = endDay.plusDays(1).atStartOfDay();
        List<RoomUtilizationStatVO> stats = bizOperationApplyMapper.selectRoomUtilization(fromLdt, toLdt);
        Map<String, RoomUtilizationStatVO> byRoom = new HashMap<>();
        for (RoomUtilizationStatVO s : stats) {
            byRoom.put(textOr(s.getRoomName(), "未指定手术间"), s);
        }

        List<RoomUtilizationVO> rows = new ArrayList<>();
        List<SysOperationRoom> rooms = sysOperationRoomMapper.selectList(new LambdaQueryWrapper<SysOperationRoom>()
                .eq(SysOperationRoom::getStatus, 1)
                .orderByAsc(SysOperationRoom::getSortOrder)
                .orderByAsc(SysOperationRoom::getRoomCode));
        for (SysOperationRoom room : rooms) {
            RoomUtilizationStatVO s = byRoom.remove(room.getRoomName());
            RoomUtilizationVO vo = new RoomUtilizationVO();
            vo.setRoomId(room.getId());
            vo.setRoomCode(room.getRoomCode());
            vo.setRoomName(room.getRoomName());
            vo.setLocation(room.getLocation());
            if (s != null) {
                vo.setScheduledCount(s.getScheduledCount());
                vo.setEmergencyCount(s.getEmergencyCount());
                vo.setOccupiedMinutes(s.getOccupiedMinutes());
            } else {
                vo.setScheduledCount(0);
                vo.setEmergencyCount(0);
                vo.setOccupiedMinutes(0L);
            }
            vo.setCapacityMinutes(capacityMinutes);
            vo.setUtilizationRate(rateOf(vo.getOccupiedMinutes(), capacityMinutes));
            rows.add(vo);
        }
        // 未登记手术间（手工输入名）的台也计入全院汇总差额，不丢
        long orphanMinutes = byRoom.values().stream().mapToLong(RoomUtilizationStatVO::getOccupiedMinutes).sum();
        long orphanCount = byRoom.values().stream().mapToLong(s -> s.getScheduledCount() == null ? 0 : s.getScheduledCount()).sum();
        if (orphanMinutes > 0 || orphanCount > 0) {
            RoomUtilizationVO orphan = new RoomUtilizationVO();
            orphan.setRoomName("未登记手术间（手工名）");
            orphan.setScheduledCount((int) orphanCount);
            orphan.setEmergencyCount(0);
            orphan.setOccupiedMinutes(orphanMinutes);
            orphan.setCapacityMinutes(0L);
            orphan.setUtilizationRate(BigDecimal.ZERO);
            rows.add(orphan);
        }
        // 全院汇总行
        long totalOccupied = rows.stream().mapToLong(v -> v.getOccupiedMinutes() == null ? 0 : v.getOccupiedMinutes()).sum();
        long totalCapacity = rows.stream().mapToLong(v -> v.getCapacityMinutes() == null ? 0 : v.getCapacityMinutes()).sum();
        RoomUtilizationVO total = new RoomUtilizationVO();
        total.setRoomName("全院合计");
        total.setScheduledCount(rows.stream().mapToInt(v -> v.getScheduledCount() == null ? 0 : v.getScheduledCount()).sum());
        total.setEmergencyCount(rows.stream().mapToInt(v -> v.getEmergencyCount() == null ? 0 : v.getEmergencyCount()).sum());
        total.setOccupiedMinutes(totalOccupied);
        total.setCapacityMinutes(totalCapacity);
        total.setUtilizationRate(rateOf(totalOccupied, totalCapacity));
        rows.add(total);
        return rows;
    }

    private LocalDate parseDay(String text, String label) {
        try {
            return TextUtil.hasText(text) ? LocalDate.parse(text.trim()) : LocalDate.now();
        } catch (DateTimeParseException e) {
            throw new BusinessException(label + "格式不正确：" + text + "（应为 yyyy-MM-dd）");
        }
    }

    private BigDecimal rateOf(Long occupied, Long capacity) {
        if (occupied == null || capacity == null || capacity <= 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(occupied * 100.0 / capacity).setScale(1, RoundingMode.HALF_UP);
    }

    // ==================== AI 排台建议（贪心 + 约束，只出建议不落库） ====================

    /** AI 预估时长：按手术级别（1级60 / 2级90 / 3级120 / 4级180 分钟），未定级别 90 */
    private static int estimateDurationMinutes(Integer operationLevel) {
        if (operationLevel == null) {
            return 90;
        }
        return switch (operationLevel) {
            case 1 -> 60;
            case 3 -> 120;
            case 4 -> 180;
            default -> 90;
        };
    }

    @Override
    public AiSuggestResultVO aiSuggest(AiSuggestQueryDTO dto) {
        LocalDate day = parseDay(dto == null ? null : dto.getDate(), "排台日期");
        List<Long> roomIds = dto == null ? null : dto.getRoomIds();
        List<Long> deptIds = deptScopeService.scopedDeptIds(null);
        LocalDateTime dayFrom = day.atStartOfDay();
        LocalDateTime dayTo = day.plusDays(1).atStartOfDay();
        // 建议时段必须与 schedule() 的落库校验同口径：只按「不重叠」推出来的空档，保存时会被间隔校验打回。
        // 口径只有一处来源（sys_config），这里不另写默认值。
        int roomGap = configMinutes(SystemConfigKeyConst.OPERATION_ROOM_TURNOVER_MINUTES, FALLBACK_ROOM_TURNOVER_MINUTES);
        int personGap = configMinutes(SystemConfigKeyConst.OPERATION_PERSON_HANDOVER_MINUTES, FALLBACK_PERSON_HANDOVER_MINUTES);

        // 手术间：roomIds 空=全部启用，否则在启用里过滤
        List<SysOperationRoom> rooms = sysOperationRoomMapper.selectList(new LambdaQueryWrapper<SysOperationRoom>()
                .eq(SysOperationRoom::getStatus, 1)
                .orderByAsc(SysOperationRoom::getSortOrder)
                .orderByAsc(SysOperationRoom::getRoomCode));
        List<SysOperationRoom> candidates = new ArrayList<>();
        for (SysOperationRoom room : rooms) {
            if (roomIds == null || roomIds.isEmpty() || roomIds.contains(room.getId())) {
                candidates.add(room);
            }
        }
        if (candidates.isEmpty()) {
            throw new BusinessException("未选择可用的手术间（无启用手术间或所选 id 不在启用列表）");
        }

        // 当日已排台（同间时段 + 人力占用）
        List<OperationApplyVO> scheduled = bizOperationApplyMapper.selectScheduledBetween(dayFrom, dayTo, deptIds);
        Map<String, List<LocalDateTime[]>> byRoom = new HashMap<>();
        Map<Long, List<LocalDateTime[]>> byPerson = new HashMap<>();
        for (OperationApplyVO s : scheduled) {
            String room = textOr(s.getOperationRoom(), "未登记手术间");
            byRoom.computeIfAbsent(room, k -> new ArrayList<>())
                    .add(new LocalDateTime[]{s.getPlannedStartTime(), s.getPlannedEndTime()});
            addPersonSpan(byPerson, s.getSurgeonId(), s.getPlannedStartTime(), s.getPlannedEndTime());
            addPersonSpan(byPerson, s.getAnesthetistId(), s.getPlannedStartTime(), s.getPlannedEndTime());
            addPersonSpan(byPerson, s.getCirculatingNurseId(), s.getPlannedStartTime(), s.getPlannedEndTime());
            addPersonSpan(byPerson, s.getScrubNurseId(), s.getPlannedStartTime(), s.getPlannedEndTime());
        }
        byRoom.values().forEach(list -> list.sort(Comparator.comparing(a -> a[0])));

        LocalTime open = LocalTime.of(8, 0);
        LocalTime close = LocalTime.of(18, 0);
        AiSuggestResultVO result = new AiSuggestResultVO();
        result.setDate(day.toString());
        result.setCapacityMinutesPerRoom(ROOM_DAILY_CAPACITY_MINUTES);

        List<OperationApplyVO> pending = bizOperationApplyMapper.selectUnscheduled(deptIds, AI_SUGGEST_POOL_LIMIT);
        for (OperationApplyVO op : pending) {
            int duration = estimateDurationMinutes(op.getOperationLevel());
            AiSuggestionVO best = null;
            for (SysOperationRoom room : candidates) {
                List<LocalDateTime[]> spans = byRoom.getOrDefault(room.getRoomName(), List.of());
                // 该房间当天全部可用空档逐个试人力：最早空档撞主刀/麻醉/护士时段分身时，
                // 继续试该房间后续空档（贪心取全局最早可行档，而不是一撞就弃房）
                for (LocalDateTime slotStart : availableSlots(day, open, close, spans, duration, roomGap)) {
                    LocalDateTime slotEnd = slotStart.plusMinutes(duration);
                    if (!personFree(byPerson, op, slotStart, slotEnd, personGap)) {
                        continue;
                    }
                    if (best == null || slotStart.isBefore(best.getSuggestedStart())) {
                        best = toSuggestion(op, duration, room.getRoomName(), slotStart, slotEnd, byRoom.get(room.getRoomName()));
                    }
                    break; // 该房间取第一个可行档即可，其余档由全局最早约束裁掉
                }
            }
            if (best != null) {
                result.getSuggestions().add(best);
                // 建议占用：同间 + 人力都推进（供后续单继续贪心）
                byRoom.computeIfAbsent(best.getSuggestedRoomName(), k -> new ArrayList<>())
                        .add(new LocalDateTime[]{best.getSuggestedStart(), best.getSuggestedEnd()});
                byRoom.get(best.getSuggestedRoomName()).sort(Comparator.comparing(a -> a[0]));
                addPersonSpan(byPerson, op.getSurgeonId(), best.getSuggestedStart(), best.getSuggestedEnd());
                addPersonSpan(byPerson, op.getAnesthetistId(), best.getSuggestedStart(), best.getSuggestedEnd());
                addPersonSpan(byPerson, op.getCirculatingNurseId(), best.getSuggestedStart(), best.getSuggestedEnd());
                addPersonSpan(byPerson, op.getScrubNurseId(), best.getSuggestedStart(), best.getSuggestedEnd());
            } else {
                AiSuggestionVO blocked = toSuggestion(op, duration, null, null, null, null);
                blocked.setReason("当日全部手术间在营业时段（08:00~18:00）内均无 ≥ " + duration
                        + " 分钟的连续空档（已扣除 " + roomGap + " 分钟清场周转，或已定主刀/麻醉/护士时段分身）");
                result.getBlocked().add(blocked);
            }
        }
        return result;
    }

    private static void addPersonSpan(Map<Long, List<LocalDateTime[]>> byPerson, Long employeeId,
                                      LocalDateTime start, LocalDateTime end) {
        if (employeeId != null && start != null && end != null) {
            byPerson.computeIfAbsent(employeeId, k -> new ArrayList<>())
                    .add(new LocalDateTime[]{start, end});
        }
    }

    /**
     * 同手术间当天全部可用空档（营业窗口内，与已排区间不重叠且扣掉清场周转，每段至少 duration 分钟）。
     *
     * <p>gap 是同一手术间的清场周转：已排台次前后各让出 gap 分钟，与 {@code schedule()} 的落库校验同口径，
     * 否则建议出来的"紧接上一台"的时段保存时必被拒。
     */
    private static List<LocalDateTime> availableSlots(LocalDate day, LocalTime open, LocalTime close,
                                                      List<LocalDateTime[]> spans, int duration, int gap) {
        List<LocalDateTime> out = new ArrayList<>();
        LocalDateTime cursor = LocalDateTime.of(day, open);
        LocalDateTime dayEnd = LocalDateTime.of(day, close);
        for (LocalDateTime[] raw : spans) {
            LocalDateTime s = raw[0] == null ? cursor : raw[0].minusMinutes(gap);
            LocalDateTime e = raw[1] == null ? cursor : raw[1].plusMinutes(gap);
            if (s.isBefore(cursor)) {
                // 与当前游标重叠/跨段：游标推到该段之后（若该段已开始）
                if (e.isAfter(cursor)) {
                    cursor = e;
                }
                continue;
            }
            if (e.isAfter(cursor)) {
                if (e.isBefore(dayEnd)) {
                    if (Duration.between(cursor, s).toMinutes() >= duration) {
                        out.add(cursor);
                    }
                    cursor = e;
                } else {
                    // 区间占满到营业结束
                    if (Duration.between(cursor, s).toMinutes() >= duration) {
                        out.add(cursor);
                    }
                    cursor = dayEnd;
                    break;
                }
            }
        }
        if (!cursor.plusMinutes(duration).isAfter(dayEnd)) {
            out.add(cursor);
        }
        return out;
    }

    /**
     * 已定主刀/麻醉/护士是否与建议时段分身（未定人不受限）。
     *
     * <p>gap 是同一个人的接台间隔：两台之间的空档不足 gap 也算分身，与 {@code schedule()} 的落库校验同口径。
     */
    private static boolean personFree(Map<Long, List<LocalDateTime[]>> byPerson, OperationApplyVO op,
                                      LocalDateTime start, LocalDateTime end, int gap) {
        return spanFree(byPerson, op.getSurgeonId(), start, end, gap)
                && spanFree(byPerson, op.getAnesthetistId(), start, end, gap)
                && spanFree(byPerson, op.getCirculatingNurseId(), start, end, gap)
                && spanFree(byPerson, op.getScrubNurseId(), start, end, gap);
    }

    private static boolean spanFree(Map<Long, List<LocalDateTime[]>> byPerson, Long employeeId,
                                    LocalDateTime start, LocalDateTime end, int gap) {
        if (employeeId == null) {
            return true;
        }
        for (LocalDateTime[] span : byPerson.getOrDefault(employeeId, List.of())) {
            if (span[0] != null && span[1] != null
                    && start.isBefore(span[1].plusMinutes(gap)) && span[0].minusMinutes(gap).isBefore(end)) {
                return false;
            }
        }
        return true;
    }

    private static AiSuggestionVO toSuggestion(OperationApplyVO op, int duration, String roomName,
                                               LocalDateTime start, LocalDateTime end,
                                               List<LocalDateTime[]> roomSpans) {
        AiSuggestionVO vo = new AiSuggestionVO();
        vo.setApplyId(op.getId());
        vo.setApplyNo(op.getApplyNo());
        vo.setPatientName(op.getPatientName());
        vo.setPlannedOperationName(op.getPlannedOperationName());
        vo.setOperationLevel(op.getOperationLevel());
        vo.setIsEmergency(op.getIsEmergency());
        vo.setApplyDeptName(op.getApplyDeptName());
        vo.setDurationMinutes(duration);
        vo.setSurgeonId(op.getSurgeonId());
        vo.setSurgeonName(op.getSurgeonName());
        vo.setAnesthetistId(op.getAnesthetistId());
        vo.setAnesthetistName(op.getAnesthetistName());
        vo.setCirculatingNurseId(op.getCirculatingNurseId());
        vo.setScrubNurseId(op.getScrubNurseId());
        vo.setSuggestedRoomName(roomName);
        vo.setSuggestedStart(start);
        vo.setSuggestedEnd(end);
        if (start != null) {
            boolean first = start.toLocalTime().equals(LocalTime.of(8, 0));
            String prev = "当日首台空档";
            if (!first && roomSpans != null) {
                for (LocalDateTime[] span : roomSpans) {
                    if (span[1] != null && !span[1].isAfter(start)) {
                        prev = "前一班 " + span[1].toLocalTime() + " 结束的接台空档";
                    }
                }
            }
            vo.setReason("AI 建议：" + prev + "（急诊优先 / 按申请先后 / 避开同间时段与人力分身）");
        }
        return vo;
    }


    // 四、完成（术前核对完成 → 已完成；回写首页明细 + 手术记录病历）

    @Override
    public OperationScheduleMatrixVO scheduleMatrix(String date) {
        LocalDate day;
        try {
            day = TextUtil.hasText(date) ? LocalDate.parse(date.trim()) : LocalDate.now();
        } catch (DateTimeParseException e) {
            throw new BusinessException("日期格式不正确：" + date + "（应为 yyyy-MM-dd）");
        }

        OperationScheduleMatrixVO matrix = new OperationScheduleMatrixVO();
        matrix.setDate(day.format(DateTimeFormatter.ISO_LOCAL_DATE));

        // 列 = 启用中的手术间主数据（顺序即总表列序）
        List<SysOperationRoom> enabledRooms = sysOperationRoomMapper.selectList(
                new LambdaQueryWrapper<SysOperationRoom>()
                        .eq(SysOperationRoom::getStatus, 1)
                        .orderByAsc(SysOperationRoom::getSortOrder)
                        .orderByAsc(SysOperationRoom::getRoomCode));

        LocalDateTime from = TimeUtil.dayStart(day);
        LocalDateTime to = TimeUtil.dayStart(day.plusDays(1));
        List<Long> deptIds = deptScopeService.scopedDeptIds(null);
        List<OperationApplyVO> scheduled = bizOperationApplyMapper.selectScheduledBetween(from, to, deptIds);
        List<OperationApplyVO> pending = bizOperationApplyMapper.selectUnscheduled(deptIds, UNSCHEDULED_POOL_LIMIT);
        matrix.setUnscheduledTotal(bizOperationApplyMapper.countUnscheduled(deptIds));
        ApprovalGate gate = approvalGate();
        scheduled.forEach(vo -> decorate(vo, gate));
        pending.forEach(vo -> decorate(vo, gate));

        // 三方核查轮数：只在这张表里批量回填一次（列表接口不查，避免 N+1）
        Map<Long, Long> phaseCounts = phaseCountsOf(scheduled, pending);
        scheduled.forEach(vo -> vo.setSafetyCheckPhases(
                phaseCounts.getOrDefault(vo.getId(), 0L).intValue()));
        pending.forEach(vo -> vo.setSafetyCheckPhases(0));

        // 落桶：手术间名与主数据对上的进对应列，对不上的进 others —— 一台都不能丢
        Map<String, List<OperationApplyVO>> byRoom = new LinkedHashMap<>();
        for (OperationApplyVO vo : scheduled) {
            byRoom.computeIfAbsent(textOr(vo.getOperationRoom(), "未指定手术间"),
                    k -> new ArrayList<>()).add(vo);
        }
        List<OperationScheduleMatrixVO.RoomColumn> columns = new ArrayList<>();
        for (SysOperationRoom room : enabledRooms) {
            OperationScheduleMatrixVO.RoomColumn col = new OperationScheduleMatrixVO.RoomColumn();
            col.setRoomId(room.getId());
            col.setRoomCode(room.getRoomCode());
            col.setRoomName(room.getRoomName());
            col.setLocation(room.getLocation());
            List<OperationApplyVO> ops = byRoom.remove(room.getRoomName());
            col.setOps(ops == null ? new ArrayList<>() : ops);
            columns.add(col);
        }
        List<OperationScheduleMatrixVO.RoomColumn> others = new ArrayList<>();
        byRoom.forEach((name, ops) -> {
            OperationScheduleMatrixVO.RoomColumn col = new OperationScheduleMatrixVO.RoomColumn();
            col.setRoomName(name);
            col.setOps(ops);
            others.add(col);
        });
        others.sort(Comparator.comparing(OperationScheduleMatrixVO.RoomColumn::getRoomName));

        matrix.setRooms(columns);
        matrix.setOthers(others);
        matrix.setUnscheduled(pending);
        matrix.setScheduledCount(scheduled.size());
        matrix.setEmergencyCount((int) scheduled.stream()
                .filter(vo -> Objects.equals(1, vo.getIsEmergency())).count());
        return matrix;
    }

    // 五、取消（仅待排期 / 已排期 → 已取消）

    /**
     * 批量取多张申请单的已签核查轮数（一次 IN 查询；唯一键 uk_check_apply_phase 保证一申请一时段一行，行数即轮数）
     */
    private Map<Long, Long> phaseCountsOf(List<OperationApplyVO>... groups) {
        List<Long> ids = new ArrayList<>();
        for (List<OperationApplyVO> group : groups) {
            group.forEach(vo -> {
                if (vo.getId() != null) {
                    ids.add(vo.getId());
                }
            });
        }
        Map<Long, Long> result = new HashMap<>();
        if (ids.isEmpty()) {
            return result;
        }
        List<BizOperationSafetyCheck> rows = bizOperationSafetyCheckMapper.selectList(
                new LambdaQueryWrapper<BizOperationSafetyCheck>()
                        .select(BizOperationSafetyCheck::getApplyId)
                        .in(BizOperationSafetyCheck::getApplyId, ids));
        for (BizOperationSafetyCheck row : rows) {
            result.merge(row.getApplyId(), 1L, Long::sum);
        }
        return result;
    }

    // 回写：手术记录病历

    @Override
    public List<OperationApplyVO.CheckItem> checkItems() {
        List<OperationApplyVO.CheckItem> list = new ArrayList<>();
        OperationCheckItems.all().forEach((code, label) -> {
            OperationApplyVO.CheckItem item = new OperationApplyVO.CheckItem();
            item.setCode(code);
            item.setLabel(label);
            item.setRequired(OperationCheckItems.REQUIRED.contains(code));
            list.add(item);
        });
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String save(OperationApplyUpsertDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        AdmissionVO admission = inpatientFacadeService.getAdmission(dto.getAdmissionId());
        if (admission == null) {
            throw new BusinessException("入院记录不存在");
        }
        if (!Objects.equals(AdmitStatusEnum.IN_HOSPITAL.getCode(), admission.getAdmitStatus())) {
            throw new BusinessException("该患者当前不是「在院」状态，不能申请手术（已出院的住院不能开手术单）");
        }
        PatientMasterVO patient = patientFacadeService.getPatient(admission.getPatientId());
        if (patient == null) {
            throw new BusinessException("患者不存在");
        }
        // 性别—术式矛盾拦截：男性专属术式（前列腺/包皮/睾丸等）不能挂到女性患者，女性专属术式同理，
        // 与病历质控 L01「性别与诊断矛盾」同类；性别未知时不判，避免码值不可信时误拦
        String genderConflict = operationGenderRule.conflictWord(patient.getGender(), dto.getPlannedOperationName());
        if (genderConflict != null) {
            throw new BusinessException(operationGenderRule.conflictMessage(
                    patient.getGender(), dto.getPlannedOperationName(), genderConflict));
        }
        // 术式适应证与年龄适配：术式对不上诊断、年龄不在术式适用范围，同样是"这台手术不该开在
        // 这个病人身上"，与性别矛盾同级。两条规则都走后台配置（QC-OP-INDICATION-001 / QC-OP-AGE-001）。
        AdmissionBriefVO admissionBrief = inpatientFacadeService.findAdmission(dto.getAdmissionId());
        String admissionDiagnosis = admissionBrief == null ? null : admissionBrief.getDiagnosis();
        List<String> clinicalConflicts = operationIndicationRule.conflicts(
                dto.getPlannedOperationName(), admissionDiagnosis, patient.getAge());
        if (!clinicalConflicts.isEmpty()) {
            throw new BusinessException(String.join("；", clinicalConflicts));
        }

        int isMain = dto.getIsMain();
        boolean create = dto.getId() == null;
        // 代录：手术室/麻醉替术者开单时，申请人落术者本人（准入看的是术者资质，不是录单人）
        boolean proxy = create && dto.getApplyDoctorId() != null
                && !dto.getApplyDoctorId().equals(operatorUser.getEmployeeId());

        BizOperationApply entity;
        if (create) {
            deptScopeService.assertDeptAccessible(admission.getDeptId());
            entity = new BizOperationApply();
            entity.setAdmissionId(dto.getAdmissionId());
            entity.setAdmissionNo(admission.getAdmissionNo());
            entity.setPatientId(admission.getPatientId());
            entity.setPatientName(patient.getPatientName());
            entity.setGender(patient.getGender());
            entity.setAge(patient.getAge());
            entity.setApplyDeptId(admission.getDeptId());
            entity.setApplyDeptName(deptNameOf(admission.getDeptId()));
            entity.setApplyWardName(wardNameOf(admission.getWardId()));
            entity.setApplyBedNo(bedNoOf(admission.getBedId()));
            entity.setApplyDoctorId(proxy ? dto.getApplyDoctorId() : operatorUser.getEmployeeId());
            entity.setApplyDoctorName(proxy
                    ? textOr(dto.getApplyDoctorName(), "代录医生")
                    : operatorUser.getRealName());
            entity.setApplyTime(TimeUtil.nowSeconds());
            entity.setApplyNo(nextApplyNo());
            entity.setOperationStatus(OperationApplyStatusEnum.PENDING_SCHEDULE.getCode());
        } else {
            entity = mustGet(dto.getId());
            deptScopeService.assertDeptAccessible(entity.getApplyDeptId());
            if (!Objects.equals(OperationApplyStatusEnum.PENDING_SCHEDULE.getCode(), entity.getOperationStatus())) {
                throw new BusinessException("手术单 " + entity.getApplyNo() + " 当前状态为「"
                        + OperationApplyStatusEnum.getLabelOrUnknown(entity.getOperationStatus())
                        + "」，只有「待排期」可以修改申请内容（排台后术式已对外承诺，改请先取消或走停手术）");
            }
            if (!Objects.equals(entity.getAdmissionId(), dto.getAdmissionId())) {
                throw new BusinessException("不允许把手术单改挂到另一次住院上");
            }
        }

        // 重复申请：同一住院 + 同一拟施术式，不允许并存两条未完成申请（四核对的"重复"）
        // 修改时排除本条自己的 id：否则改备注/改麻醉这类不动术式的编辑会命中自己，被误判成重复发起
        BizOperationApply unfinishedSame = bizOperationApplyMapper.findUnfinishedSameName(
                dto.getAdmissionId(), dto.getPlannedOperationName(), entity.getId());
        if (unfinishedSame != null) {
            throw new BusinessException("该住院已有一条未完成的「" + dto.getPlannedOperationName()
                    + "」手术申请（单号 " + unfinishedSame.getApplyNo() + "，当前状态「"
                    + OperationApplyStatusEnum.getLabelOrUnknown(unfinishedSame.getOperationStatus())
                    + "」），请先完成或取消后再发起（同一台手术申请两次属于重复）；"
                    + "若只是要接着往下走，请直接排台该单，不必重新申请");
        }
        // 主要手术唯一：同一次住院只能有一条主要手术申请
        if (isMain == 1
                && bizOperationApplyMapper.countMainOperation(dto.getAdmissionId(), entity.getId()) > 0) {
            throw new BusinessException("该住院已有一条「主要手术」申请，同一次住院只允许一条"
                    + "（首页主要手术只能有 1 条，与本条并存会导致首页出现两条主手术）");
        }

        // 术式必须是手术分级管理目录里的条目：级别以目录为准，不允许申请单自己填
        // （否则四级台填成二级就能绕过「四级必须医务科审批」和逐项授权两道闸）
        CatalogResolved resolved = resolveCatalog(dto, entity);

        entity.setPlannedOperationCode(dto.getPlannedOperationCode());
        entity.setPlannedOperationName(resolved != null && TextUtil.hasText(resolved.name())
                ? resolved.name() : dto.getPlannedOperationName());
        entity.setOperationLevel(resolved == null ? dto.getOperationLevel() : resolved.level());
        entity.setIncisionLevel(dto.getIncisionLevel());
        entity.setAnesthesiaType(dto.getAnesthesiaType());
        entity.setPreopDiagnosis(dto.getPreopDiagnosis());
        entity.setOperationReason(dto.getOperationReason());
        entity.setIsEmergency(dto.getIsEmergency() == null ? 0 : dto.getIsEmergency());
        entity.setIsMain(isMain);
        // 审批与排台阶段：新单从「待审批 + 未排台」起；修改内容等于换了术式/级别，审批结论作废重新走
        entity.setApprovalStatus(OperationApprovalStatusEnum.PENDING.getCode());
        entity.setApprovalLevel(OperationApprovalLevelEnum.DEPT.getCode());
        entity.setApproverId(null);
        entity.setApproverName(null);
        entity.setApprovalTime(null);
        entity.setApprovalOpinion(null);
        entity.setScheduleStage(OperationScheduleStageEnum.UNSCHEDULED.getCode());
        entity.setOccupyExpireTime(null);
        entity.setConfirmDoctorId(null);
        entity.setConfirmDoctorName(null);
        entity.setConfirmTime(null);
        if (dto.getRemark() != null) {
            entity.setRemark(dto.getRemark());
        }
        // 代录要留痕：单子上标明代录人，谁替他录的一目了然（术者本人申请不写这句）
        if (create && proxy) {
            String note = "代录：" + operatorUser.getRealName() + "（"
                    + textOr(operatorUser.getDeptName(), "非本科室") + "）";
            entity.setRemark(TextUtil.hasText(entity.getRemark())
                    ? entity.getRemark() + "；" + note : note);
        }

        if (create) {
            bizOperationApplyMapper.insert(entity);
        } else {
            int rows = bizOperationApplyMapper.update(entity, new LambdaUpdateWrapper<BizOperationApply>()
                    .eq(BizOperationApply::getId, entity.getId())
                    .eq(BizOperationApply::getOperationStatus, OperationApplyStatusEnum.PENDING_SCHEDULE.getCode()));
            if (rows == 0) {
                throw new BusinessException("手术单 " + entity.getApplyNo()
                        + " 当前状态已变化，只有「待排期」可以修改申请内容"
                        + "（排台后术式已对外承诺，改请先取消或走停手术）");
            }
        }
        gateTechAuth(entity.getApplyDoctorId(), TechAuthCategoryEnum.SURGERY.getCode(), 1,
                entity, "手术申请人", null);
        log.info("{}手术申请 applyNo={} admissionId={} 术式={} 急诊={} 主要={} 申请人={}",
                create ? "发起" : "修改", entity.getApplyNo(), entity.getAdmissionId(),
                entity.getPlannedOperationName(), entity.getIsEmergency(), entity.getIsMain(), operatorUser.getRealName());
        return entity.getApplyNo();
    }

    /**
     * 排台、术前核对、开台前按患者主档最新性别复核。
     * 申请保存后患者性别可能被更正，或历史/外部链路绕过保存接口写入了矛盾台次；
     * 状态继续推进前必须再次收口，并把申请单上的性别/年龄快照同步为最新值。
     */
    private void assertLatestGenderAllowed(BizOperationApply entity) {
        PatientMasterVO patient = patientFacadeService.getPatient(entity.getPatientId());
        Integer gender = patient == null ? entity.getGender() : patient.getGender();
        String operationName = entity.getPlannedOperationName();
        String conflictWord = operationGenderRule.conflictWord(gender, operationName);
        if (conflictWord != null) {
            throw new BusinessException(operationGenderRule.conflictMessage(gender, operationName, conflictWord));
        }
        if (patient != null) {
            entity.setGender(patient.getGender());
            if (patient.getAge() != null) {
                entity.setAge(patient.getAge());
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void schedule(OperationScheduleDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        LocalDateTime start = TimeUtil.toSeconds(dto.getPlannedStartTime());
        LocalDateTime end = TimeUtil.toSeconds(dto.getPlannedEndTime());
        if (!end.isAfter(start)) {
            throw new BusinessException("计划结束时间必须晚于开始时间");
        }

        BizOperationApply entity = mustGet(dto.getApplyId());
        deptScopeService.assertDeptAccessible(entity.getApplyDeptId());
        if (Objects.equals(OperationApplyStatusEnum.FINISHED.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 已完成，不能改排台信息");
        }
        if (Objects.equals(OperationApplyStatusEnum.CANCELLED.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 已取消，不能排台");
        }
        if (Objects.equals(OperationApplyStatusEnum.PREOP_CHECKED.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 已完成术前核对，改时段需要重新核对，请先与手术室确认后再停台重排");
        }
        if (Objects.equals(OperationApprovalStatusEnum.REJECTED.getCode(), entity.getApprovalStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 已被驳回，不能占台。请申请人按审批意见补齐资料后重新提交");
        }
        assertLatestGenderAllowed(entity);

        // 急诊台不套固定周转/接台间隔（由手术室现场协调），但重叠仍然拦
        boolean emergency = Objects.equals(1, entity.getIsEmergency());
        int roomGap = emergency ? 0
                : configMinutes(SystemConfigKeyConst.OPERATION_ROOM_TURNOVER_MINUTES, FALLBACK_ROOM_TURNOVER_MINUTES);
        int personGap = emergency ? 0
                : configMinutes(SystemConfigKeyConst.OPERATION_PERSON_HANDOVER_MINUTES, FALLBACK_PERSON_HANDOVER_MINUTES);

        // 排台冲突：先按「周转间隔外扩」捞同一手术间的邻台，再分「重叠」与「间隔不足」两种说法
        List<BizOperationApply> conflicts = bizOperationApplyMapper.selectRoomConflicts(
                dto.getOperationRoom(), start.minusMinutes(roomGap), end.plusMinutes(roomGap), entity.getId());
        if (!conflicts.isEmpty()) {
            BizOperationApply c = conflicts.get(0);
            String range = c.getPlannedStartTime().format(DateFormats.TIME_MINUTE) + "~"
                    + c.getPlannedEndTime().format(DateFormats.TIME_MINUTE);
            if (overlaps(c, start, end)) {
                throw new BusinessException("「" + dto.getOperationRoom() + "」在 " + range
                        + " 已被 " + c.getApplyNo() + "（" + c.getPatientName() + " "
                        + c.getPlannedOperationName() + "）占用，请换手术间或换时段");
            }
            throw new BusinessException("「" + dto.getOperationRoom() + "」"
                    + (c.getPlannedStartTime().isBefore(start) ? "上一台 " : "下一台 ")
                    + c.getApplyNo() + " 在 " + range + (c.getPlannedStartTime().isBefore(start) ? " 结束" : " 开始")
                    + "，与本次仅隔 " + intervalGapMinutes(c, start, end) + " 分钟，同一手术间至少需 "
                    + roomGap + " 分钟清场周转，请顺延或换手术间");
        }

        // 跨手术间人力冲突：主刀/助手/麻醉/巡回/洗手护士同一时段不能分身两台（不同间各自不撞，却占用了同一个人）
        String surgeonName = employeeNameOf(dto.getSurgeonId());
        assertNoPersonConflict(dto.getSurgeonId(), "主刀医师", surgeonName, start, end, entity.getId(), personGap);
        if (dto.getAnesthetistId() != null) {
            assertNoPersonConflict(dto.getAnesthetistId(), "麻醉医师", employeeNameOf(dto.getAnesthetistId()),
                    start, end, entity.getId(), personGap);
        }
        if (dto.getCirculatingNurseId() != null) {
            assertNoPersonConflict(dto.getCirculatingNurseId(), "巡回护士", employeeNameOf(dto.getCirculatingNurseId()),
                    start, end, entity.getId(), personGap);
        }
        if (dto.getScrubNurseId() != null) {
            assertNoPersonConflict(dto.getScrubNurseId(), "洗手护士", employeeNameOf(dto.getScrubNurseId()),
                    start, end, entity.getId(), personGap);
        }
        entity.setOperationRoom(dto.getOperationRoom());
        entity.setPlannedStartTime(start);
        entity.setPlannedEndTime(end);
        entity.setSurgeonId(dto.getSurgeonId());
        entity.setSurgeonName(surgeonName);
        // 助手：优先按多选员工ID落库，姓名快照由后端回填；未传 assistantIds 时兼容旧文本入参
        if (dto.getAssistantIds() != null) {
            List<Long> ids = dto.getAssistantIds().stream().filter(Objects::nonNull).distinct().toList();
            if (ids.size() > 9) {
                throw new BusinessException("助手最多选择 9 人");
            }
            if (ids.isEmpty()) {
                entity.setAssistantIds(null);
                entity.setAssistantName(null);
            } else {
                Map<Long, OperationStaffOptionVO> allowed = new HashMap<>();
                for (OperationStaffOptionVO opt : loadScheduleCandidates(entity).getAssistants()) {
                    allowed.put(opt.getId(), opt);
                }
                List<String> names = new ArrayList<>();
                for (Long id : ids) {
                    OperationStaffOptionVO opt = allowed.get(id);
                    if (opt == null) {
                        throw new BusinessException("助手「" + textOr(employeeNameOf(id), String.valueOf(id))
                                + "」不在本科室具备手术授权的医师范围内，请重新选择");
                    }
                    names.add(opt.getEmpName());
                }
                entity.setAssistantIds(ids.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(",")));
                entity.setAssistantName(String.join(",", names));
            }
        } else {
            entity.setAssistantIds(null);
            entity.setAssistantName(TextUtil.trimToNull(dto.getAssistantName()));
        }
        // 助手也要查分身：助手是本台实打实占住的人，之前只在 SQL 里跳过（逗号文本 LIKE 会串号），现按 FIND_IN_SET 精确比
        if (TextUtil.hasText(entity.getAssistantIds())) {
            for (String rawId : entity.getAssistantIds().split(",")) {
                if (!TextUtil.hasText(rawId)) {
                    continue;
                }
                Long assistantId = Long.valueOf(rawId.trim());
                assertNoPersonConflict(assistantId, "助手", employeeNameOf(assistantId),
                        start, end, entity.getId(), personGap);
            }
        }
        // 二级及以上手术必须有助手：一级（包皮环切、体表肿物切除等）允许单人主刀
        if (isAssistantRequired(entity.getOperationLevel()) && !TextUtil.hasText(entity.getAssistantIds())) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 缺助手，二级及以上手术至少需要 1 名助手，请选择助手后再排台");
        }
        entity.setAnesthetistId(dto.getAnesthetistId());
        entity.setAnesthetistName(employeeNameOf(dto.getAnesthetistId()));
        entity.setCirculatingNurseId(dto.getCirculatingNurseId());
        entity.setCirculatingNurseName(dto.getCirculatingNurseId() == null ? null : employeeNameOf(dto.getCirculatingNurseId()));
        entity.setScrubNurseId(dto.getScrubNurseId());
        entity.setScrubNurseName(dto.getScrubNurseId() == null ? null : employeeNameOf(dto.getScrubNurseId()));
        entity.setScheduleDoctorId(operatorUser.getEmployeeId());
        entity.setScheduleDoctorName(operatorUser.getRealName());
        entity.setScheduleTime(TimeUtil.nowSeconds());
        entity.setScheduleRemark(dto.getScheduleRemark());
        entity.setOperationStatus(OperationApplyStatusEnum.SCHEDULED.getCode());
        // 占位：间与时段先锁住，审批与麻醉派工到位后才能定版；超时由定时任务释放
        entity.setScheduleStage(OperationScheduleStageEnum.OCCUPIED.getCode());
        entity.setOccupyExpireTime(TimeUtil.nowSeconds().plusHours(OCCUPY_HOURS));
        int rows = bizOperationApplyMapper.update(entity, new LambdaUpdateWrapper<BizOperationApply>()
                .eq(BizOperationApply::getId, entity.getId())
                .notIn(BizOperationApply::getOperationStatus,
                        OperationApplyStatusEnum.FINISHED.getCode(),
                        OperationApplyStatusEnum.CANCELLED.getCode(),
                        OperationApplyStatusEnum.PREOP_CHECKED.getCode()));
        if (rows == 0) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 当前状态已变为已完成/已取消/已术前核对，不能排台，请刷新后重试");
        }
        gateTechAuth(dto.getSurgeonId(), TechAuthCategoryEnum.SURGERY.getCode(),
                entity.getOperationLevel(), entity, "主刀医师", surgeonName);
        if (dto.getAnesthetistId() != null) {
            gateTechAuth(dto.getAnesthetistId(), TechAuthCategoryEnum.ANESTHESIA.getCode(),
                    entity.getOperationLevel(), entity, "麻醉医师", entity.getAnesthetistName());
        }
        log.info("排台 applyNo={} 手术间={} {}~{} 主刀={} 排台人={}",
                entity.getApplyNo(), dto.getOperationRoom(),
                start.format(DateFormats.DATETIME), end.format(DateFormats.DATETIME), surgeonName, operatorUser.getRealName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String reassignTeam(OperationTeamReassignDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizOperationApply entity = mustGet(dto.getApplyId());
        deptScopeService.assertDeptAccessible(entity.getApplyDeptId());
        if (Objects.equals(OperationScheduleStageEnum.UNSCHEDULED.getCode(), entity.getScheduleStage())) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 还没排台，没有可改派的人员");
        }
        if (Objects.equals(OperationApplyStatusEnum.FINISHED.getCode(), entity.getOperationStatus())
                || Objects.equals(OperationApplyStatusEnum.CANCELLED.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 已完成/已取消，不能再改派人员");
        }
        // 已切皮就在台上，人员临时变更只能记在手术记录与安全核查表上，排台不再改（否则术后记录与排台两套人）
        if (entity.getOperationStartTime() != null) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 已开台，人员变更请在手术记录与安全核查表上登记");
        }
        OperationTeamRoleEnum role = OperationTeamRoleEnum.fromCode(dto.getRoleType());
        if (role == null) {
            throw new BusinessException("变更角色取值不合法");
        }
        Long newId = dto.getNewEmployeeId();
        String newName = employeeNameOf(newId);
        if (!TextUtil.hasText(newName)) {
            throw new BusinessException("新担任人不存在或已停用");
        }

        // 资质闸与排台同一口径：候选人池就是「申请科室 + 术式/级别授权」「麻醉岗位 + 麻醉授权」「手术室护士岗位」
        OperationScheduleCandidatesVO candidates = loadScheduleCandidates(entity);
        List<OperationStaffOptionVO> pool = switch (role) {
            case SURGEON -> candidates.getSurgeons();
            case ASSISTANT -> candidates.getAssistants();
            case ANESTHETIST -> candidates.getAnesthetists();
            case CIRCULATING_NURSE, SCRUB_NURSE -> candidates.getNurses();
        };
        boolean allowed = pool.stream().anyMatch(option -> Objects.equals(option.getId(), newId));
        if (!allowed) {
            String require = switch (role) {
                case SURGEON -> "需本科室医师且本术式、本级别在手术授权范围内";
                case ASSISTANT -> "需本科室医师且已取得手术类技术授权";
                case ANESTHETIST -> "需麻醉医师岗位且麻醉授权覆盖本级别";
                case CIRCULATING_NURSE, SCRUB_NURSE -> "需手术室护士岗位";
            };
            throw new BusinessException(newName + " 不能担任本台" + role.getLabel() + "（" + require + "）");
        }

        // 同台角色互斥：主刀不兼本台助手，巡回不兼本台洗手（器械清点必须两人各自清点、互相唱点）
        if (Objects.equals(OperationTeamRoleEnum.SURGEON, role)
                && TextUtil.hasText(entity.getAssistantIds())
                && Arrays.stream(entity.getAssistantIds().split(",")).map(String::trim).toList().contains(String.valueOf(newId))) {
            throw new BusinessException(newName + " 已是本台助手，不能同时担任主刀");
        }
        if (Objects.equals(OperationTeamRoleEnum.ASSISTANT, role) && Objects.equals(entity.getSurgeonId(), newId)) {
            throw new BusinessException(newName + " 是本台主刀，不能同时担任助手");
        }
        if (Objects.equals(OperationTeamRoleEnum.CIRCULATING_NURSE, role) && Objects.equals(entity.getScrubNurseId(), newId)) {
            throw new BusinessException(newName + " 是本台洗手（器械）护士，巡回与洗手不能是同一人");
        }
        if (Objects.equals(OperationTeamRoleEnum.SCRUB_NURSE, role) && Objects.equals(entity.getCirculatingNurseId(), newId)) {
            throw new BusinessException(newName + " 是本台巡回护士，巡回与洗手不能是同一人");
        }

        // 时段冲突：同一时段不能分身两台（接台间隔按系统参数，急诊台只拦重叠）
        int personGap = Objects.equals(1, entity.getIsEmergency()) ? 0
                : configMinutes(SystemConfigKeyConst.OPERATION_PERSON_HANDOVER_MINUTES, FALLBACK_PERSON_HANDOVER_MINUTES);
        assertNoPersonConflict(newId, role.getLabel(), newName,
                entity.getPlannedStartTime(), entity.getPlannedEndTime(), entity.getId(), personGap);

        // 术者变更 = 实施主体变了，须重新取得患者或家属书面同意（签字走纸质件随病历归档，这里只登记状态）。
        // 只在已过术前核对的台次上强制：术前核对前换主刀，术中同意书尚未签署，无从「重新」取得。
        Integer consent = dto.getConsentReconfirmed();
        if (Objects.equals(OperationTeamRoleEnum.SURGEON, role)
                && Objects.equals(OperationApplyStatusEnum.PREOP_CHECKED.getCode(), entity.getOperationStatus())
                && !Objects.equals(1, consent)) {
            throw new BusinessException("换主刀须重新取得患者或家属书面同意，请勾选「已重新签署纸质同意书」后再提交");
        }

        Long oldId = null;
        String oldName = null;
        switch (role) {
            case SURGEON -> {
                oldId = entity.getSurgeonId();
                oldName = entity.getSurgeonName();
                entity.setSurgeonId(newId);
                entity.setSurgeonName(newName);
            }
            case ANESTHETIST -> {
                oldId = entity.getAnesthetistId();
                oldName = entity.getAnesthetistName();
                entity.setAnesthetistId(newId);
                entity.setAnesthetistName(newName);
            }
            case CIRCULATING_NURSE -> {
                oldId = entity.getCirculatingNurseId();
                oldName = entity.getCirculatingNurseName();
                entity.setCirculatingNurseId(newId);
                entity.setCirculatingNurseName(newName);
            }
            case SCRUB_NURSE -> {
                oldId = entity.getScrubNurseId();
                oldName = entity.getScrubNurseName();
                entity.setScrubNurseId(newId);
                entity.setScrubNurseName(newName);
            }
            case ASSISTANT -> {
                List<String> ids = new ArrayList<>();
                if (TextUtil.hasText(entity.getAssistantIds())) {
                    for (String raw : entity.getAssistantIds().split(",")) {
                        if (TextUtil.hasText(raw)) {
                            ids.add(raw.trim());
                        }
                    }
                }
                Long targetOld = dto.getOldEmployeeId();
                if (targetOld != null) {
                    int idx = ids.indexOf(String.valueOf(targetOld));
                    if (idx < 0) {
                        throw new BusinessException("原助手不在这台手术的助手名单里，请重新选择要替换的人");
                    }
                    oldId = targetOld;
                    oldName = employeeNameOf(targetOld);
                    ids.set(idx, String.valueOf(newId));
                } else {
                    if (ids.contains(String.valueOf(newId))) {
                        throw new BusinessException(newName + " 已经是本台助手");
                    }
                    ids.add(String.valueOf(newId));
                }
                List<String> distinct = ids.stream().distinct().toList();
                if (distinct.size() > 9) {
                    throw new BusinessException("助手最多 9 人");
                }
                List<String> names = new ArrayList<>();
                for (String id : distinct) {
                    names.add(TextUtil.blankToDefault(employeeNameOf(Long.valueOf(id)), id));
                }
                entity.setAssistantIds(String.join(",", distinct));
                entity.setAssistantName(String.join(",", names));
            }
        }

        // 人员换了，术前核对的三方签名就失效（《手术安全核查制度》要求三方逐项核查签名），退回已排期重核
        StringBuilder hint = new StringBuilder("已把" + role.getLabel() + "由「"
                + TextUtil.blankToDefault(oldName, "未派") + "」改为「" + newName + "」");
        if (Objects.equals(OperationApplyStatusEnum.PREOP_CHECKED.getCode(), entity.getOperationStatus())) {
            entity.setOperationStatus(OperationApplyStatusEnum.SCHEDULED.getCode());
            hint.append("；术前核对已作废，需重新核对");
        }
        // 换主刀等于换术者，手术分级授权是按人给的，定版必须重走一遍
        if (Objects.equals(OperationTeamRoleEnum.SURGEON, role)
                && Objects.equals(OperationScheduleStageEnum.CONFIRMED.getCode(), entity.getScheduleStage())) {
            entity.setScheduleStage(OperationScheduleStageEnum.OCCUPIED.getCode());
            hint.append("；主刀变更需重新定版");
        }
        entity.setScheduleDoctorId(operatorUser.getEmployeeId());
        entity.setScheduleDoctorName(operatorUser.getRealName());
        entity.setScheduleTime(TimeUtil.nowSeconds());
        bizOperationApplyMapper.updateById(entity);

        String reason = dto.getReason() == null ? "" : dto.getReason().trim();
        if (reason.length() > 200) {
            reason = reason.substring(0, 200);
        }
        BizOperationTeamChange change = new BizOperationTeamChange();
        change.setApplyId(entity.getId());
        change.setApplyNo(entity.getApplyNo());
        change.setRoleType(role.getCode());
        change.setOldEmployeeId(oldId);
        change.setOldEmployeeName(oldName);
        change.setNewEmployeeId(newId);
        change.setNewEmployeeName(newName);
        change.setReason(reason);
        change.setConsentReconfirmed(Objects.equals(1, consent) ? 1 : 0);
        change.setOperatorId(operatorUser.getEmployeeId());
        change.setOperatorName(operatorUser.getRealName());
        change.setChangeTime(LocalDateTime.now());
        bizOperationTeamChangeMapper.insert(change);
        return hint.toString();
    }

    @Override
    public List<OperationTeamChangeVO> listTeamChanges(Long applyId) {
        if (applyId == null) {
            throw new BusinessException("手术申请单ID不能为空");
        }
        BizOperationApply entity = mustGet(applyId);
        deptScopeService.assertDeptAccessible(entity.getApplyDeptId());
        List<BizOperationTeamChange> rows = bizOperationTeamChangeMapper.selectList(
                new LambdaQueryWrapper<BizOperationTeamChange>()
                        .eq(BizOperationTeamChange::getApplyId, applyId)
                        .orderByDesc(BizOperationTeamChange::getChangeTime)
                        .orderByDesc(BizOperationTeamChange::getId));
        List<OperationTeamChangeVO> list = new ArrayList<>();
        for (BizOperationTeamChange row : rows) {
            OperationTeamChangeVO vo = new OperationTeamChangeVO();
            vo.setId(row.getId());
            vo.setRoleType(row.getRoleType());
            vo.setRoleLabel(OperationTeamRoleEnum.getLabel(row.getRoleType()));
            vo.setOldEmployeeName(TextUtil.blankToDefault(row.getOldEmployeeName(), "未派"));
            vo.setNewEmployeeName(TextUtil.blankToDefault(row.getNewEmployeeName(), ""));
            vo.setReason(TextUtil.blankToDefault(row.getReason(), ""));
            vo.setConsentReconfirmed(row.getConsentReconfirmed());
            vo.setOperatorName(TextUtil.blankToDefault(row.getOperatorName(), ""));
            vo.setChangeTime(row.getChangeTime());
            list.add(vo);
        }
        return list;
    }

    @Override
    public OperationScheduleCandidatesVO scheduleCandidates(Long applyId) {
        if (applyId == null) {
            throw new BusinessException("手术申请单ID不能为空");
        }
        return loadScheduleCandidates(mustGet(applyId));
    }

    /**
     * 排台人员候选：主刀/助手按「申请科室医生岗 + 技术授权」收口，麻醉按角色 + 麻醉授权收口，护士按手术室护士角色。
     */
    private OperationScheduleCandidatesVO loadScheduleCandidates(BizOperationApply entity) {
        LocalDate operateDate = entity.getPlannedStartTime() == null
                ? LocalDate.now() : entity.getPlannedStartTime().toLocalDate();
        List<EmployeeBriefVO> deptDoctors = systemFacadeService.listActiveEmployeesByPost(
                entity.getApplyDeptId(), StaffTypeEnum.DOCTOR.getCode(), null);
        Set<Long> surgeonAuthIds = new HashSet<>(employeeTechAuthService.listQualifiedEmployeeIds(
                TechAuthCategoryEnum.SURGERY.getCode(), entity.getOperationLevel(),
                entity.getPlannedOperationCode(), operateDate));
        Set<Long> assistantAuthIds = new HashSet<>(employeeTechAuthService.listQualifiedEmployeeIds(
                TechAuthCategoryEnum.SURGERY.getCode(), 1, null, operateDate));
        List<OperationStaffOptionVO> surgeons = deptDoctors.stream()
                .filter(e -> surgeonAuthIds.contains(e.getId()))
                .map(this::toStaffOption)
                .toList();
        List<OperationStaffOptionVO> assistants = deptDoctors.stream()
                .filter(e -> assistantAuthIds.contains(e.getId()))
                .map(this::toStaffOption)
                .toList();

        Set<Long> anesthetistAuthIds = new HashSet<>(employeeTechAuthService.listQualifiedEmployeeIds(
                TechAuthCategoryEnum.ANESTHESIA.getCode(), entity.getOperationLevel(),
                entity.getPlannedOperationCode(), operateDate));
        List<OperationStaffOptionVO> anesthetists = systemFacadeService.listActiveEmployeesByPost(
                        null, null, OperationRoleConst.ANESTHETIST_ROLE_CODE)
                .stream()
                .filter(e -> anesthetistAuthIds.contains(e.getId()))
                .map(this::toStaffOption)
                .toList();
        List<OperationStaffOptionVO> nurses = systemFacadeService.listActiveEmployeesByPost(
                        null, null, OperationRoleConst.THEATRE_NURSE_ROLE_CODE)
                .stream()
                .map(this::toStaffOption)
                .toList();

        OperationScheduleCandidatesVO vo = new OperationScheduleCandidatesVO();
        vo.setSurgeons(surgeons);
        vo.setAssistants(assistants);
        vo.setAnesthetists(anesthetists);
        vo.setNurses(nurses);
        return vo;
    }

    private OperationStaffOptionVO toStaffOption(EmployeeBriefVO emp) {
        OperationStaffOptionVO vo = new OperationStaffOptionVO();
        vo.setId(emp.getId());
        vo.setEmpName(emp.getEmpName());
        vo.setDeptId(emp.getDeptId());
        vo.setDeptName(emp.getDeptName());
        vo.setTitle(emp.getTitle());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(OperationApproveDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizOperationApply entity = mustGet(dto.getApplyId());
        if (Objects.equals(OperationApplyStatusEnum.CANCELLED.getCode(), entity.getOperationStatus())
                || Objects.equals(OperationApplyStatusEnum.FINISHED.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 已取消/已完成，不能审批");
        }
        Integer status = entity.getApprovalStatus();
        if (Objects.equals(OperationApprovalStatusEnum.REJECTED.getCode(), status)) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 已驳回，需申请人按意见修改后重新提交才能再审批");
        }
        if (Objects.equals(OperationApprovalStatusEnum.APPROVED.getCode(), status)) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 医务科已通过，无需重复审批");
        }
        boolean deptLevel = Objects.equals(OperationApprovalLevelEnum.DEPT.getCode(), dto.getApprovalLevel());
        if (deptLevel) {
            // 一级审批码只授科主任（613）：「能进审批动作」与「能签这一级」是两个码，
            // 医务科若用默认层级提交就等于替科主任签字，两級审批塌成一道
            if (!hasAuthority(DEPT_APPROVE_PERMISSION)) {
                throw new BusinessException("「科主任审批」需科主任岗位（本科室手术的分级授权与终审）");
            }
            // 科主任只审本科室：范围收口靠岗位数据权限，不靠前端隐藏
            deptScopeService.assertDeptAccessible(entity.getApplyDeptId());
            if (Objects.equals(OperationApprovalStatusEnum.DEPT_APPROVED.getCode(), status)) {
                throw new BusinessException("手术单 " + entity.getApplyNo()
                        + " 科主任已通过，下一步是医务科审批（四级手术）或直接定版（一~三级）");
            }
        } else {
            // 二级闸只签四级：一~三级科主任核准即终审，医务科复核的责任对象只有四级手术
            if (!hasAuthority(MEDICAL_APPROVE_PERMISSION)) {
                throw new BusinessException("「医务科审批」需医务科岗位（全院四级手术复核）");
            }
            if (!isMedicalLevelRequired(entity.getOperationLevel())) {
                throw new BusinessException("手术单 " + entity.getApplyNo() + " 是"
                        + TextUtil.blankToDefault(
                                dictCacheService.getDicDataLabel(DictTypeConst.OPERATION_LEVEL, entity.getOperationLevel()), "未定级")
                        + "手术，科主任核准即终审；医务科只复核四级手术");
            }
            // 顺序不能倒：四级手术先科室手术分级管理工作小组（科主任）评估，再医务管理部门复核
            if (!Objects.equals(OperationApprovalStatusEnum.DEPT_APPROVED.getCode(), status)) {
                throw new BusinessException("手术单 " + entity.getApplyNo() + " 四级手术须先由科主任核准，再由医务科复核");
            }
        }
        boolean pass = Objects.equals(OperationApproveResultEnum.PASS.getCode(), dto.getApproveResult());
        String opinion = dto.getOpinion() == null ? null : dto.getOpinion().trim();
        if (!pass && !TextUtil.hasText(opinion)) {
            throw new BusinessException("驳回必须填写审批意见，否则申请人不知道要改什么");
        }
        // 写库文本先截到列宽，避免 Data too long 把业务失败升级成 500
        if (opinion != null && opinion.length() > 500) {
            opinion = opinion.substring(0, 500);
        }
        entity.setApprovalStatus(pass
                ? (deptLevel ? OperationApprovalStatusEnum.DEPT_APPROVED.getCode()
                             : OperationApprovalStatusEnum.APPROVED.getCode())
                : OperationApprovalStatusEnum.REJECTED.getCode());
        entity.setApprovalLevel(dto.getApprovalLevel());
        entity.setApproverId(operatorUser.getEmployeeId());
        entity.setApproverName(operatorUser.getRealName());
        entity.setApprovalTime(TimeUtil.nowSeconds());
        entity.setApprovalOpinion(opinion);
        if (!pass) {
            // 驳回即释放占位：手术间与时段不能挂着一条做不了的单，否则别的单排不进来
            releaseOccupy(entity);
        }
        int rows = bizOperationApplyMapper.update(entity, new LambdaUpdateWrapper<BizOperationApply>()
                .eq(BizOperationApply::getId, entity.getId())
                .ne(BizOperationApply::getApprovalStatus, OperationApprovalStatusEnum.REJECTED.getCode()));
        if (rows == 0) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 审批状态已变化，请刷新后重试");
        }
        BizOperationApproval record = new BizOperationApproval();
        record.setApplyId(entity.getId());
        record.setApplyNo(entity.getApplyNo());
        record.setApprovalLevel(dto.getApprovalLevel());
        record.setApproveResult(dto.getApproveResult());
        record.setOpinion(opinion);
        record.setApproverId(operatorUser.getEmployeeId());
        record.setApproverName(operatorUser.getRealName());
        record.setApproveTime(entity.getApprovalTime());
        bizOperationApprovalMapper.insert(record);
        log.info("手术审批 applyNo={} 层级={} 结果={} 审批人={}",
                entity.getApplyNo(), dto.getApprovalLevel(),
                pass ? "通过" : "驳回", operatorUser.getRealName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirmSchedule(OperationScheduleConfirmDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizOperationApply entity = mustGet(dto.getApplyId());
        if (Objects.equals(OperationScheduleStageEnum.CONFIRMED.getCode(), entity.getScheduleStage())) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 已定版，如需调整请走停台重排");
        }
        if (!Objects.equals(OperationScheduleStageEnum.OCCUPIED.getCode(), entity.getScheduleStage())) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 尚未排台，没有可定版的间与时段");
        }
        if (!Objects.equals(OperationApplyStatusEnum.SCHEDULED.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 当前状态为「"
                    + OperationApplyStatusEnum.getLabelOrUnknown(entity.getOperationStatus()) + "」，只有「已排期」可以定版");
        }
        boolean emergency = Objects.equals(YesOrNoEnum.YES.getCode(), entity.getIsEmergency());
        boolean approved = Objects.equals(OperationApprovalStatusEnum.APPROVED.getCode(), entity.getApprovalStatus())
                || (Objects.equals(OperationApprovalStatusEnum.DEPT_APPROVED.getCode(), entity.getApprovalStatus())
                    && !isMedicalLevelRequired(entity.getOperationLevel()));
        if (!approved && !emergency) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 审批未通过（当前「"
                    + OperationApprovalStatusEnum.getLabelOrUnknown(entity.getApprovalStatus())
                    + "」），不能定版对外承诺"
                    + (isMedicalLevelRequired(entity.getOperationLevel()) ? "；四级手术须医务科审批" : ""));
        }
        if (entity.getAnesthetistId() == null && !emergency) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 尚未指派麻醉医师，定版前必须先派麻醉（麻醉科派工是定版的前置条件）");
        }
        assertTeamComplete(entity, "定版");
        if (entity.getOccupyExpireTime() != null && entity.getOccupyExpireTime().isBefore(TimeUtil.nowSeconds()) && !emergency) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 占位已超时释放，请重新排台");
        }
        LocalDateTime now = TimeUtil.nowSeconds();
        entity.setScheduleStage(OperationScheduleStageEnum.CONFIRMED.getCode());
        entity.setConfirmDoctorId(operatorUser.getEmployeeId());
        entity.setConfirmDoctorName(operatorUser.getRealName());
        entity.setConfirmTime(now);
        entity.setOccupyExpireTime(null);
        int rows = bizOperationApplyMapper.update(entity, new LambdaUpdateWrapper<BizOperationApply>()
                .eq(BizOperationApply::getId, entity.getId())
                .eq(BizOperationApply::getScheduleStage, OperationScheduleStageEnum.OCCUPIED.getCode()));
        if (rows == 0) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 已被定版或占位已释放，请刷新后重试");
        }
        log.info("排台定版 applyNo={} 手术间={} 定版人={}",
                entity.getApplyNo(), entity.getOperationRoom(), operatorUser.getRealName());
        generateCssdDemand(entity);
    }

    /**
     * 定版后按术式带出器械包需求（消毒供应侧落备包任务）。
     *
     * <p>为什么挂在定版而不是排台：占位阶段随时会被释放、术式也可能改，只有定版才是对供应室的承诺。
     * 失败不回滚定版——定版是临床事实，备包任务滞后可以由供应室手工补单，不能把手术台次卡住。
     */
    private void generateCssdDemand(BizOperationApply entity) {
        try {
            CssdDemandGenerateDTO dto = new CssdDemandGenerateDTO();
            dto.setApplyId(entity.getId());
            dto.setApplyNo(entity.getApplyNo());
            dto.setAdmissionId(entity.getAdmissionId());
            dto.setPatientId(entity.getPatientId());
            dto.setPatientName(entity.getPatientName());
            dto.setApplyDeptId(entity.getApplyDeptId());
            dto.setApplyDeptName(entity.getApplyDeptName());
            dto.setOperationRoom(entity.getOperationRoom());
            dto.setPlannedOperationCode(entity.getPlannedOperationCode());
            dto.setPlannedOperationName(entity.getPlannedOperationName());
            dto.setPlannedStartTime(entity.getPlannedStartTime());
            cssdDemandFacadeService.generateByApply(dto);
        } catch (Exception ex) {
            log.warn("[手术] 排台定版带出器械包需求失败 applyNo={}", entity.getApplyNo(), ex);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int expireOccupied() {
        List<BizOperationApply> expired = bizOperationApplyMapper.selectList(new LambdaQueryWrapper<BizOperationApply>()
                .eq(BizOperationApply::getScheduleStage, OperationScheduleStageEnum.OCCUPIED.getCode())
                .isNotNull(BizOperationApply::getOccupyExpireTime)
                .lt(BizOperationApply::getOccupyExpireTime, TimeUtil.nowSeconds())
                .in(BizOperationApply::getOperationStatus,
                        OperationApplyStatusEnum.PENDING_SCHEDULE.getCode(),
                        OperationApplyStatusEnum.SCHEDULED.getCode()));
        int released = 0;
        for (BizOperationApply entity : expired) {
            releaseOccupy(entity);
            String note = "占位超时（" + OCCUPY_HOURS + " 小时未定版）自动释放手术间与时段";
            entity.setScheduleRemark(TextUtil.hasText(entity.getScheduleRemark())
                    ? entity.getScheduleRemark() + "；" + note : note);
            bizOperationApplyMapper.update(entity, new LambdaUpdateWrapper<BizOperationApply>()
                    .eq(BizOperationApply::getId, entity.getId())
                    .eq(BizOperationApply::getScheduleStage, OperationScheduleStageEnum.OCCUPIED.getCode()));
            released++;
            log.info("占位超时释放 applyNo={} 原手术间={}", entity.getApplyNo(), entity.getOperationRoom());
        }
        return released;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int expireStale() {
        CurrentUser operator = UserUtils.getCurrentUser();
        Long operatorId = operator == null ? null : operator.getEmployeeId();
        String operatorName = operator == null ? "系统定时任务" : operator.getRealName();
        LocalDateTime todayStart = LocalDate.now().atStartOfDay();
        List<BizOperationApply> stale = bizOperationApplyMapper.selectList(new LambdaQueryWrapper<BizOperationApply>()
                .in(BizOperationApply::getOperationStatus,
                        OperationApplyStatusEnum.PENDING_SCHEDULE.getCode(),
                        OperationApplyStatusEnum.SCHEDULED.getCode(),
                        OperationApplyStatusEnum.PREOP_CHECKED.getCode())
                .isNotNull(BizOperationApply::getPlannedStartTime)
                .lt(BizOperationApply::getPlannedStartTime, todayStart));
        int closed = 0;
        for (BizOperationApply entity : stale) {
            Integer beforeStatus = entity.getOperationStatus();
            // 台次过了计划日期仍没开台/收台：等同手术室当日停台登记，作废并写明原因，避免永远挂在待建单/待开台
            entity.setOperationStatus(OperationApplyStatusEnum.CANCELLED.getCode());
            entity.setCancelReason(STALE_CANCEL_REASON);
            entity.setCancelDoctorId(operatorId);
            entity.setCancelDoctorName(operatorName);
            entity.setCancelTime(TimeUtil.nowSeconds());
            int rows = bizOperationApplyMapper.update(entity, new LambdaUpdateWrapper<BizOperationApply>()
                    .eq(BizOperationApply::getId, entity.getId())
                    .in(BizOperationApply::getOperationStatus,
                            OperationApplyStatusEnum.PENDING_SCHEDULE.getCode(),
                            OperationApplyStatusEnum.SCHEDULED.getCode(),
                            OperationApplyStatusEnum.PREOP_CHECKED.getCode()));
            if (rows > 0) {
                closed++;
                log.info("跨日超时台次自动作废 applyNo={} 计划={} {} 原状态={}",
                        entity.getApplyNo(), entity.getPlannedStartTime(), entity.getPatientName(),
                        OperationApplyStatusEnum.getLabel(beforeStatus));
            }
        }
        closed += abandonNeverScheduled(operatorId, operatorName);
        return closed;
    }

    /**
     * 待排期积压清理：申请超过 {@link #PENDING_ABANDON_HOURS} 小时、从头到尾没排上台的单，作废并写明原因。
     *
     * <p>为什么单独一段：{@link #expireStale()} 原来只认「planned_start_time 早于今日」，
     * 而待排期的单 planned_start_time 是空的，永远命中不了——排台链路一断，这些单就永久挂在待排里，
     * 越积越多（实测 700 条），手术排班台、器械清点待建单全被它们占着。
     */
    private int abandonNeverScheduled(Long operatorId, String operatorName) {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(PENDING_ABANDON_HOURS);
        List<BizOperationApply> abandoned = bizOperationApplyMapper.selectList(new LambdaQueryWrapper<BizOperationApply>()
                .eq(BizOperationApply::getOperationStatus, OperationApplyStatusEnum.PENDING_SCHEDULE.getCode())
                .isNull(BizOperationApply::getPlannedStartTime)
                .lt(BizOperationApply::getApplyTime, cutoff));
        int closed = 0;
        for (BizOperationApply entity : abandoned) {
            entity.setOperationStatus(OperationApplyStatusEnum.CANCELLED.getCode());
            entity.setCancelReason(ABANDON_CANCEL_REASON);
            entity.setCancelDoctorId(operatorId);
            entity.setCancelDoctorName(operatorName);
            entity.setCancelTime(TimeUtil.nowSeconds());
            int rows = bizOperationApplyMapper.update(entity, new LambdaUpdateWrapper<BizOperationApply>()
                    .eq(BizOperationApply::getId, entity.getId())
                    .eq(BizOperationApply::getOperationStatus, OperationApplyStatusEnum.PENDING_SCHEDULE.getCode()));
            if (rows > 0) {
                closed++;
            }
        }
        if (closed > 0) {
            log.info("[手术] 待排期超 {} 小时未排台自动作废 {} 条（申请 {} 之前）",
                    PENDING_ABANDON_HOURS, closed, cutoff);
        }
        return closed;
    }

    /**
     * 释放占位：清手术间/时段/麻醉派工，状态回「待排期」，阶段回「未排台」。
     *
     * <p>只在内存对象上改，落库由调用方带着条件更新完成（避免和审批、定时任务并发覆盖）。
     */
    private void releaseOccupy(BizOperationApply entity) {
        entity.setOperationRoom(null);
        entity.setPlannedStartTime(null);
        entity.setPlannedEndTime(null);
        entity.setAnesthetistId(null);
        entity.setAnesthetistName(null);
        entity.setScheduleStage(OperationScheduleStageEnum.UNSCHEDULED.getCode());
        entity.setOccupyExpireTime(null);
        entity.setOperationStatus(OperationApplyStatusEnum.PENDING_SCHEDULE.getCode());
    }

    /**
     * 该术式级别是否必须医务科审批（四级手术、超权限类）。
     */
    private boolean isMedicalLevelRequired(Integer operationLevel) {
        return operationLevel != null && operationLevel >= 4;
    }

    /**
     * 二级及以上手术必须有助手。
     *
     * <p>一级（包皮环切、体表肿物切除等）允许单人主刀，助手不强制；二级起步的术式无一能靠
     * 单人完成开野与配合，排台、定版、术前核对都必须至少 1 名助手。
     */
    private boolean isAssistantRequired(Integer operationLevel) {
        return operationLevel != null && operationLevel >= 2;
    }

    /**
     * 手术团队派齐校验：巡回护士、洗手（器械）护士每台必填，二级及以上手术必须有助手。
     *
     * <p>依据手术安全核查制度，手术医师、麻醉医师、手术室护士三方在场才允许开台；
     * 「待派」的台次不允许定版对外承诺，也不允许做术前核对（核对的就是这三方是否到位）。
     * 急诊台不放宽护士：夜间急诊手术同样要有巡回与器械护士在岗。
     */
    private void assertTeamComplete(BizOperationApply entity, String action) {
        List<String> missing = new ArrayList<>();
        if (entity.getCirculatingNurseId() == null) {
            missing.add("巡回护士");
        }
        if (entity.getScrubNurseId() == null) {
            missing.add("洗手（器械）护士");
        }
        if (isAssistantRequired(entity.getOperationLevel()) && !TextUtil.hasText(entity.getAssistantIds())) {
            missing.add("助手");
        }
        if (!missing.isEmpty()) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 手术团队未派齐（缺"
                    + String.join("、", missing) + "），不能" + action + "，请先在排台里补齐人员");
        }
    }

    /**
     * 当前登录人的手术审批口径：岗位 + 可审科室。
     *
     * <p>列表里算一次、逐行复用 —— 每行调一次数据权限会按行数打库（一页 200 行 = 200 次科室展开）。
     * 非审批岗的集合留空，行上两个 canXxxApprove 直接为 false。
     */
    private record ApprovalGate(boolean deptApprover, boolean medicalApprover, Set<Long> deptIds) {
    }

    private ApprovalGate approvalGate() {
        // 按授权码判而不是按当前角色名：一个账号可能多岗位，权限集合已是并集
        boolean deptApprover = hasAuthority(DEPT_APPROVE_PERMISSION);
        boolean medicalApprover = hasAuthority(MEDICAL_APPROVE_PERMISSION);
        // 医务科是全院数据范围（data_scope=1），不需要逐科室比对；只有科主任要按本科室收口
        Set<Long> deptIds = deptApprover ? deptScopeService.allowedDeptIds() : Set.of();
        return new ApprovalGate(deptApprover, medicalApprover, deptIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void preopCheck(OperationPreopCheckDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizOperationApply entity = mustGet(dto.getApplyId());
        deptScopeService.assertDeptAccessible(entity.getApplyDeptId());
        if (Objects.equals(OperationApplyStatusEnum.PENDING_SCHEDULE.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 尚未排台，不能做术前核对（手术间/时段/主刀都还没定，核对的是一个不存在的手术）");
        }
        if (!Objects.equals(OperationApplyStatusEnum.SCHEDULED.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 当前状态为「"
                    + OperationApplyStatusEnum.getLabelOrUnknown(entity.getOperationStatus())
                    + "」，只有「已排期」可以做术前核对");
        }
        // 定版才允许核对：占位单的间/时段还能被释放，核对的是会消失的台
        if (!Objects.equals(OperationScheduleStageEnum.CONFIRMED.getCode(), entity.getScheduleStage())
                && !Objects.equals(YesOrNoEnum.YES.getCode(), entity.getIsEmergency())) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 目前是「" + OperationScheduleStageEnum.getLabelOrUnknown(entity.getScheduleStage())
                    + "」，未定版不能做术前核对（避免核对完占位被释放、台不存在）");
        }
        assertLatestGenderAllowed(entity);
        assertTeamComplete(entity, "做术前核对");

        Set<Integer> codes;
        try {
            codes = OperationCheckItems.parse(dto.getCheckItems());
        } catch (IllegalArgumentException e) {
            throw new BusinessException(e.getMessage());
        }
        List<String> missing = OperationCheckItems.missingRequired(codes);
        if (!missing.isEmpty()) {
            throw new BusinessException("术前核对必核项未完成：" + String.join("；", missing)
                    + "。这 4 项少核任何一项，术前核对就不成立");
        }

        entity.setPreopCheckItems(OperationCheckItems.serialize(codes));
        entity.setPreopNote(dto.getPreopNote());
        entity.setPreopCheckDoctorId(operatorUser.getEmployeeId());
        entity.setPreopCheckDoctorName(operatorUser.getRealName());
        entity.setPreopCheckTime(TimeUtil.nowSeconds());
        entity.setOperationStatus(OperationApplyStatusEnum.PREOP_CHECKED.getCode());
        if (TextUtil.hasText(dto.getRemark())) {
            entity.setRemark(dto.getRemark());
        }
        // 守卫下沉到 WHERE：并发下状态被改离「已排期」时更新命中 0 行，兜底抛错（与上方 Java 校验同义）
        int rows = bizOperationApplyMapper.update(entity, new LambdaUpdateWrapper<BizOperationApply>()
                .eq(BizOperationApply::getId, entity.getId())
                .eq(BizOperationApply::getOperationStatus, OperationApplyStatusEnum.SCHEDULED.getCode()));
        if (rows == 0) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 当前状态已变化，只有「已排期」可以做术前核对");
        }
        log.info("术前核对完成 applyNo={} 核对项={} 异常说明={} 核对人={}",
                entity.getApplyNo(), entity.getPreopCheckItems(),
                TextUtil.hasText(dto.getPreopNote()) ? dto.getPreopNote() : "无", operatorUser.getRealName());
        sendCountTodo(entity);
    }

    /**
     * 器械清点待办：二级及以上手术完成术前核对后，第一轮清点必须在切皮前由洗手护士与巡回护士共同完成。
     * 待办投给这台手术指派的洗手护士与巡回护士（排台未指派时兜底投给有清点权限的手术室护士）；
     * 三轮签齐且相符后由 OperationCountServiceImpl 闭环，存在差异时保持待处理。
     */
    private void sendCountTodo(BizOperationApply entity) {
        Integer level = entity.getOperationLevel();
        if (level == null || level < 2) {
            return;
        }
        try {
            Map<Long, String> receivers = new LinkedHashMap<>();
            if (entity.getScrubNurseId() != null) {
                receivers.put(entity.getScrubNurseId(), entity.getScrubNurseName());
            }
            if (entity.getCirculatingNurseId() != null) {
                receivers.put(entity.getCirculatingNurseId(), entity.getCirculatingNurseName());
            }
            if (receivers.isEmpty()) {
                for (EmployeeBriefVO emp : systemFacadeService.listEmployeesByPermissionExcludingRole(
                        COUNT_EDIT_PERMISSION, SYSTEM_ADMIN_ROLE_CODE)) {
                    if (emp.getId() != null) {
                        receivers.put(emp.getId(), emp.getEmpName());
                    }
                }
            }
            if (receivers.isEmpty()) {
                log.warn("器械清点待办未发送：applyNo={} 既未指派洗手/巡回护士，也没有具备 {} 权限的护士",
                        entity.getApplyNo(), COUNT_EDIT_PERMISSION);
                return;
            }
            String title = "手术器械清点：" + textOr(entity.getPatientName(), "") + " " + textOr(entity.getPlannedOperationName(), "");
            String content = "手术单 " + entity.getApplyNo() + "（" + textOr(entity.getOperationRoom(), "未定手术间")
                    + "）已完成术前核对，请在切皮前由洗手护士与巡回护士完成第一轮器械/敷料清点并登记。";
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("patientName", entity.getPatientName());
            payload.put("applyNo", entity.getApplyNo());
            payload.put("operationRoom", entity.getOperationRoom());
            payload.put("itemName", entity.getPlannedOperationName());
            String payloadJson = JSONUtil.toJsonStr(payload);
            for (Map.Entry<Long, String> receiver : receivers.entrySet()) {
                sysMessageService.sendSystemMessage(receiver.getKey(), textOr(receiver.getValue(), "站内用户"),
                        title, content, BizTypeEnum.OPERATION_COUNT.getType(), entity.getId(),
                        "warning", payloadJson, 0);
            }
        } catch (Exception ex) {
            // 待办投递失败不回滚术前核对：核对事实已落库，收件箱滞后不能把临床流程卡住
            log.warn("[手术] 器械清点待办发送失败 applyNo={}", entity.getApplyNo(), ex);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void start(OperationStartDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizOperationApply entity = mustGet(dto.getApplyId());
        deptScopeService.assertDeptAccessible(entity.getApplyDeptId());
        if (Objects.equals(OperationApplyStatusEnum.CANCELLED.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 已取消，不能开台");
        }
        if (Objects.equals(OperationApplyStatusEnum.FINISHED.getCode(), entity.getOperationStatus())
                || entity.getOperationEndTime() != null) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 已登记结束时间，不能再补「开始」");
        }
        if (!Objects.equals(OperationApplyStatusEnum.PREOP_CHECKED.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 当前状态为「"
                    + OperationApplyStatusEnum.getLabelOrUnknown(entity.getOperationStatus())
                    + "」，术前核对没做完不能开台");
        }
        // 重复开台不报错：公告屏的轮询与人工点「开始」可能撞在同一分钟，已经开过就按原时间
        if (entity.getOperationStartTime() != null) {
            return;
        }
        assertLatestGenderAllowed(entity);
        LocalDateTime start = dto.getOperationStartTime() == null
                ? TimeUtil.nowSeconds() : TimeUtil.toSeconds(dto.getOperationStartTime());
        entity.setOperationStartTime(start);
        if (TextUtil.hasText(dto.getRemark())) {
            entity.setRemark(dto.getRemark());
        }
        // 守卫下沉到 WHERE：并发下状态被改离「术前核对完成」时更新命中 0 行
        int rows = bizOperationApplyMapper.update(entity, new LambdaUpdateWrapper<BizOperationApply>()
                .eq(BizOperationApply::getId, entity.getId())
                .eq(BizOperationApply::getOperationStatus, OperationApplyStatusEnum.PREOP_CHECKED.getCode())
                .isNull(BizOperationApply::getOperationStartTime));
        if (rows == 0) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 状态已变化（可能已被并发开台或取消），请刷新后重试");
        }
        log.info("手术开始 applyNo={} 术式={} 开始时间={} 手术间={} 登记人={}",
                entity.getApplyNo(), entity.getPlannedOperationName(),
                start.format(DateFormats.DATETIME), entity.getOperationRoom(), operatorUser.getRealName());
    }

    // 展示态

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void finish(OperationFinishDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizOperationApply entity = mustGet(dto.getApplyId());
        deptScopeService.assertDeptAccessible(entity.getApplyDeptId());
        if (Objects.equals(OperationApplyStatusEnum.CANCELLED.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 已取消，不能完成");
        }
        if (Objects.equals(OperationApplyStatusEnum.FINISHED.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 已完成，不能重复回写"
                    + "（重复执行会产生第二份手术记录与第二条首页手术明细）");
        }
        if (!Objects.equals(OperationApplyStatusEnum.PREOP_CHECKED.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 当前状态为「"
                    + OperationApplyStatusEnum.getLabelOrUnknown(entity.getOperationStatus())
                    + "」，未完成术前核对不能登记完成（术后补一条核对记录属于伪造，必须先把核对做完）");
        }

        // 开过台的（公告屏/手术间登记过实际开始时间）按开台时间算时长，不再让收尾的人猜开始时间
        LocalDateTime start = dto.getOperationStartTime() == null
                ? entity.getOperationStartTime()
                : TimeUtil.toSeconds(dto.getOperationStartTime());
        LocalDateTime end = TimeUtil.toSeconds(dto.getOperationEndTime());
        if (start == null) {
            throw new BusinessException("实际开始时间不能为空（没有开台时间算不出手术时长，先登记开始再登记完成）");
        }
        if (!end.isAfter(start)) {
            throw new BusinessException("实际结束时间必须晚于开始时间");
        }

        AdmissionVO admission = inpatientFacadeService.getAdmission(entity.getAdmissionId());
        if (admission == null) {
            throw new BusinessException("入院记录不存在，无法回写（admissionId=" + entity.getAdmissionId() + "）");
        }
        if (!Objects.equals(AdmitStatusEnum.IN_HOSPITAL.getCode(), admission.getAdmitStatus())) {
            throw new BusinessException("该患者已出院，不能再登记手术完成（手术是住院期间发生的事件；"
                    + "出院后发现漏登记，请走病案质控缺陷流程补记，而不是直接改已结算的住院）");
        }

        // 归档闸门：已归档的病案首页不能再加手术明细（同"归档后病历不可修改"）
        if (inpatientFacadeService.isSummaryArchived(entity.getAdmissionId())) {
            throw new BusinessException("该住院的病案首页已归档，不能再回写手术明细（归档数据不可改）");
        }

        // 器械清点闸门：只要这台手术建过清点单，就必须三轮走完且对得上，
        guardCount(entity);

        // 三方安全核查闸门
        guardSafetyCheck(entity);

        LocalDateTime now = TimeUtil.nowSeconds();
        String actualName = dto.getActualOperationName().trim();
        String basis = buildOperationBasis(dto);

        SurgeryOperationDTO op = new SurgeryOperationDTO();
        op.setAdmissionId(entity.getAdmissionId());
        op.setApplyId(entity.getId());
        op.setIsMain(entity.getIsMain());
        op.setOperationCode(TextUtil.hasText(dto.getActualOperationCode())
                ? dto.getActualOperationCode() : entity.getPlannedOperationCode());
        op.setOperationName(actualName);
        op.setOperationDate(start);
        op.setOperationLevel(entity.getOperationLevel());
        op.setIncisionLevel(entity.getIncisionLevel());
        op.setAnesthesiaType(entity.getAnesthesiaType());
        op.setSurgeonId(entity.getSurgeonId());
        op.setSurgeonName(entity.getSurgeonName());
        op.setAssistantName(entity.getAssistantName());
        op.setOperationBasis(basis);
        op.setRemark("系统回写：手术申请单号 " + entity.getApplyNo()
                + "，主刀 " + textOr(entity.getSurgeonName(), "未指定")
                + "，麻醉方式 " + OperationAnesthesiaMethodEnum.getLabel(entity.getAnesthesiaType()));
        // 首页明细的重复闸、序号重排、is_surgery 置位都在首页写入方里做（它才是这张表的所有者）
        SurgeryOperationVO opVo = inpatientFacadeService.appendSurgeryOperation(op);

        // ② 回写手术记录病历（record_type=5）
        ClosedLoopRecordVO record = writeBackRecord(entity, admission, dto, start, end, basis, now);

        entity.setActualOperationCode(dto.getActualOperationCode());
        entity.setActualOperationName(actualName);
        entity.setOperationStartTime(start);
        entity.setOperationEndTime(end);
        entity.setBloodLoss(dto.getBloodLoss());
        entity.setIntraopFindings(dto.getIntraopFindings());
        entity.setIntraopProcedure(dto.getIntraopProcedure());
        entity.setPostopNote(dto.getPostopNote());
        entity.setSpecimenSent(dto.getSpecimenSent());
        entity.setFinishDoctorId(operatorUser.getEmployeeId());
        entity.setFinishDoctorName(operatorUser.getRealName());
        entity.setFinishTime(now);
        entity.setOperationId(opVo.getId());
        entity.setRecordId(record.getId());
        entity.setOperationStatus(OperationApplyStatusEnum.FINISHED.getCode());
        if (TextUtil.hasText(dto.getRemark())) {
            entity.setRemark(dto.getRemark());
        }
        // 状态守卫下沉到 WHERE：读-判-写之间并发回写完成/取消会使 Java 侧判断失效，
        // 重复执行会产生第二份手术记录与第二条首页手术明细
        int rows = bizOperationApplyMapper.update(entity, new LambdaUpdateWrapper<BizOperationApply>()
                .eq(BizOperationApply::getId, entity.getId())
                .eq(BizOperationApply::getOperationStatus, OperationApplyStatusEnum.PREOP_CHECKED.getCode()));
        if (rows == 0) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 状态已变更（可能已被并发登记完成或取消），"
                    + "未完成术前核对不能登记完成，请刷新后重试");
        }

        log.info("手术完成 applyNo={} 术式={} {}~{} 首页明细ID={} 病历号={} 录入人={}",
                entity.getApplyNo(), actualName, start.format(DateFormats.DATETIME), end.format(DateFormats.DATETIME),
                opVo.getId(), record.getRecordNo(), operatorUser.getRealName());

        // ③ 手术费记账：手术本身也是一笔费用。此前这条链路只记了麻醉费（AN 类），
        //    手术费一分没记，科室收入里就只剩一块麻醉，手术这台业务等于白做。
        //    记账走独立事务：记不上不能把"手术完成"这个临床事实回滚掉，
        //    失败原因留在记账行的 fail_reason 上，回头可以补计（同一张单幂等，补计不会重复收费）。
        try {
            OperationChargeSummaryVO charge = operationChargeBiller.billSurgery(entity);
            log.info("手术费记账 applyNo={} 成功={} 失败={} 合计¥{} {}",
                    entity.getApplyNo(), charge.getSuccessItems(), charge.getFailedItems(),
                    charge.getAmount(), charge.getMessages());
        } catch (Exception e) {
            log.error("手术费记账异常 applyNo={}（不影响手术完成，可补计）", entity.getApplyNo(), e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(OperationCancelDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizOperationApply entity = mustGet(dto.getApplyId());
        deptScopeService.assertDeptAccessible(entity.getApplyDeptId());
        if (Objects.equals(OperationApplyStatusEnum.CANCELLED.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo() + " 已取消，不能重复取消");
        }
        if (Objects.equals(OperationApplyStatusEnum.FINISHED.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 已完成，不能取消；已完成的手术已经写进首页和病历，取消它就是销毁证据");
        }
        if (Objects.equals(OperationApplyStatusEnum.PREOP_CHECKED.getCode(), entity.getOperationStatus())) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 已完成术前核对，不能取消（患者已进入手术区流程）；要停台请由手术室登记停手术并写明原因");
        }
        entity.setOperationStatus(OperationApplyStatusEnum.CANCELLED.getCode());
        entity.setCancelReason(dto.getCancelReason());
        entity.setCancelDoctorId(operatorUser.getEmployeeId());
        entity.setCancelDoctorName(operatorUser.getRealName());
        entity.setCancelTime(TimeUtil.nowSeconds());
        // 守卫下沉到 WHERE：并发下已被取消/完成/术前核对时更新命中 0 行，兜底抛错（与上方 Java 校验同义）
        int rows = bizOperationApplyMapper.update(entity, new LambdaUpdateWrapper<BizOperationApply>()
                .eq(BizOperationApply::getId, entity.getId())
                .notIn(BizOperationApply::getOperationStatus,
                        OperationApplyStatusEnum.CANCELLED.getCode(),
                        OperationApplyStatusEnum.FINISHED.getCode(),
                        OperationApplyStatusEnum.PREOP_CHECKED.getCode()));
        if (rows == 0) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 当前状态已变为已取消/已完成/已术前核对，不能取消，请刷新后重试");
        }
        log.info("取消手术 applyNo={} 原因={} 操作人={}",
                entity.getApplyNo(), dto.getCancelReason(), operatorUser.getRealName());
        cancelCssdDemand(entity.getId(), dto.getCancelReason());
    }

    /**
     * 停台后撤掉还没到台上的备包任务（已签收的包不动 —— 那几只已经在手术间了，撤单会让回收单找不着来处）。
     * 失败不回滚取消：停台是临床决定，备包任务滞后由供应室手工撤。
     */
    private void cancelCssdDemand(Long applyId, String reason) {
        try {
            cssdDemandFacadeService.cancelByApply(applyId, reason);
        } catch (Exception ex) {
            log.warn("[手术] 停台撤销器械包需求失败 applyId={}", applyId, ex);
        }
    }


    /**
     * 把这次手术回写成一份住院病历（record_type=5 手术记录，状态直接「已提交」）。
     */
    private ClosedLoopRecordVO writeBackRecord(BizOperationApply entity, AdmissionVO admission,
                                               OperationFinishDTO dto,
                                               LocalDateTime start, LocalDateTime end,
                                               String basis, LocalDateTime now) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        PatientMasterVO patient = patientFacadeService.getPatient(admission.getPatientId());
        if (patient == null) {
            throw new BusinessException("患者不存在，无法回写手术记录");
        }

        String deptName = deptNameOf(admission.getDeptId());
        String wardName = wardNameOf(admission.getWardId());
        String bedNo = bedNoOf(admission.getBedId());

        StringBuilder course = new StringBuilder();
        course.append("手术名称：").append(dto.getActualOperationName()).append('\n');
        course.append("手术时间：").append(start.format(DateFormats.DATETIME)).append(" ~ ").append(end.format(DateFormats.DATETIME))
                .append("（").append(AnesthesiaCalcs.durationText(
                        Duration.between(start, end).toMinutes())).append("）\n");
        course.append("术中所见：").append(dto.getIntraopFindings()).append('\n');
        course.append("手术经过：").append(dto.getIntraopProcedure()).append('\n');
        course.append("术后处理：").append(dto.getPostopNote());
        if (dto.getBloodLoss() != null) {
            course.append('\n').append("术中出血量：").append(dto.getBloodLoss()).append(" ml");
        }
        if (TextUtil.hasText(dto.getSpecimenSent())) {
            course.append('\n').append("标本送检：").append(dto.getSpecimenSent());
        }
        if (TextUtil.hasText(entity.getPreopCheckItems())) {
            course.append('\n').append("术前核对：")
                    .append(OperationCheckItems.summaryText(entity.getPreopCheckItems()));
        }

        ClosedLoopRecordDTO record = new ClosedLoopRecordDTO();
        record.setAdmissionId(admission.getAdmissionId());
        record.setPatientId(admission.getPatientId());
        record.setPatientNo(patient.getPatientNo());
        record.setPatientName(patient.getPatientName());
        record.setGender(patient.getGender());
        record.setAge(patient.getAge());
        record.setAgeUnit(1);
        record.setDeptId(admission.getDeptId());
        record.setDeptName(deptName);
        record.setWardId(admission.getWardId());
        record.setWardName(wardName);
        record.setBedNo(bedNo);
        record.setRecordType(InpatientRecordTypeEnum.OPERATION_RECORD.getCode());
        record.setRecordTitle("手术记录");
        record.setRecordTime(end);
        record.setDiagnosisName(entity.getPreopDiagnosis());
        record.setCourseNote(course.toString());
        record.setRemark("系统回写：手术申请单号 " + entity.getApplyNo()
                + "，主刀 " + textOr(entity.getSurgeonName(), "未指定")
                + "，麻醉方式 " + OperationAnesthesiaMethodEnum.getLabel(entity.getAnesthesiaType())
                + "，手术级别 " + dictCacheService.getDicDataLabel(DictTypeConst.OPERATION_LEVEL, entity.getOperationLevel())
                + "，切口等级 " + dictCacheService.getDicDataLabel(DictTypeConst.INCISION_LEVEL, entity.getIncisionLevel()));
        record.setRecordStatus(RecordStatusEnum.SUBMITTED.getCode());
        record.setDoctorId(entity.getSurgeonId() != null ? entity.getSurgeonId() : operatorUser.getEmployeeId());
        record.setDoctorName(TextUtil.hasText(entity.getSurgeonName())
                ? entity.getSurgeonName() : operatorUser.getRealName());
        record.setSubmitTime(now);
        return inpatientFacadeService.appendClosedLoopRecord(record);
    }

    /**
     * 器械清点闸门。
     *
     * <p>「建了清点单就必须走满三轮」只对已建单的手术有效；二级及以上手术连清点单都没有
     * 就直接登记完成，等于把异物遗留唯一能在关腔前发现的机制变成了可选项。
     * 一级手术（穿刺、换药、浅表切开）器械不入体腔，不强制。
     */
    private void guardCount(BizOperationApply entity) {
        long sheets = bizOperationCountMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<BizOperationCount>()
                        .eq(BizOperationCount::getApplyId, entity.getId()));
        if (sheets == 0) {
            Integer level = entity.getOperationLevel();
            if (level != null && level >= 2) {
                throw new BusinessException("手术单 " + entity.getApplyNo() + " 是"
                        + dictCacheService.getDicDataLabel(DictTypeConst.OPERATION_LEVEL, level)
                        + "，必须先建立器械清点单并走完三轮（术前 → 关体前 → 关体后）才能登记完成");
            }
            return;
        }
        if (bizOperationCountMapper.countDiscrepancy(entity.getId()) > 0) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 的器械清点存在未处理的差异，不能登记手术完成 —— "
                    + "先把差异查清并在清点单上写明处理结果（这一条是异物遗留唯一能在关腔前发现的机制）");
        }
        if (bizOperationCountMapper.countUnfinished(entity.getId()) > 0) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 的器械清点尚未走完三轮（术前 → 关体前 → 关体后），不能登记手术完成");
        }
    }

    /**
     * 三方安全核查闸门（P134.2）。
     *
     * <p>与 {@code guardCount} 同一条理由："手术完成"是这台手术对外生效的那一刻；
     * 核查签了两轮就登记完成，意味着麻醉实施前/术后离室那一次核对根本没做，
     * 而单子上却留着看起来走过流程的签名 —— 这比没签更糟。
     */
    private void guardSafetyCheck(BizOperationApply entity) {
        long phases = bizOperationSafetyCheckMapper.countPhases(entity.getId());
        if (phases > 0 && phases < SafetyCheckItems.ALL_PHASES.size()) {
            throw new BusinessException("手术单 " + entity.getApplyNo()
                    + " 的安全核查只签了 " + phases + " 轮（共 3 轮：麻醉实施前 → 手术开始前 → 患者离开手术室前），"
                    + "签过就要签满，否则不能登记手术完成");
        }
    }

    /**
     * 首页手术明细的"手术依据"：四核对里"编码有没有病历支持"的那一段。
     */
    private String buildOperationBasis(OperationFinishDTO dto) {
        String basis = "手术记录：术中所见 "
                + dto.getIntraopFindings() + "；手术经过 " + dto.getIntraopProcedure();
        return basis.length() > 490 ? basis.substring(0, 490) + "…" : basis;
    }

    private void decorate(OperationApplyVO vo, ApprovalGate gate) {
        vo.setOperationStatusText(OperationApplyStatusEnum.getLabel(vo.getOperationStatus()));
        vo.setOperationLevelText(dictCacheService.getDicDataLabel(DictTypeConst.OPERATION_LEVEL, vo.getOperationLevel()));
        vo.setIncisionLevelText(dictCacheService.getDicDataLabel(DictTypeConst.INCISION_LEVEL, vo.getIncisionLevel()));
        vo.setAnesthesiaTypeText(OperationAnesthesiaMethodEnum.getLabel(vo.getAnesthesiaType()));
        vo.setIsEmergencyText(YesOrNoEnum.getLabel(vo.getIsEmergency()));
        vo.setIsMainText(vo.getIsMain() == null ? "" : (vo.getIsMain() == 1 ? "主要手术" : "次要手术"));
        vo.setGenderText(SysGenderEnum.getLabel(vo.getGender()));
        vo.setAdmitStatusText(AdmitStatusEnum.getLabel(vo.getAdmitStatus()));
        vo.setPreopCheckItemsText(OperationCheckItems.summaryText(vo.getPreopCheckItems()));
        // 核查项清单由 /checkItemList 单独给（弹框打开时取一次），不再逐行塞进列表/总表 VO：
        // 一页 200 行、或总表带 100 条待排期时，同一份二十来项的清单要重复两百遍，是响应体最大的单块冗余

        boolean pending = Objects.equals(OperationApplyStatusEnum.PENDING_SCHEDULE.getCode(), vo.getOperationStatus());
        boolean scheduled = Objects.equals(OperationApplyStatusEnum.SCHEDULED.getCode(), vo.getOperationStatus());
        boolean checked = Objects.equals(OperationApplyStatusEnum.PREOP_CHECKED.getCode(), vo.getOperationStatus());
        boolean finished = Objects.equals(OperationApplyStatusEnum.FINISHED.getCode(), vo.getOperationStatus());
        boolean cancelled = Objects.equals(OperationApplyStatusEnum.CANCELLED.getCode(), vo.getOperationStatus());

        vo.setCanEdit(pending);
        vo.setCanSchedule(pending || scheduled);
        vo.setCanPreopCheck(scheduled);
        vo.setCanFinish(checked);
        // 开台不改状态（只落实际开始时间），已写过开始时间的不能再开；与 start() 守卫同口径
        vo.setCanStart(checked && vo.getOperationStartTime() == null);
        vo.setCanCancel(pending || scheduled);
        Integer approval = vo.getApprovalStatus() == null ? OperationApprovalStatusEnum.PENDING.getCode() : vo.getApprovalStatus();
        Integer stage = vo.getScheduleStage() == null ? OperationScheduleStageEnum.UNSCHEDULED.getCode() : vo.getScheduleStage();
        boolean emergencyOp = Objects.equals(YesOrNoEnum.YES.getCode(), vo.getIsEmergency());
        // 未定版的占位单不能术前核对（占位会被超时释放，核对的是会消失的台）
        vo.setCanPreopCheck(scheduled && (Objects.equals(OperationScheduleStageEnum.CONFIRMED.getCode(), stage) || emergencyOp));
        vo.setApprovalStatusText(OperationApprovalStatusEnum.getLabel(approval));
        vo.setScheduleStageText(OperationScheduleStageEnum.getLabel(stage));
        boolean approvalOpen = (Objects.equals(OperationApprovalStatusEnum.PENDING.getCode(), approval)
                || Objects.equals(OperationApprovalStatusEnum.DEPT_APPROVED.getCode(), approval))
                && !finished && !cancelled;
        // 两级审批按岗位分闸：权限码只说明「能签哪一级」，谁批哪一步由阶段 + 手术级别定
        vo.setCanDeptApprove(approvalOpen
                && gate.deptApprover()
                && Objects.equals(OperationApprovalStatusEnum.PENDING.getCode(), approval)
                && gate.deptIds().contains(vo.getApplyDeptId()));
        // 医务科只在「四级 + 科主任已核准」这一格出现：一~三级科主任核准即终审，顺序不能倒
        vo.setCanMedicalApprove(approvalOpen
                && gate.medicalApprover()
                && isMedicalLevelRequired(vo.getOperationLevel())
                && Objects.equals(OperationApprovalStatusEnum.DEPT_APPROVED.getCode(), approval));
        vo.setCanConfirm(Objects.equals(OperationScheduleStageEnum.OCCUPIED.getCode(), stage) && scheduled);
        // 驳回的单不许再占台，按钮权限也要收口
        if (Objects.equals(OperationApprovalStatusEnum.REJECTED.getCode(), approval)) {
            vo.setCanSchedule(false);
        }
        if (vo.getOccupyExpireTime() != null) {
            vo.setOccupyRemainMinutes(Duration.between(TimeUtil.nowSeconds(), vo.getOccupyExpireTime()).toMinutes());
        }

        if (vo.getPlannedStartTime() != null && vo.getPlannedEndTime() != null) {
            vo.setPlannedTimeText(vo.getPlannedStartTime().format(DateFormats.DATETIME) + " ~ "
                    + vo.getPlannedEndTime().format(DateFormats.TIME_MINUTE));
        }
        if (vo.getOperationStartTime() != null && vo.getOperationEndTime() != null) {
            long minutes = Math.max(0, Duration.between(
                    vo.getOperationStartTime(), vo.getOperationEndTime()).toMinutes());
            vo.setDurationMinutes(minutes);
            vo.setDurationText(AnesthesiaCalcs.durationText(minutes));
        }
        vo.setWaitText(waitText(vo, pending, scheduled, checked));

        LocalDateTime now = TimeUtil.nowSeconds();
        boolean stalled = checked && vo.getPreopCheckTime() != null
                && now.isAfter(vo.getPreopCheckTime().plusHours(STALLED_HOURS));
        vo.setStalled(stalled);
        if (stalled) {
            vo.setStalledText("术前核对完成已超过 " + STALLED_HOURS + " 小时仍未登记手术完成");
        }
        if (finished && (vo.getOperationId() == null || vo.getRecordId() == null)) {
            // 链断了的假数据：状态"已完成"却没有首页明细/病历锚点。必须能看见，不允许静默。
            vo.setStalled(true);
            vo.setStalledText("已完成但回写链不完整（首页明细ID/病历ID 缺失），请核查");
        }
        if (cancelled) {
            vo.setWaitText(null);
        }
    }

    private String waitText(OperationApplyVO vo, boolean pending, boolean scheduled, boolean checked) {
        LocalDateTime now = TimeUtil.nowSeconds();
        if (pending && vo.getApplyTime() != null) {
            long m = Math.max(0, Duration.between(vo.getApplyTime(), now).toMinutes());
            return "申请后已等待 " + AnesthesiaCalcs.durationText(m) + " 未排台";
        }
        if (scheduled && vo.getPlannedStartTime() != null) {
            if (now.isBefore(vo.getPlannedStartTime())) {
                return "距计划开始 " + AnesthesiaCalcs.durationText(
                        Duration.between(now, vo.getPlannedStartTime()).toMinutes());
            }
            return "已过计划开始时间 " + AnesthesiaCalcs.durationText(
                    Duration.between(vo.getPlannedStartTime(), now).toMinutes());
        }
        if (checked && vo.getPreopCheckTime() != null) {
            return "核对完成已 " + AnesthesiaCalcs.durationText(
                    Duration.between(vo.getPreopCheckTime(), now).toMinutes()) + "，尚未结束";
        }
        return null;
    }

    private BizOperationApply mustGet(Long applyId) {
        BizOperationApply entity = bizOperationApplyMapper.selectById(applyId);
        if (entity == null) {
            throw new BusinessException("手术申请单不存在");
        }
        return entity;
    }

    /**
     * 科室名（取不到就返回原文案"未知科室(ID=x)"，绝不编一个科室名）
     */
    private String deptNameOf(Long deptId) {
        if (deptId == null) {
            return null;
        }
        String name = bizOperationApplyMapper.selectDeptName(deptId);
        return TextUtil.hasText(name) ? name : "未知科室(ID=" + deptId + ")";
    }

    private String wardNameOf(Long wardId) {
        if (wardId == null) {
            return null;
        }
        WardVO ward = inpatientFacadeService.getWard(wardId);
        return ward == null ? "未知病区(ID=" + wardId + ")" : ward.getWardName();
    }

    private String bedNoOf(Long bedId) {
        return inpatientFacadeService.getBedNo(bedId);
    }

    /**
     * 员工姓名（服务端查名，不信任前端传来的姓名 —— 姓名是可以随便伪造的字符串）
     */
    private String employeeNameOf(Long empId) {
        if (empId == null) {
            return null;
        }
        String name = bizOperationApplyMapper.selectEmployeeName(empId);
        return TextUtil.hasText(name) ? name : "未知员工(ID=" + empId + ")";
    }

    /**
     * 跨手术间人力冲突校验：同一人（主刀/助手/麻醉/巡回/洗手护士）目标时段已排在其他手术间则拒绝。
     *
     * <p>同手术间冲突拦得住"资源"，拦不住"人"——两台在不同手术间各自合法，
     * 但同一人同时跟两台是事故级错误（医生开两台、护士跟两台都不成立）。
     *
     * <p>两种情况分开说：区间重叠 = 分身两台，直接拒绝；只是间隔不足（端点相接及以上 gapMinutes 之内）
     * = 下台更衣转运来不及，同样拒绝但文案要点出「差多少分钟」，让排台人知道往后推多久能排上。
     * gapMinutes 传 0 时只拦重叠（急诊台走这条）。
     */
    private void assertNoPersonConflict(Long employeeId, String roleLabel, String empName,
                                        LocalDateTime start, LocalDateTime end, Long excludeId, int gapMinutes) {
        List<BizOperationApply> hits = bizOperationApplyMapper.selectPersonConflicts(employeeId,
                start.minusMinutes(gapMinutes), end.plusMinutes(gapMinutes), excludeId);
        if (hits.isEmpty()) {
            return;
        }
        BizOperationApply overlap = null;
        BizOperationApply nearest = null;
        long nearestGap = Long.MAX_VALUE;
        for (BizOperationApply hit : hits) {
            if (overlaps(hit, start, end)) {
                overlap = hit;
                break;
            }
            long gap = intervalGapMinutes(hit, start, end);
            if (gap < nearestGap) {
                nearestGap = gap;
                nearest = hit;
            }
        }
        if (overlap != null) {
            throw new BusinessException(roleLabel + " " + empName + " 在「" + overlap.getOperationRoom() + "」"
                    + overlap.getPlannedStartTime().format(DateFormats.TIME_MINUTE) + "~"
                    + overlap.getPlannedEndTime().format(DateFormats.TIME_MINUTE)
                    + " 已排 " + overlap.getApplyNo() + "（" + overlap.getPatientName() + " "
                    + overlap.getPlannedOperationName() + "，" + personRoleLabel(overlap, employeeId)
                    + "），同一时段不能分身两台，请先处理该台或改时段");
        }
        if (nearest == null || gapMinutes <= 0) {
            return;
        }
        throw new BusinessException(roleLabel + " " + empName + " 在「" + nearest.getOperationRoom() + "」"
                + nearest.getPlannedStartTime().format(DateFormats.TIME_MINUTE) + "~"
                + nearest.getPlannedEndTime().format(DateFormats.TIME_MINUTE)
                + " 已排 " + nearest.getApplyNo() + "（" + nearest.getPatientName() + " "
                + nearest.getPlannedOperationName() + "），与本台仅隔 " + nearestGap
                + " 分钟，接台至少需 " + gapMinutes + " 分钟下台更衣转运，请顺延时段");
    }

    /** 两个计划时段是否真重叠（端点相接不算重叠）。 */
    private static boolean overlaps(BizOperationApply row, LocalDateTime start, LocalDateTime end) {
        return row.getPlannedStartTime().isBefore(end) && row.getPlannedEndTime().isAfter(start);
    }

    /**
     * 取分钟级系统参数（排台最小间隔）；未配置、非数字、负数一律按兜底值。
     *
     * <p>0 是合法值（等于只拦重叠，给院区自己关掉间隔校验留口子），所以只有负数和脏值才回落。
     */
    private int configMinutes(String configKey, int fallback) {
        String raw = systemFacadeService.findConfigValue(configKey);
        if (!TextUtil.hasText(raw)) {
            return fallback;
        }
        try {
            int minutes = Integer.parseInt(raw.trim());
            if (minutes >= 0) {
                return minutes;
            }
            log.warn("系统参数 {} = {} 为负数，按兜底值 {} 分钟", configKey, raw, fallback);
        } catch (NumberFormatException e) {
            log.warn("系统参数 {} = {} 不是数字，按兜底值 {} 分钟", configKey, raw, fallback);
        }
        return fallback;
    }

    /**
     * 两个计划时段之间的空档分钟数；重叠返回 0。
     *
     * <p>只用于文案，不参与判定——判定看的是外扩后的查询窗口。
     */
    private static long intervalGapMinutes(BizOperationApply row, LocalDateTime start, LocalDateTime end) {
        if (overlaps(row, start, end)) {
            return 0L;
        }
        if (!row.getPlannedEndTime().isAfter(start)) {
            return Math.max(0L, Duration.between(row.getPlannedEndTime(), start).toMinutes());
        }
        return Math.max(0L, Duration.between(end, row.getPlannedStartTime()).toMinutes());
    }

    /**
     * 命中冲突台里，employeeId 是以什么身份被占用的（按五列逐一比对，主刀优先于麻醉优先于巡回优先于洗手优先于助手）。
     */
    private String personRoleLabel(BizOperationApply row, Long employeeId) {
        if (row.getSurgeonId() != null && row.getSurgeonId().equals(employeeId)) {
            return "主刀";
        }
        if (row.getAnesthetistId() != null && row.getAnesthetistId().equals(employeeId)) {
            return "麻醉";
        }
        if (row.getCirculatingNurseId() != null && row.getCirculatingNurseId().equals(employeeId)) {
            return "巡回护士";
        }
        if (row.getScrubNurseId() != null && row.getScrubNurseId().equals(employeeId)) {
            return "洗手护士";
        }
        String assistantIds = row.getAssistantIds();
        if (TextUtil.hasText(assistantIds)) {
            for (String id : assistantIds.split(",")) {
                if (String.valueOf(employeeId).equals(id.trim())) {
                    return "助手";
                }
            }
        }
        return "跟台人员";
    }

    private String nextApplyNo() {
        return redisSequenceService.generateOperationApplyNo();
    }

    /**
     * 目录定级结果：级别与名称都以目录为准。
     */
    private record CatalogResolved(Integer level, String name) {
    }

    /**
     * 开单时按手术分级管理目录核对术式。
     *
     * <p>规则（《医疗机构手术分级管理办法》第十三条 + 本院目录口径）：
     * <ol>
     *   <li>填了术式编码：编码必须在目录里且启用，否则拒单——编码随便填等于闸门判不出级别；</li>
     *   <li>申请科室必须在术式的「可开展科室」范围内，否则拒（本科室未备案该术式）；</li>
     *   <li>级别与名称一律取目录值，传入不一致只记 WARN（级别错填会把四级台降成二级，绕过审批层级）；</li>
     *   <li>没填编码：不动它，按传入级别走。这类老单据会在排台时被三、四级逐项授权闸门拦下，
     *       逼着回填编码——而不是在这里直接把历史口径打死。</li>
     * </ol>
     *
     * @return 目录定级结果；未填编码时返回 null（表示沿用传入值）
     */
    private CatalogResolved resolveCatalog(OperationApplyUpsertDTO dto, BizOperationApply entity) {
        String code = TextUtil.trimToNull(dto.getPlannedOperationCode());
        if (code == null) {
            return null;
        }
        Integer level = operationCatalogFacadeService.levelOf(code);
        if (level == null) {
            throw new BusinessException("术式编码 " + code + " 不在手术分级管理目录内（或已停用），不能开单："
                    + "请先由医务科在「手术分级目录」登记该术式，再开手术申请");
        }
        String catalogName = operationCatalogFacadeService.nameOf(code);
        if (catalogName != null && TextUtil.hasText(dto.getPlannedOperationName())
                && !catalogName.equals(dto.getPlannedOperationName().trim())) {
            log.warn("术式名称与目录不一致，按目录回填：code={} 传入={} 目录={}",
                    code, dto.getPlannedOperationName(), catalogName);
        }
        if (dto.getOperationLevel() != null && !Objects.equals(dto.getOperationLevel(), level)) {
            log.warn("申请单级别与目录不一致，按目录定级：code={} 传入={} 目录={}",
                    code, dto.getOperationLevel(), level);
        }
        if (!operationCatalogFacadeService.deptAllowed(code, entity.getApplyDeptId())) {
            throw new BusinessException("「" + textOr(catalogName, code) + "」（" + code + "）未在"
                    + textOr(entity.getApplyDeptName(), "本科室")
                    + "备案，不能由该科室开单（手术分级管理目录里可开展科室不含本科室，需医务科先备案）");
        }
        return new CatalogResolved(level, catalogName);
    }

    /**
     * 技术授权准入闸：择期拒单，急诊由授权服务写越权登记后放行（同一事务，越权登记与手术单同生共死）。
     *
     * <p>拒单信息一定带上「谁是这个角色、要求几级」，否则收费台/手术室只能反查是谁被谁拦了。
     */
    private void gateTechAuth(Long employeeId, int authCategory, Integer requiredLevel,
                              BizOperationApply entity, String roleName, String personName) {
        TechAuthGateDTO gate = new TechAuthGateDTO();
        gate.setEmployeeId(employeeId);
        gate.setAuthCategory(authCategory);
        gate.setRequiredLevel(requiredLevel);
        gate.setItemCode(entity.getPlannedOperationCode());
        gate.setEmergency(Objects.equals(1, entity.getIsEmergency()));
        gate.setSourceType(TechOverrideSourceEnum.OPERATION_APPLY.getCode());
        gate.setSourceId(entity.getId());
        gate.setSourceNo(entity.getApplyNo());
        gate.setReason(roleName + "「" + textOr(personName, "未指名") + "」在急诊手术 " + entity.getApplyNo()
                + "（" + entity.getPlannedOperationName() + "）上越权，该手术要求 " + requiredLevel + " 级授权");
        try {
            employeeTechAuthService.gate(gate);
        } catch (BusinessException e) {
            throw new BusinessException(roleName + "（" + textOr(personName, "未指名") + "）" + e.getMessage());
        }
    }

    /**
     * 留痕一律用**员工ID**（不是用户的ID），与医嘱/站内信同一口径
     */
    private record Parsed(String from, String to) {
    }
}