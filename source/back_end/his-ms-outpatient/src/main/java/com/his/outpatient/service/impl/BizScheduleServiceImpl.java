package com.his.outpatient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.*;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.outpatient.dto.NurseScheduleDTO;
import com.his.outpatient.dto.NurseScheduleFileRejectDTO;
import com.his.outpatient.dto.StaffPlanRuleUpsertDTO;
import com.his.outpatient.dto.StaffScheduleUpsertDTO;
import com.his.outpatient.entity.BizNurseScheduleFiling;
import com.his.outpatient.entity.BizSchedule;
import com.his.outpatient.entity.BizStaffPlanRule;
import com.his.outpatient.mapper.BizNurseScheduleFilingMapper;
import com.his.outpatient.mapper.BizScheduleMapper;
import com.his.outpatient.service.BizScheduleService;
import com.his.outpatient.service.NurseScheduleLogService;
import com.his.outpatient.service.StaffPlanRuleService;
import com.his.outpatient.service.StaffScheduleService;
import com.his.outpatient.vo.DeptNurseCountVO;
import com.his.outpatient.vo.EmployeeWorkMinutesVO;
import com.his.outpatient.vo.NurseScheduleVO;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.DeptBriefVO;
import com.his.spi.service.DeptScopeService;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.function.Predicate;

/**
 * 病区护理排班服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BizScheduleServiceImpl extends ServiceImpl<BizScheduleMapper, BizSchedule> implements BizScheduleService {
    private static final int REMARK_MAX = 500;
    private static final int NURSE_LIMIT = 500;
    /**
     * 夜班口径：开始时刻早于 08:00（后夜班）或不早于 16:00（前夜班/大夜）
     */
    private static final String NIGHT_LATEST_MORNING = "08:00";
    private static final String NIGHT_FROM_AFTERNOON = "16:00";
    /**
     * 病区级规则行的
     */
    private static final long WARD_LEVEL_SHIFT = 0L;
    /**
     * 全局豁免审核角色：系统管理员
     */
    private static final String ROLE_ADMIN = "10012";
    /**
     * 排班管理码：持有它才按科室范围看全量台账；只持 nursing:schedule:self 的岗位只能看本人
     */
    private static final String PERM_SCHEDULE_LIST = "nursing:schedule:list";
    /**
     * 沿科室树上溯找审核节点的最大层数（科室树实际深度远小于此，只作失控保险）
     */
    private static final int DEPT_CHAIN_MAX = 32;
    /**
     * 备案退回原因列宽
     */
    private static final int OPINION_MAX = 200;
    private final DeptScopeService deptScopeService;
    private final StaffScheduleService staffScheduleService;
    private final StaffPlanRuleService staffPlanRuleService;
    private final BizScheduleMapper bizScheduleMapper;
    private final NurseScheduleLogService nurseScheduleLogService;
    /**
     * 周备案台账：审核发布生成待备案、护理部备案/退回回写
     */
    private final BizNurseScheduleFilingMapper bizNurseScheduleFilingMapper;
    /**
     * 科室主档：取护理片区（大科）节点配置的护理排班审核人
     */
    private final SystemFacadeService systemFacadeService;

    /**
     * 这个护理单元在出勤底座里落的排班单元类型：病区→2，门诊科室→1
     */
    private static Integer coreOrgTypeOf(NurseScheduleVO.Ward ward) {
        return unitTypeOf(ward) == NurseScheduleUnitTypeEnum.CLINIC.getCode()
                ? OrgUnitTypeEnum.DEPT.getCode() : OrgUnitTypeEnum.WARD.getCode();
    }

    private static int unitTypeOf(NurseScheduleVO.Ward ward) {
        return ward.getUnitType() == null || ward.getUnitType() == 0
                ? NurseScheduleUnitTypeEnum.WARD.getCode() : ward.getUnitType();
    }

    // 周矩阵 / 台账

    private static boolean isNightShift(String startTime) {
        if (startTime == null || startTime.length() < 5) {
            return false;
        }
        return startTime.compareTo(NIGHT_LATEST_MORNING) < 0 || startTime.compareTo(NIGHT_FROM_AFTERNOON) >= 0;
    }

    /**
     * 周一为周首：排班周、周工时上限都按它算（不按周日起始的美式口径）
     */
    private static LocalDate mondayOf(LocalDate date) {
        return date.minusDays(date.getDayOfWeek().getValue() - 1L);
    }

    /**
     * 日期字符串（yyyy-MM-dd）在该周里的第几天：1-周一 ... 7-周日
     */
    private static int weekdayOf(String scheduleDate) {
        return LocalDate.parse(scheduleDate).getDayOfWeek().getValue();
    }

    private static BigDecimal hours(Integer minutes) {
        return BigDecimal.valueOf(minutes == null ? 0 : minutes)
                .divide(BigDecimal.valueOf(60), 1, RoundingMode.HALF_UP);
    }

    private static YearMonth parseMonth(String month) {
        if (month == null || month.trim().isEmpty()) {
            return YearMonth.now();
        }
        try {
            return YearMonth.parse(month.trim());
        } catch (DateTimeParseException e) {
            throw new BusinessException("月份格式必须为 yyyy-MM");
        }
    }

    // 规则校验 / 工时
    private static void zeroFill(NurseScheduleVO.Workload w) {
        w.setWorkDays(nvlInt(w.getWorkDays()));
        w.setRestDays(nvlInt(w.getRestDays()));
        w.setLeaveDays(nvlInt(w.getLeaveDays()));
        w.setTrainingDays(nvlInt(w.getTrainingDays()));
        w.setSuspendedDays(nvlInt(w.getSuspendedDays()));
        w.setNightDays(nvlInt(w.getNightDays()));
        w.setWorkMinutes(nvlInt(w.getWorkMinutes()));
        if (w.getWorkHours() == null) {
            w.setWorkHours(BigDecimal.ZERO);
        }
    }

    private static int countLevel(List<NurseScheduleVO.Warning> warnings, int level) {
        return (int) warnings.stream().filter(w -> w.getLevel() != null && w.getLevel() == level).count();
    }

    // 人力配置标准

    private static int nvlInt(Integer value) {
        return value == null ? 0 : value;
    }

    /**
     * 格子新旧值快照文本：出勤状态 + 班次（如「上班/白班」「休息」）
     */
    private static String cellSnapshot(StaffDutyStatusEnum status, String shiftName) {
        StringBuilder sb = new StringBuilder(status == null ? "未知" : status.getLabel());
        if (shiftName != null && !shiftName.isBlank()) {
            sb.append("/").append(shiftName);
        }
        return sb.toString();
    }

    @Override
    public List<DeptNurseCountVO> unitNurseCounts() {
        return bizScheduleMapper.selectDeptNurseCounts(scopedDeptIds(null));
    }

    @Override
    public List<NurseScheduleVO.Nurse> nurseSelectList(Integer unitType, Long unitId, String keyword) {
        NurseScheduleVO.Ward ward = requireUnit(unitType, unitId);
        return bizScheduleMapper.selectNurses(ward.getDeptId(), TextUtil.trimToNull(keyword), NURSE_LIMIT, null);
    }

    @Override
    public List<NurseScheduleVO.ShiftOption> nursingShiftOptions() {
        List<NurseScheduleVO.ShiftOption> shifts = bizScheduleMapper.selectNursingShifts();
        shifts.forEach(s -> s.setNight(isNightShift(s.getStartTime())));
        return shifts;
    }

    @Override
    public NurseScheduleVO.Matrix weekMatrix(NurseScheduleDTO.MatrixQuery query) {
        NurseScheduleVO.Ward ward = requireUnit(query.getUnitType(), query.getWardId());
        LocalDate start = mondayOf(query.getWeekStart() == null ? LocalDate.now() : query.getWeekStart());
        LocalDate end = start.plusDays(6);

        // 行轴按「本周起始日的岗位归属」取人：月中转科不会让整周名单在中途对不上
        List<NurseScheduleVO.Nurse> nurses = bizScheduleMapper.selectNurses(ward.getDeptId(), null, NURSE_LIMIT, start);
        List<NurseScheduleVO.Cell> cells = selectCells(ward, start, end);
        cells.forEach(c -> {
            c.setScheduleStatusText(StaffDutyStatusEnum.getLabel(c.getScheduleStatus()));
            c.setPublishStatusText(PublishStatusEnum.getLabel(c.getPublishStatus()));
        });
        List<NurseScheduleVO.ShiftOption> shifts = bizScheduleMapper.selectNursingShifts();
        shifts.forEach(s -> s.setNight(isNightShift(s.getStartTime())));

        NurseScheduleVO.Matrix matrix = new NurseScheduleVO.Matrix();
        matrix.setWardId(ward.getWardId());
        matrix.setWardName(ward.getWardName());
        matrix.setDeptId(ward.getDeptId());
        matrix.setDeptName(ward.getDeptName());
        matrix.setWeekStart(start.toString());
        matrix.setWeekEnd(end.toString());
        List<String> days = new ArrayList<>(7);
        for (int i = 0; i < 7; i++) {
            days.add(start.plusDays(i).toString());
        }
        matrix.setDays(days);
        matrix.setNurses(nurses);
        matrix.setShifts(shifts);
        matrix.setCells(cells);
        matrix.setStaffing(buildStaffing(ward, start, end, cells));
        matrix.setWarnings(buildWarnings(ward, start, end, nurses, cells));
        matrix.setPublishSummary(buildPublishSummary(cells));
        BizNurseScheduleFiling filing = selectFiling(unitTypeOf(ward), ward.getWardId(), start);
        if (filing != null) {
            matrix.setFilingStatus(filing.getFilingStatus());
            matrix.setFilingStatusText(NurseScheduleFilingStatusEnum.getLabel(filing.getFilingStatus()));
        }
        return matrix;
    }

    @Override
    public PageResult<NurseScheduleVO.Row> listPage(NurseScheduleDTO.PageQuery query) {
        IPage<NurseScheduleVO.Row> page = new Page<>(query.getPageNum(), query.getPageSize());
        // 「我的排班」与「排班台账」共用本查询：
        // ① selfOnly=true（「我的排班」页固定传）：强制只看本人，科室范围整体让位——
        //    兼着护士长的护士权限并集里带 nursing:schedule:list，不能因此把病区 8 个人的周表铺满；
        // ② 只持 nursing:schedule:self 的岗位（护士本人）同样强制本人，传 employeeId 无效
        //   （跨科室支援当天的班次也要看得见）；
        // ③ 持管理码（护士长/护理部/排班员/管理员）且未传 selfOnly 的，照旧按科室范围取全量。
        boolean managerScope = hasPerm(PERM_SCHEDULE_LIST) && !Boolean.TRUE.equals(query.getSelfOnly());
        Long employeeId = null;
        Long deptId = null;
        List<Long> deptIds = null;
        if (managerScope) {
            deptId = deptScopeService.resolveDeptId(query.getDeptId());
            deptIds = scopedDeptIds(query.getDeptId());
        } else {
            employeeId = requireCurrentUser().getEmployeeId();
            if (employeeId == null) {
                throw new BusinessException("当前账号未绑定员工档案，无法查看本人排班");
            }
        }
        List<NurseScheduleVO.Row> records = bizScheduleMapper.selectSchedulePage(page, TextUtil.trimToNull(query.getKeyword()),
                employeeId, query.getWardId(), deptId, query.getScheduleStatus(), query.getStartDate(), query.getEndDate(), deptIds);
        for (NurseScheduleVO.Row row : records) {
            row.setScheduleStatusText(StaffDutyStatusEnum.getLabel(row.getScheduleStatus()));
            row.setPublishStatusText(PublishStatusEnum.getLabel(row.getPublishStatus()));
        }
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public NurseScheduleVO.SaveResult upsert(NurseScheduleDTO.CellUpsert dto) {
        NurseScheduleVO.Ward ward = requireUnit(dto.getUnitType(), dto.getWardId());
        StaffDutyStatusEnum status = StaffDutyStatusEnum.fromCode(dto.getScheduleStatus());
        if (status == null) {
            throw new BusinessException("排班状态取值不合法");
        }
        NurseScheduleVO.Nurse nurse = bizScheduleMapper.selectNurse(dto.getEmployeeId());
        if (nurse == null) {
            throw new BusinessException("该员工不在在册护理名单里（需为在职的护士/护师/护工，"
                    + "且岗位类别是「护理」或「护工护理辅助」，工号可在员工档案核对）");
        }
        if (bizScheduleMapper.countEmployeeInDeptAt(nurse.getEmployeeId(), ward.getDeptId(), dto.getScheduleDate()) == 0) {
            throw new BusinessException("护士「" + nurse.getNurseName() + "」在 " + dto.getScheduleDate()
                    + " 不属于「" + ward.getWardName() + "」——跨单元支援请先在员工档案把岗位改到本病区（可填未来生效日期），"
                    + "临时支援请先登记借调单");
        }

        NurseScheduleVO.ShiftOption shift = null;
        if (status == StaffDutyStatusEnum.WORK) {
            if (dto.getShiftId() == null) {
                throw new BusinessException("排「上班」必须选班次：不然这一天既没有时段也没有工时，月度统计无从算起");
            }
            shift = bizScheduleMapper.selectNursingShift(dto.getShiftId());
            if (shift == null) {
                throw new BusinessException("所选班次不存在、已停用或不是病区护理班次（护理班次在班次字典里按「病区护理」册维护）");
            }
        }

        LocalDate date = dto.getScheduleDate();
        String remark = TextUtil.cut(TextUtil.trimToNull(dto.getRemark()), REMARK_MAX);
        NurseScheduleVO.Cell exist = bizScheduleMapper.selectUnitCell(
                dto.getEmployeeId(), date, coreOrgTypeOf(ward), ward.getWardId());
        BizSchedule fact = syncDayAttendance(ward, nurse.getEmployeeId(), date, status,
                shift == null ? null : shift.getShiftId(), remark, StaffScheduleSourceEnum.MANUAL,
                exist == null ? null : exist.getId());

        // 留痕：新增记 CREATE，改格记 UPDATE（带新旧班次/状态快照）
        BizSchedule snap = new BizSchedule();
        snap.setScheduleDate(date);
        snap.setOrgName(ward.getWardName());
        snap.setDeptName(nurse.getDeptName());
        snap.setEmployeeName(nurse.getNurseName());
        String toSnap = cellSnapshot(status, shift == null ? null : shift.getShiftName());
        String fromSnap = exist == null ? null
                : cellSnapshot(StaffDutyStatusEnum.fromCode(exist.getScheduleStatus()), exist.getShiftName());
        nurseScheduleLogService.record(fact.getId(),
                exist == null ? NurseScheduleChangeTypeEnum.CREATE : NurseScheduleChangeTypeEnum.UPDATE,
                null, null, snap, fromSnap, toSnap);

        LocalDate weekStart = mondayOf(date);
        BigDecimal weekHours = hours(bizScheduleMapper.selectWorkMinutes(nurse.getEmployeeId(), weekStart, weekStart.plusDays(6)));
        NurseScheduleVO.SaveResult result = new NurseScheduleVO.SaveResult();
        result.setId(fact.getId());
        result.setScheduleDate(date.toString());
        result.setShiftName(shift == null ? null : shift.getShiftName());
        result.setScheduleStatus(status.getCode());
        result.setWeekHours(weekHours);
        List<NurseScheduleVO.Warning> all = warningsOf(ward, weekStart, weekStart.plusDays(6));
        List<NurseScheduleVO.Warning> related = new ArrayList<>();
        for (NurseScheduleVO.Warning w : all) {
            if (Objects.equals(w.getEmployeeId(), nurse.getEmployeeId())
                    || date.toString().equals(w.getScheduleDate())) {
                related.add(w);
            }
        }
        result.setWarnings(related);
        return result;
    }

    // ===== G-15 发布态流转（提交→审核→发布 / 调班 / 撤回）=====

    @Override
    @Transactional(rollbackFor = Exception.class)
    public NurseScheduleVO.DeleteResult deleteById(Long id) {
        if (id == null) {
            throw new BusinessException("缺少排班行ID");
        }
        // 格子就是底座那行事实：逻辑删的行 getById 查不出来，天然挡住重复删除
        BizSchedule row = staffScheduleService.getById(id);
        if (row == null) {
            throw new BusinessException("排班行不存在或已删除");
        }
        if (!deptScopeService.canAccessDept(row.getDeptId())) {
            throw new BusinessException("无权删除该病区的排班（不在当前岗位的数据范围内）");
        }
        // 删格留痕必须在物理清事实前落：row 快照此时还完整，清完旧班次/状态就取不到了
        nurseScheduleLogService.record(id, NurseScheduleChangeTypeEnum.DELETE, null, null, row,
                StaffDutyStatusEnum.getLabel(row.getDutyStatus()), "（已删除）");
        // 格子删掉 = 这个人这天在这个单元没班了：按单元清事实（多班次日一并收掉）
        staffScheduleService.purgeDayAttendance(row.getOrgType(), row.getOrgId(), row.getEmployeeId(), row.getScheduleDate());
        NurseScheduleVO.DeleteResult result = new NurseScheduleVO.DeleteResult();
        result.setId(id);
        result.setNurseName(row.getEmployeeName());
        result.setScheduleDate(row.getScheduleDate() == null ? null : row.getScheduleDate().toString());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id) {
        BizSchedule row = requireScheduleRow(id);
        if (!PublishStatusEnum.DRAFT.getCode().equals(row.getPublishStatus())) {
            throw new BusinessException("只有草稿状态的排班可以提交审核");
        }
        String from = PublishStatusEnum.getLabel(row.getPublishStatus());
        updatePublishStatus(id, PublishStatusEnum.PENDING.getCode());
        nurseScheduleLogService.record(id, NurseScheduleChangeTypeEnum.SUBMIT, null, null, row,
                from, PublishStatusEnum.getLabel(PublishStatusEnum.PENDING.getCode()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void auditPublish(Long id) {
        BizSchedule row = requireScheduleRow(id);
        if (!PublishStatusEnum.PENDING.getCode().equals(row.getPublishStatus())) {
            throw new BusinessException("只有待审核状态的排班可以审核发布");
        }
        assertNursingAuditor(row.getDeptId());
        assertNotSelfAudit(resolveRowSubmitter(row));
        String from = PublishStatusEnum.getLabel(row.getPublishStatus());
        updatePublishStatus(id, PublishStatusEnum.PUBLISHED.getCode());
        nurseScheduleLogService.record(id, NurseScheduleChangeTypeEnum.PUBLISH, null, null, row,
                from, PublishStatusEnum.getLabel(PublishStatusEnum.PUBLISHED.getCode()));
        markWeekFilingPending(nurseUnitTypeOf(row.getOrgType()), row.getOrgId(), row.getOrgName(),
                row.getDeptId(), row.getDeptName(), mondayOf(row.getScheduleDate()));
    }

    /**
     * 片区审核闸：从科室沿科室树逐级上溯（含起点），第一个配了审核人的节点即所属护理片区，
     * 当前登录人必须是该节点配置的审核人；系统管理员全局豁免。
     */
    private void assertNursingAuditor(Long deptId) {
        CurrentUser user = requireCurrentUser();
        if (ROLE_ADMIN.equals(user.getCurrentRole())) {
            return;
        }
        Long auditorId = resolveNursingAuditorId(deptId);
        if (auditorId == null) {
            throw new BusinessException("本科室未配置护理排班审核人，请在科室主档的护理片区节点指定");
        }
        if (!auditorId.equals(user.getEmployeeId())) {
            throw new BusinessException("您不是本科室所属护理片区指定的排班审核人，无权审核发布");
        }
    }

    /**
     * 自审闸：排班的编制提交人不能自己审核发布；
     * 定位不到编制人（历史数据无留痕）时放行，系统管理员豁免。
     */
    private void assertNotSelfAudit(Long submitterId) {
        if (submitterId == null) {
            return;
        }
        CurrentUser user = requireCurrentUser();
        if (ROLE_ADMIN.equals(user.getCurrentRole())) {
            return;
        }
        if (submitterId.equals(user.getEmployeeId())) {
            throw new BusinessException("本科室排班须由他人审核，不能自审自排");
        }
    }

    /**
     * 单行编制提交人：优先取该行最近一次提交留痕的操作人，
     * 查不到留痕再退到行创建人/更新人（老数据没走过留痕链也有个可对的人）。
     */
    private Long resolveRowSubmitter(BizSchedule row) {
        Long submitter = nurseScheduleLogService.latestSubmitterId(row.getId(), row.getOrgName());
        if (submitter != null) {
            return submitter;
        }
        return row.getCreateById() == null ? row.getUpdateById() : row.getCreateById();
    }

    /**
     * 整周编制提交人：整周提交留痕没有单行可挂，按单元名快照找最近一次整周提交的操作人；
     * 找不到再取本周任一待审核行的创建人/更新人兜底。
     */
    private Long resolveWeekSubmitter(NurseScheduleVO.Ward ward, LocalDate start, LocalDate end) {
        Long submitter = nurseScheduleLogService.latestSubmitterId(null, ward.getWardName());
        if (submitter != null) {
            return submitter;
        }
        BizSchedule sample = getOne(new LambdaQueryWrapper<BizSchedule>()
                .eq(BizSchedule::getOrgType, coreOrgTypeOf(ward))
                .eq(BizSchedule::getOrgId, ward.getWardId())
                .in(BizSchedule::getStaffType, StaffTypeEnum.NURSE.getCode(), StaffTypeEnum.NURSING_ASSISTANT.getCode())
                .eq(BizSchedule::getPublishStatus, PublishStatusEnum.PENDING.getCode())
                .between(BizSchedule::getScheduleDate, start, end)
                .orderByAsc(BizSchedule::getId)
                .last("LIMIT 1"), false);
        if (sample == null) {
            return null;
        }
        return sample.getCreateById() == null ? sample.getUpdateById() : sample.getCreateById();
    }

    /**
     * 沿上级链找护理排班审核人：从本级科室起（含本级）逐级向上，第一个配置了审核人的节点获胜；
     * parent_id=0 为机构根，visited 集合防配置成环。
     */
    private Long resolveNursingAuditorId(Long deptId) {
        Set<Long> visited = new HashSet<>();
        Long current = deptId;
        for (int depth = 0; depth < DEPT_CHAIN_MAX && current != null && current != 0L && visited.add(current); depth++) {
            DeptBriefVO dept = systemFacadeService.findDepartment(current);
            if (dept == null) {
                return null;
            }
            if (dept.getNursingAuditorId() != null) {
                return dept.getNursingAuditorId();
            }
            current = dept.getParentId();
        }
        return null;
    }

    /**
     * 当前登录人（审核闸/自审闸/备案经办人快照都依赖它）
     */
    private CurrentUser requireCurrentUser() {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException("未登录或登录已过期，请重新登录");
        }
        return user;
    }

    /**
     * 当前请求是否持有某权限码：与 {@code @PreAuthorize} 同源（currentRole 收敛后的集合），
     * 取不到身份或权限集时返回 false（fail-closed，落到「只看本人」分支）
     */
    private boolean hasPerm(String code) {
        CurrentUser user = UserUtils.getCurrentUser();
        return user != null && user.getPermissions() != null && user.getPermissions().contains(code);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recall(Long id) {
        BizSchedule row = requireScheduleRow(id);
        String from = PublishStatusEnum.getLabel(row.getPublishStatus());
        // 任意态可撤回回草稿：撤回后不计在岗（在岗聚合只统计 publish_status IN (2,4)）
        updatePublishStatus(id, PublishStatusEnum.DRAFT.getCode());
        nurseScheduleLogService.record(id, NurseScheduleChangeTypeEnum.RECALL, null, null, row,
                from, PublishStatusEnum.getLabel(PublishStatusEnum.DRAFT.getCode()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adjustStart(Long id) {
        BizSchedule row = requireScheduleRow(id);
        if (!PublishStatusEnum.isEffective(row.getPublishStatus())) {
            throw new BusinessException("只有已发布/已变更的排班可以进入调班");
        }
        String from = PublishStatusEnum.getLabel(row.getPublishStatus());
        updatePublishStatus(id, PublishStatusEnum.ADJUSTING.getCode());
        nurseScheduleLogService.record(id, NurseScheduleChangeTypeEnum.ADJUST, null, null, row,
                from, PublishStatusEnum.getLabel(PublishStatusEnum.ADJUSTING.getCode()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int submitWeek(NurseScheduleDTO.MatrixQuery query) {
        NurseScheduleVO.Ward ward = requireUnit(query.getUnitType(), query.getWardId());
        LocalDate start = mondayOf(query.getWeekStart() == null ? LocalDate.now() : query.getWeekStart());
        LocalDate end = start.plusDays(6);
        int moved = bizScheduleMapper.updateWeekPublishStatus(coreOrgTypeOf(ward), ward.getWardId(),
                start, end, PublishStatusEnum.DRAFT.getCode(), PublishStatusEnum.PENDING.getCode());
        if (moved == 0) {
            throw new BusinessException("本周没有待提交的草稿排班（已发布/待审核的不会重复提交）");
        }
        nurseScheduleLogService.record(null, NurseScheduleChangeTypeEnum.SUBMIT_WEEK, moved, null,
                weekSnapshot(ward), "草稿", "待审核");
        return moved;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int auditWeek(NurseScheduleDTO.MatrixQuery query) {
        NurseScheduleVO.Ward ward = requireUnit(query.getUnitType(), query.getWardId());
        assertNursingAuditor(ward.getDeptId());
        LocalDate start = mondayOf(query.getWeekStart() == null ? LocalDate.now() : query.getWeekStart());
        LocalDate end = start.plusDays(6);
        assertNotSelfAudit(resolveWeekSubmitter(ward, start, end));
        int moved = bizScheduleMapper.updateWeekPublishStatus(coreOrgTypeOf(ward), ward.getWardId(),
                start, end, PublishStatusEnum.PENDING.getCode(), PublishStatusEnum.PUBLISHED.getCode());
        if (moved == 0) {
            throw new BusinessException("本周没有待审核的排班（草稿需先提交，已发布的不会重复发布）");
        }
        nurseScheduleLogService.record(null, NurseScheduleChangeTypeEnum.PUBLISH_WEEK, moved, null,
                weekSnapshot(ward), "待审核", "已发布");
        markWeekFilingPending(unitTypeOf(ward), ward.getWardId(), ward.getWardName(),
                ward.getDeptId(), ward.getDeptName(), start);
        return moved;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void fileWeek(NurseScheduleDTO.MatrixQuery query) {
        NurseScheduleVO.Ward ward = requireUnit(query.getUnitType(), query.getWardId());
        LocalDate start = mondayOf(query.getWeekStart() == null ? LocalDate.now() : query.getWeekStart());
        CurrentUser user = requireCurrentUser();

        BizNurseScheduleFiling filing = selectFiling(unitTypeOf(ward), ward.getWardId(), start);
        if (filing == null) {
            throw new BusinessException("本周还没有备案记录，须先由片区科护士长审核发布");
        }
        if (NurseScheduleFilingStatusEnum.REJECTED.getCode().equals(filing.getFilingStatus())) {
            throw new BusinessException("本周备案已被退回，护理单元重新排班发布后再来备案");
        }
        if (NurseScheduleFilingStatusEnum.FILED.getCode().equals(filing.getFilingStatus())) {
            throw new BusinessException("本周已备案，无需重复操作");
        }

        // 乐观闸「仍为待备案」防两个护理部经办同时点备案；带实体走 update 才触发审计字段回填
        BizNurseScheduleFiling update = new BizNurseScheduleFiling();
        update.setFilingStatus(NurseScheduleFilingStatusEnum.FILED.getCode());
        update.setFilerId(user.getEmployeeId());
        update.setFilerName(user.getRealName());
        update.setFilingTime(LocalDateTime.now());
        int rows = bizNurseScheduleFilingMapper.update(update, new LambdaUpdateWrapper<BizNurseScheduleFiling>()
                .eq(BizNurseScheduleFiling::getId, filing.getId())
                .eq(BizNurseScheduleFiling::getFilingStatus, NurseScheduleFilingStatusEnum.PENDING.getCode()));
        if (rows == 0) {
            throw new BusinessException("本周备案状态已变化，请刷新后重试");
        }
        nurseScheduleLogService.record(null, NurseScheduleChangeTypeEnum.FILING, 1, null,
                weekSnapshot(ward), NurseScheduleFilingStatusEnum.getLabel(filing.getFilingStatus()),
                NurseScheduleFilingStatusEnum.getLabel(NurseScheduleFilingStatusEnum.FILED.getCode()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int fileRejectWeek(NurseScheduleFileRejectDTO dto) {
        NurseScheduleVO.Ward ward = requireUnit(dto.getUnitType(), dto.getWardId());
        LocalDate start = mondayOf(dto.getWeekStart() == null ? LocalDate.now() : dto.getWeekStart());
        LocalDate end = start.plusDays(6);

        BizNurseScheduleFiling filing = selectFiling(unitTypeOf(ward), ward.getWardId(), start);
        if (filing == null) {
            throw new BusinessException("本周还没有备案记录，须先由片区科护士长审核发布");
        }
        if (NurseScheduleFilingStatusEnum.REJECTED.getCode().equals(filing.getFilingStatus())) {
            throw new BusinessException("本周已被退回，无需重复操作（重排发布后会自动回到待备案）");
        }
        String opinion = TextUtil.cut(TextUtil.trimToNull(dto.getOpinion()), OPINION_MAX);

        // 退回清掉备案经办：台账上「已退回」不该再挂着一次没做成的备案签名
        BizNurseScheduleFiling update = new BizNurseScheduleFiling();
        update.setFilingStatus(NurseScheduleFilingStatusEnum.REJECTED.getCode());
        update.setOpinion(opinion);
        int rows = bizNurseScheduleFilingMapper.update(update, new LambdaUpdateWrapper<BizNurseScheduleFiling>()
                .eq(BizNurseScheduleFiling::getId, filing.getId())
                .ne(BizNurseScheduleFiling::getFilingStatus, NurseScheduleFilingStatusEnum.REJECTED.getCode())
                .set(BizNurseScheduleFiling::getFilerId, null)
                .set(BizNurseScheduleFiling::getFilerName, null)
                .set(BizNurseScheduleFiling::getFilingTime, null));
        if (rows == 0) {
            throw new BusinessException("本周备案状态已变化，请刷新后重试");
        }
        // 生效两态整批打回草稿（调班中行不动，让它按调班流程走完）；退回后自然不计在岗
        int reverted = bizScheduleMapper.revertWeekEffectiveToDraft(coreOrgTypeOf(ward), ward.getWardId(),
                start, end, PublishStatusEnum.PUBLISHED.getCode(), PublishStatusEnum.CHANGED.getCode(),
                PublishStatusEnum.DRAFT.getCode());
        nurseScheduleLogService.record(null, NurseScheduleChangeTypeEnum.FILING_REJECT, reverted, opinion,
                weekSnapshot(ward), NurseScheduleFilingStatusEnum.getLabel(filing.getFilingStatus()),
                NurseScheduleFilingStatusEnum.getLabel(NurseScheduleFilingStatusEnum.REJECTED.getCode()));
        return reverted;
    }

    /**
     * 审核发布后登记/回落周备案：新周插一条待备案；已备案/已退回的周被再次发布
     * （调班重排场景）强制回落待备案并清备案经办，护理部必须重新备案。
     */
    private void markWeekFilingPending(int unitType, Long wardId, String wardName,
                                       Long deptId, String deptName, LocalDate weekStart) {
        LocalDate weekEnd = weekStart.plusDays(6);
        BizNurseScheduleFiling exist = selectFiling(unitType, wardId, weekStart);
        if (exist == null) {
            BizNurseScheduleFiling insert = new BizNurseScheduleFiling();
            insert.setUnitType(unitType);
            insert.setWardId(wardId);
            insert.setWardName(wardName);
            insert.setDeptId(deptId);
            insert.setDeptName(deptName);
            insert.setWeekStart(weekStart);
            insert.setWeekEnd(weekEnd);
            insert.setFilingStatus(NurseScheduleFilingStatusEnum.PENDING.getCode());
            bizNurseScheduleFilingMapper.insert(insert);
            return;
        }
        if (NurseScheduleFilingStatusEnum.PENDING.getCode().equals(exist.getFilingStatus())) {
            return;
        }
        BizNurseScheduleFiling update = new BizNurseScheduleFiling();
        update.setWardName(wardName);
        update.setDeptName(deptName);
        update.setWeekEnd(weekEnd);
        update.setFilingStatus(NurseScheduleFilingStatusEnum.PENDING.getCode());
        bizNurseScheduleFilingMapper.update(update, new LambdaUpdateWrapper<BizNurseScheduleFiling>()
                .eq(BizNurseScheduleFiling::getId, exist.getId())
                .set(BizNurseScheduleFiling::getFilerId, null)
                .set(BizNurseScheduleFiling::getFilerName, null)
                .set(BizNurseScheduleFiling::getFilingTime, null)
                .set(BizNurseScheduleFiling::getOpinion, null));
    }

    /**
     * 按业务唯一键（单元类型 × 护理单元 × 周起始日）取备案行
     */
    private BizNurseScheduleFiling selectFiling(int unitType, Long wardId, LocalDate weekStart) {
        return bizNurseScheduleFilingMapper.selectOne(new LambdaQueryWrapper<BizNurseScheduleFiling>()
                .eq(BizNurseScheduleFiling::getUnitType, unitType)
                .eq(BizNurseScheduleFiling::getWardId, wardId)
                .eq(BizNurseScheduleFiling::getWeekStart, weekStart)
                .orderByAsc(BizNurseScheduleFiling::getId)
                .last("LIMIT 1"));
    }

    /**
     * 出勤底座的排班单元类型反推护理排班单元：2-病区→1-病区，其余→2-门诊科室
     */
    private static int nurseUnitTypeOf(Integer orgType) {
        return Objects.equals(orgType, OrgUnitTypeEnum.WARD.getCode())
                ? NurseScheduleUnitTypeEnum.WARD.getCode() : NurseScheduleUnitTypeEnum.CLINIC.getCode();
    }

    /**
     * 整周动作没有单行可挂：造一条只带单元名/科室名的快照供留痕审计展示
     */
    private BizSchedule weekSnapshot(NurseScheduleVO.Ward ward) {
        BizSchedule snap = new BizSchedule();
        snap.setOrgName(ward.getWardName());
        snap.setDeptName(ward.getDeptName());
        return snap;
    }

    /**
     * 取一行排班并校验数据范围（跨科室操作一律挡）
     */
    private BizSchedule requireScheduleRow(Long id) {
        if (id == null) {
            throw new BusinessException("缺少排班行ID");
        }
        BizSchedule row = staffScheduleService.getById(id);
        if (row == null) {
            throw new BusinessException("排班行不存在或已删除");
        }
        if (!deptScopeService.canAccessDept(row.getDeptId())) {
            throw new BusinessException("无权操作该排班（不在当前岗位的数据范围内）");
        }
        return row;
    }

    private void updatePublishStatus(Long id, Integer publishStatus) {
        BizSchedule update = new BizSchedule();
        update.setId(id);
        update.setPublishStatus(publishStatus);
        staffScheduleService.updateById(update);
    }

    // 内部：校验与工具

    @Override
    @Transactional(rollbackFor = Exception.class)
    public NurseScheduleVO.CopyResult copyWeek(NurseScheduleDTO.CopyWeek dto) {
        NurseScheduleVO.Ward ward = requireUnit(dto.getUnitType(), dto.getWardId());
        LocalDate sourceStart = mondayOf(dto.getSourceWeekStart());
        LocalDate targetStart = mondayOf(dto.getTargetWeekStart());
        if (sourceStart.equals(targetStart)) {
            throw new BusinessException("来源周与目标周是同一周，复制没有意义");
        }
        List<NurseScheduleVO.Nurse> nurses = bizScheduleMapper.selectNurses(ward.getDeptId(), null, NURSE_LIMIT, sourceStart);
        List<NurseScheduleVO.Cell> source = selectCells(ward, sourceStart, sourceStart.plusDays(6));
        List<NurseScheduleVO.Cell> target = selectCells(ward, targetStart, targetStart.plusDays(6));

        Map<String, NurseScheduleVO.Cell> sourceMap = new HashMap<>();
        for (NurseScheduleVO.Cell c : source) {
            sourceMap.put(c.getEmployeeId() + "|" + weekdayOf(c.getScheduleDate()), c);
        }
        Set<String> written = new HashSet<>();
        for (NurseScheduleVO.Cell c : target) {
            written.add(c.getEmployeeId() + "|" + weekdayOf(c.getScheduleDate()));
        }

        int copied = 0;
        int skippedFilled = 0;
        int blankSource = 0;
        int skippedLeft = 0;
        int skippedElsewhere = 0;
        for (NurseScheduleVO.Nurse nurse : nurses) {
            // 复制到的是目标周：这里按「目标周起始日」重判归属，
            // 来源周还在本病区、目标周已转走的人不能整周搬过去
            if (bizScheduleMapper.countEmployeeInDeptAt(nurse.getEmployeeId(), ward.getDeptId(), targetStart) == 0) {
                skippedLeft++;
                continue;
            }
            for (int day = 1; day <= 7; day++) {
                String key = nurse.getEmployeeId() + "|" + day;
                if (written.contains(key)) {
                    skippedFilled++;
                    continue;
                }
                NurseScheduleVO.Cell from = sourceMap.get(key);
                if (from == null) {
                    blankSource++;
                    continue;
                }
                LocalDate date = targetStart.plusDays(day - 1L);
                StaffDutyStatusEnum status = StaffDutyStatusEnum.fromCode(from.getScheduleStatus());
                if (status == null) {
                    throw new BusinessException("来源周存在非法排班状态（" + from.getScheduleStatus() + "），请先修正再复制");
                }
                Long shiftId = null;
                String remark = null;
                // 班次快照按「今天仍可用的班次」重取：来源周的班次若已停用，照抄会让新周带着废班次
                if (status == StaffDutyStatusEnum.WORK && from.getShiftId() != null) {
                    NurseScheduleVO.ShiftOption shift = bizScheduleMapper.selectNursingShift(from.getShiftId());
                    if (shift != null) {
                        shiftId = shift.getShiftId();
                    } else {
                        status = StaffDutyStatusEnum.REST;
                        remark = "复制上周：原班次「" + from.getShiftName() + "」已停用，按休息落";
                    }
                }
                // 复制 = 直接落底座事实（护理格没有独立存储）。
                // 键是人 × 日 × 班（不含单元）：目标周这天在别的单元已有同一班次就插不进来，跳过
                if (bizScheduleMapper.countKeyRow(nurse.getEmployeeId(), date,
                        status == StaffDutyStatusEnum.WORK && shiftId != null ? shiftId : 0L) > 0) {
                    skippedElsewhere++;
                    continue;
                }
                syncDayAttendance(ward, nurse.getEmployeeId(), date, status, shiftId, remark,
                        StaffScheduleSourceEnum.COPY, null);
                copied++;
            }
        }

        NurseScheduleVO.CopyResult result = new NurseScheduleVO.CopyResult();
        result.setCopiedCount(copied);
        result.setSkippedCount(skippedFilled);
        result.setMessage("已复制 " + copied + " 格；目标周已有 " + skippedFilled + " 格未覆盖；来源周空白 "
                + blankSource + " 格无内容可复制"
                + (skippedLeft > 0 ? "；" + skippedLeft + " 人目标周已不属于本病区，未复制" : "")
                + (skippedElsewhere > 0 ? "；" + skippedElsewhere + " 格当天在别的单元已有同一班次，未复制" : ""));
        nurseScheduleLogService.record(null, NurseScheduleChangeTypeEnum.COPY_WEEK, copied,
                result.getMessage(), weekSnapshot(ward), null, null);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public NurseScheduleVO.BatchResult batchUpsert(NurseScheduleDTO.BatchUpsert dto) {
        NurseScheduleVO.Ward ward = requireUnit(dto.getUnitType(), dto.getWardId());
        StaffDutyStatusEnum status = StaffDutyStatusEnum.fromCode(dto.getScheduleStatus());
        if (status == null) {
            throw new BusinessException("排班状态取值不合法");
        }

        NurseScheduleVO.ShiftOption shift = null;
        if (status == StaffDutyStatusEnum.WORK) {
            if (dto.getShiftId() == null) {
                throw new BusinessException("排「上班」必须选班次：不然这一天既没有时段也没有工时");
            }
            shift = bizScheduleMapper.selectNursingShift(dto.getShiftId());
            if (shift == null) {
                throw new BusinessException("所选班次不存在、已停用或不是病区护理班次（护理班次在班次字典里按「病区护理」册维护）");
            }
        }

        // 护士去重（重复选同一人直接挡）+ 逐个复核在册与同科室，报错点名到人
        Map<Long, NurseScheduleVO.Nurse> nurseMap = new LinkedHashMap<>();
        for (NurseScheduleDTO.BatchUpsert.BatchEmployee item : dto.getItems()) {
            if (nurseMap.containsKey(item.getEmployeeId())) {
                throw new BusinessException("护士重复选择：" + (item.getNurseName() == null ? item.getEmployeeId() : item.getNurseName()));
            }
            NurseScheduleVO.Nurse nurse = bizScheduleMapper.selectNurse(item.getEmployeeId());
            if (nurse == null) {
                throw new BusinessException("该员工不在在册护理名单里（需为在职的护士/护师/护工，岗位类别是「护理」或「护工护理辅助」）");
            }
            // 批量铺的人要逐日复核归属：同一个人可能只在其中几天算本病区的人
            for (LocalDate date : dto.getScheduleDates()) {
                if (bizScheduleMapper.countEmployeeInDeptAt(nurse.getEmployeeId(), ward.getDeptId(), date) == 0) {
                    throw new BusinessException("护士「" + nurse.getNurseName() + "」在 " + date
                            + " 不属于「" + ward.getWardName() + "」——跨单元支援请先登记借调单");
                }
            }
            nurseMap.put(item.getEmployeeId(), nurse);
        }

        String remark = TextUtil.cut(TextUtil.trimToNull(dto.getRemark()), REMARK_MAX);
        String toSnap = cellSnapshot(status, shift == null ? null : shift.getShiftName());
        // 键（uk_emp_date_shift）只认人 × 日 × 班，不含单元：本轮铺的是同一个班次，用一次算好
        Long keyShiftId = shift == null ? 0L : shift.getShiftId();
        int created = 0;
        int skipped = 0;
        int skippedElsewhere = 0;
        for (NurseScheduleVO.Nurse nurse : nurseMap.values()) {
            for (LocalDate date : dto.getScheduleDates()) {
                // 只填空缺格：已排的跳过不覆盖（批量铺是「补位」，不是改他人已定的班）
                NurseScheduleVO.Cell exist = bizScheduleMapper.selectUnitCell(
                        nurse.getEmployeeId(), date, coreOrgTypeOf(ward), ward.getWardId());
                if (exist != null) {
                    skipped++;
                    continue;
                }
                // 这人当天在别的单元已有同一班次：再插一条必撞唯一键（改名格也救不了，键里没有单元），
                // 铺班是补位，跳过计入跳过数，不整批失败
                if (bizScheduleMapper.countKeyRow(nurse.getEmployeeId(), date, keyShiftId) > 0) {
                    skippedElsewhere++;
                    continue;
                }
                BizSchedule fact = syncDayAttendance(ward, nurse.getEmployeeId(), date, status,
                        shift == null ? null : shift.getShiftId(), remark, StaffScheduleSourceEnum.MANUAL, null);
                BizSchedule snap = new BizSchedule();
                snap.setScheduleDate(date);
                snap.setOrgName(ward.getWardName());
                snap.setDeptName(nurse.getDeptName());
                snap.setEmployeeName(nurse.getNurseName());
                nurseScheduleLogService.record(fact.getId(), NurseScheduleChangeTypeEnum.CREATE, null,
                        "批量铺班", snap, null, toSnap);
                created++;
            }
        }

        NurseScheduleVO.BatchResult result = new NurseScheduleVO.BatchResult();
        result.setCreatedCount(created);
        result.setSkippedCount(skipped);
        result.setMessage("已铺 " + created + " 格（" + nurseMap.size() + " 位护士 × "
                + dto.getScheduleDates().size() + " 天）"
                + (skipped > 0 ? "；已有排班跳过 " + skipped + " 格（不覆盖）" : "；无跳过")
                + (skippedElsewhere > 0 ? "；另有 " + skippedElsewhere + " 格在其他单元已排同一班次，未覆盖" : ""));
        return result;
    }

    /**
     * 一格同步一条在岗事实（覆盖语义）。班次、岗位类别、起止时间、工时都由事实层按人事与班次字典重算，
     * 这里只递交「哪个单元、哪个人、哪天、什么状态、哪个班」。
     *
     * <p>合并后这条事实<b>就是</b>护理格，不再有副本行要回写；返回的实体 id 即格子 id。
     */
    private BizSchedule syncDayAttendance(NurseScheduleVO.Ward ward, Long employeeId, LocalDate date,
                                          StaffDutyStatusEnum status, Long shiftId, String remark,
                                          StaffScheduleSourceEnum source, Long existFactId) {
        StaffScheduleUpsertDTO core = new StaffScheduleUpsertDTO();
        // 带上已有事实 id：改的是同一条出勤事实，不是删了重建。
        // 不带的话每次改动都会换一个新 id，分诊在岗、将来的实际出勤等外部引用全部指向已删的行。
        core.setId(existFactId);
        core.setScheduleDate(date);
        // 病区护理格落在病区单元(2)，门诊护理格落在科室单元(1) ——
        // 单元类型错了，这条事实用「全院排班」看就会出现在错误的地点上
        core.setOrgType(coreOrgTypeOf(ward));
        core.setOrgId(ward.getWardId());
        core.setEmployeeId(employeeId);
        core.setDutyStatus(status.getCode());
        core.setShiftId(shiftId);
        core.setRemark(remark);
        // 发布态交给事实层自己定（新增=草稿、改单按原态迁移），这里不再算一遍第二份口径
        return staffScheduleService.replaceDayAttendance(core, source);
    }

    @Override
    public NurseScheduleVO.CheckResult check(NurseScheduleDTO.CheckQuery query) {
        NurseScheduleVO.Ward ward = requireUnit(query.getUnitType(), query.getWardId());
        LocalDate start = query.getStartDate() != null ? query.getStartDate()
                : mondayOf(query.getEndDate() == null ? LocalDate.now() : query.getEndDate());
        LocalDate end = query.getEndDate() != null ? query.getEndDate() : start.plusDays(6);
        if (end.isBefore(start)) {
            throw new BusinessException("结束日期不能早于开始日期");
        }
        List<NurseScheduleVO.Warning> warnings = warningsOf(ward, start, end);
        NurseScheduleVO.CheckResult result = new NurseScheduleVO.CheckResult();
        result.setWardId(ward.getWardId());
        result.setWardName(ward.getWardName());
        result.setStartDate(start.toString());
        result.setEndDate(end.toString());
        result.setAlertCount(countLevel(warnings, 1));
        result.setHintCount(countLevel(warnings, 2));
        result.setWarnings(warnings);
        return result;
    }

    @Override
    public List<NurseScheduleVO.Warning> warningsOf(Long wardId, LocalDate startDate, LocalDate endDate) {
        return warningsOf(requireUnit(null, wardId), startDate, endDate);
    }

    /**
     * 已收过权限的病区直接算告警（省掉一次重复的病区回查）
     */
    private List<NurseScheduleVO.Warning> warningsOf(NurseScheduleVO.Ward ward, LocalDate startDate, LocalDate endDate) {
        List<NurseScheduleVO.Cell> cells = selectCells(ward, startDate, endDate);
        List<NurseScheduleVO.Nurse> nurses = bizScheduleMapper.selectNurses(ward.getDeptId(), null, NURSE_LIMIT, startDate);
        return buildWarnings(ward, startDate, endDate, nurses, cells);
    }

    @Override
    public NurseScheduleVO.MonthWorkload monthWorkload(NurseScheduleDTO.WorkloadQuery query) {
        NurseScheduleVO.Ward ward = requireUnit(query.getUnitType(),
                query.getWardId());
        YearMonth ym = parseMonth(query.getMonth());
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();
        int days = ym.lengthOfMonth();

        List<NurseScheduleVO.Nurse> nurses = bizScheduleMapper.selectNurses(ward.getDeptId(), null, NURSE_LIMIT, start);
        Map<Long, NurseScheduleVO.Workload> byEmployee = new LinkedHashMap<>();
        for (NurseScheduleVO.Workload w : bizScheduleMapper.selectWorkload(
                coreOrgTypeOf(ward), ward.getWardId(), start, end)) {
            byEmployee.put(w.getEmployeeId(), w);
        }
        List<NurseScheduleVO.Workload> rows = new ArrayList<>();
        int totalWorkDays = 0;
        int totalNightDays = 0;
        BigDecimal totalHours = BigDecimal.ZERO;
        for (NurseScheduleVO.Nurse nurse : nurses) {
            NurseScheduleVO.Workload w = byEmployee.get(nurse.getEmployeeId());
            if (w == null) {
                w = new NurseScheduleVO.Workload();
                w.setEmployeeId(nurse.getEmployeeId());
                w.setEmpCode(nurse.getEmpCode());
                w.setNurseName(nurse.getNurseName());
                w.setNurseTitle(nurse.getNurseTitle());
                w.setWrittenDays(0);
            }
            zeroFill(w);
            w.setMissingDays(Math.max(0, days - nvlInt(w.getWrittenDays())));
            rows.add(w);
            totalWorkDays += nvlInt(w.getWorkDays());
            totalNightDays += nvlInt(w.getNightDays());
            totalHours = totalHours.add(w.getWorkHours() == null ? BigDecimal.ZERO : w.getWorkHours());
        }
        rows.sort(Comparator.comparing(NurseScheduleVO.Workload::getEmpCode,
                Comparator.nullsLast(Comparator.naturalOrder())));

        NurseScheduleVO.MonthWorkload result = new NurseScheduleVO.MonthWorkload();
        result.setWardId(ward.getWardId());
        result.setWardName(ward.getWardName());
        result.setMonth(ym.toString());
        result.setNurseCount(rows.size());
        result.setTotalWorkDays(totalWorkDays);
        result.setTotalNightDays(totalNightDays);
        result.setTotalWorkHours(totalHours.setScale(1, RoundingMode.HALF_UP));
        result.setMaxWeekHours(wardRule(ward.getWardId()).map(NurseScheduleVO.Rule::getMaxWeekHours).orElse(null));
        result.setRows(rows);
        return result;
    }

    @Override
    public List<NurseScheduleVO.Rule> ruleList(Long wardId) {
        return ruleList(null, wardId);
    }

    @Override
    public List<NurseScheduleVO.Rule> ruleList(Integer unitType, Long unitId) {
        NurseScheduleVO.Ward ward = requireUnit(unitType, unitId);
        return rulesOfWard(ward.getWardId());
    }

    /**
     * 某病区的护理人力标准 —— 唯一来源是 {@code biz_staff_plan_rule} 里
     * 「org_type=2 病区 × org_id=wardId × staff_type=2 护理」那一批。
     */
    private List<NurseScheduleVO.Rule> rulesOfWard(Long wardId) {
        return toRules(wardId, staffPlanRuleService.listByUnit(OrgUnitTypeEnum.WARD.getCode(), wardId,
                StaffTypeEnum.NURSE.getCode()));
    }

    /**
     * 只看启用的那几条（告警比对不用停用值的标准）
     */
    private List<NurseScheduleVO.Rule> enabledRulesOfWard(Long wardId) {
        List<NurseScheduleVO.Rule> out = new ArrayList<>();
        for (NurseScheduleVO.Rule r : rulesOfWard(wardId)) {
            if (Objects.equals(r.getStatus(), 1)) {
                out.add(r);
            }
        }
        return out;
    }

    private List<NurseScheduleVO.Rule> toRules(Long wardId, List<BizStaffPlanRule> rows) {
        NurseScheduleVO.Ward ward = bizScheduleMapper.selectWard(wardId);
        String wardName = ward == null ? null : ward.getWardName();
        List<NurseScheduleVO.Rule> out = new ArrayList<>(rows.size());
        for (BizStaffPlanRule r : rows) {
            NurseScheduleVO.Rule vo = new NurseScheduleVO.Rule();
            vo.setId(r.getId());
            vo.setWardId(wardId);
            vo.setWardName(wardName);
            vo.setShiftId(r.getShiftId());
            vo.setShiftName(shiftLabelOf(r.getShiftId()));
            vo.setMinStaff(r.getMinStaff());
            vo.setMaxStaff(r.getMaxStaff());
            vo.setMaxWeekHours(r.getMaxWeekHours());
            vo.setMaxConsecutiveNightDays(r.getMaxConsecutiveNightDays());
            vo.setMaxConsecutiveWorkDays(r.getMaxConsecutiveWorkDays());
            vo.setStatus(r.getStatus());
            vo.setRemark(r.getRemark());
            out.add(vo);
        }
        return out;
    }

    /**
     * 班次名按「今天仍可用的护理班次」现取：不冗余 shift_name，字典改名不该让历史标准带着旧名
     */
    private String shiftLabelOf(Long shiftId) {
        if (shiftId == null || shiftId == WARD_LEVEL_SHIFT) {
            return "病区合计";
        }
        NurseScheduleVO.ShiftOption shift = bizScheduleMapper.selectNursingShift(shiftId);
        return shift == null ? "班次已失效" : shift.getShiftName();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ruleUpsert(NurseScheduleDTO.RuleUpsert dto) {
        NurseScheduleVO.Ward ward = requireUnit(dto.getUnitType(), dto.getWardId());
        long shiftId = dto.getShiftId() == null ? WARD_LEVEL_SHIFT : dto.getShiftId();
        boolean wardLevel = shiftId == WARD_LEVEL_SHIFT;
        String shiftName;
        if (wardLevel) {
            shiftName = "病区合计";
        } else {
            NurseScheduleVO.ShiftOption shift = bizScheduleMapper.selectNursingShift(shiftId);
            if (shift == null) {
                throw new BusinessException("所选班次不存在、已停用或不是病区护理班次");
            }
            shiftName = shift.getShiftName();
        }

        Integer minStaff = dto.getMinStaff();
        if (minStaff == null || minStaff < 0) {
            throw new BusinessException("最低在岗人数必须是 0 或正整数");
        }
        Integer maxStaff = dto.getMaxStaff() == null ? 0 : dto.getMaxStaff();
        if (maxStaff < 0) {
            throw new BusinessException("最高在岗人数不能为负（0=不限）");
        }
        if (maxStaff > 0 && maxStaff < minStaff) {
            throw new BusinessException("最高在岗人数不能小于最低在岗人数");
        }
        Integer status = dto.getStatus() == null ? 1 : dto.getStatus();
        if (status != 0 && status != 1) {
            throw new BusinessException("状态只允许 1-启用 / 0-停用");
        }

        // 工时/连班是「人」的约束，只落在病区级那一行；班次行填了会被忽略，避免两处口径打架
        BigDecimal maxWeekHours = wardLevel ? dto.getMaxWeekHours() : null;
        Integer maxNight = wardLevel ? dto.getMaxConsecutiveNightDays() : null;
        Integer maxWork = wardLevel ? dto.getMaxConsecutiveWorkDays() : null;
        if (maxWeekHours != null && (maxWeekHours.signum() < 0 || maxWeekHours.compareTo(BigDecimal.valueOf(168)) > 0)) {
            throw new BusinessException("单周工时上限必须在 0~168 小时之间");
        }

        String remark = TextUtil.cut(TextUtil.trimToNull(dto.getRemark()), REMARK_MAX);
        // 病区护理页维护的只是「病区 × 护理岗」这一段格子：托给唯一维护口去落，
        // 查重、单元名与班次真实性的校验都在那边，这里不再自己造一份规则。
        StaffPlanRuleUpsertDTO core = new StaffPlanRuleUpsertDTO();
        core.setId(dto.getId());
        core.setOrgType(OrgUnitTypeEnum.WARD.getCode());
        core.setOrgId(ward.getWardId());
        core.setShiftId(shiftId);
        core.setStaffType(StaffTypeEnum.NURSE.getCode());
        core.setMinStaff(minStaff);
        core.setMaxStaff(maxStaff);
        core.setMaxWeekHours(maxWeekHours);
        core.setMaxConsecutiveNightDays(maxNight);
        core.setMaxConsecutiveWorkDays(maxWork);
        core.setStatus(status);
        core.setRemark(remark);
        staffPlanRuleService.upsert(core);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ruleDeleteById(Long id) {
        if (id == null) {
            throw new BusinessException("缺少标准行ID");
        }
        BizStaffPlanRule rule = staffPlanRuleService.requireById(id);
        if (!Objects.equals(rule.getOrgType(), OrgUnitTypeEnum.WARD.getCode())) {
            throw new BusinessException("这条标准不是病区护理标准，请到「人力配置标准」里维护");
        }
        // 标准只存单元 id，科室归属从病区现取（不在标准行上冗余 dept 列，避免调科后两处不一致）
        NurseScheduleVO.Ward ward = bizScheduleMapper.selectWard(rule.getOrgId());
        if (ward == null || !deptScopeService.canAccessDept(ward.getDeptId())) {
            throw new BusinessException("无权维护该病区的人力标准（不在当前岗位的数据范围内）");
        }
        staffPlanRuleService.deleteById(id);
    }

    /**
     * 区间告警（一次取数、纯内存判定）：
     * 人力缺口/超配看「日 × 班次」，周工时/连班/连夜班看「人」，未排班看「人 × 日」的空缺。
     */
    private List<NurseScheduleVO.Warning> buildWarnings(NurseScheduleVO.Ward ward, LocalDate start, LocalDate end,
                                                        List<NurseScheduleVO.Nurse> nurses,
                                                        List<NurseScheduleVO.Cell> cells) {
        List<NurseScheduleVO.Rule> rules = selectEnabledRules(ward.getWardId());
        NurseScheduleVO.Rule wardRule = null;
        List<NurseScheduleVO.Rule> shiftRules = new ArrayList<>();
        for (NurseScheduleVO.Rule r : rules) {
            if (r.getShiftId() != null && r.getShiftId() == WARD_LEVEL_SHIFT) {
                wardRule = r;
            } else if (r.getShiftId() != null) {
                shiftRules.add(r);
            }
        }

        Map<Long, NurseScheduleVO.Nurse> nurseIndex = new HashMap<>();
        for (NurseScheduleVO.Nurse n : nurses) {
            nurseIndex.put(n.getEmployeeId(), n);
        }
        Map<Long, List<NurseScheduleVO.Cell>> byNurse = new LinkedHashMap<>();
        Map<String, Integer> dayTotal = new HashMap<>();
        Map<String, Integer> dayShift = new HashMap<>();
        for (NurseScheduleVO.Cell c : cells) {
            byNurse.computeIfAbsent(c.getEmployeeId(), k -> new ArrayList<>()).add(c);
            if (Objects.equals(c.getScheduleStatus(), StaffDutyStatusEnum.WORK.getCode())) {
                dayTotal.merge(c.getScheduleDate(), 1, Integer::sum);
                if (c.getShiftId() != null) {
                    dayShift.merge(c.getScheduleDate() + "|" + c.getShiftId(), 1, Integer::sum);
                }
            }
        }

        // 周工时回查批量化：区间可能跨多周（check 允许任意起止区间），按「每个周一一条 IN 聚合」
        // 预取全部人的全周工时，替代原来 人×周 逐条 SUM（一个病区 20 人就是 20 次查询）。
        boolean checkWeekHours = wardRule != null && wardRule.getMaxWeekHours() != null
                && wardRule.getMaxWeekHours().signum() > 0;
        Map<String, Integer> weekMinutesCache = new HashMap<>();
        if (checkWeekHours && !byNurse.isEmpty()) {
            List<Long> employeeIds = new ArrayList<>(byNurse.keySet());
            Set<LocalDate> weekStarts = new TreeSet<>();
            for (NurseScheduleVO.Cell c : cells) {
                if (Objects.equals(c.getScheduleStatus(), StaffDutyStatusEnum.WORK.getCode())
                        && c.getScheduleDate() != null) {
                    weekStarts.add(mondayOf(LocalDate.parse(c.getScheduleDate())));
                }
            }
            for (LocalDate monday : weekStarts) {
                List<EmployeeWorkMinutesVO> minuteRows = bizScheduleMapper.selectWorkMinutesBatch(
                        employeeIds, monday, monday.plusDays(6));
                for (EmployeeWorkMinutesVO row : minuteRows) {
                    weekMinutesCache.put(row.getEmployeeId() + "|" + monday, row.getWorkMinutes());
                }
            }
        }

        List<NurseScheduleVO.Warning> out = new ArrayList<>();
        List<String> dates = new ArrayList<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            dates.add(d.toString());
        }

        // 1) 每日人力对照标准（班次级 + 病区级）
        for (String date : dates) {
            int total = dayTotal.getOrDefault(date, 0);
            if (wardRule != null && nvlInt(wardRule.getMinStaff()) > 0 && total < wardRule.getMinStaff()) {
                out.add(staffWarning(ward, date, WARD_LEVEL_SHIFT, "病区合计", total, wardRule.getMinStaff(), true));
            }
            if (wardRule != null && nvlInt(wardRule.getMaxStaff()) > 0 && total > wardRule.getMaxStaff()) {
                out.add(staffWarning(ward, date, WARD_LEVEL_SHIFT, "病区合计", total, wardRule.getMaxStaff(), false));
            }
            for (NurseScheduleVO.Rule r : shiftRules) {
                int actual = dayShift.getOrDefault(date + "|" + r.getShiftId(), 0);
                if (nvlInt(r.getMinStaff()) > 0 && actual < r.getMinStaff()) {
                    out.add(staffWarning(ward, date, r.getShiftId(), r.getShiftName(), actual, r.getMinStaff(), true));
                }
                if (nvlInt(r.getMaxStaff()) > 0 && actual > r.getMaxStaff()) {
                    out.add(staffWarning(ward, date, r.getShiftId(), r.getShiftName(), actual, r.getMaxStaff(), false));
                }
            }
        }

        // 2) 按人：周工时、连续上班、连续夜班、非上班却带班次
        for (Map.Entry<Long, List<NurseScheduleVO.Cell>> entry : byNurse.entrySet()) {
            Long employeeId = entry.getKey();
            NurseScheduleVO.Nurse nurse = nurseIndex.get(employeeId);
            String nurseName = nurse == null ? "非本病区在册护士" : nurse.getNurseName();
            List<NurseScheduleVO.Cell> rows = new ArrayList<>(entry.getValue());
            rows.sort(Comparator.comparing(NurseScheduleVO.Cell::getScheduleDate));

            for (NurseScheduleVO.Cell c : rows) {
                if (!Objects.equals(c.getScheduleStatus(), StaffDutyStatusEnum.WORK.getCode())
                        && c.getShiftId() != null) {
                    out.add(personWarning(1, "SHIFT_ON_NON_WORK", c.getScheduleDate(), null,
                            employeeId, nurseName, "「" + nurseName + "」" + c.getScheduleDate()
                                    + " 状态是" + StaffDutyStatusEnum.getLabel(c.getScheduleStatus())
                                    + "却仍挂着「" + c.getShiftName() + "」，请重新点格修正"));
                }
            }

            streakWarning(out, rows, nurseName, employeeId,
                    c -> Objects.equals(c.getScheduleStatus(), StaffDutyStatusEnum.WORK.getCode()),
                    wardRule == null ? null : wardRule.getMaxConsecutiveWorkDays(),
                    "WORK_STREAK", "连续上班");
            streakWarning(out, rows, nurseName, employeeId,
                    c -> Objects.equals(c.getScheduleStatus(), StaffDutyStatusEnum.WORK.getCode())
                            && isNightShift(c.getStartTime()),
                    wardRule == null ? null : wardRule.getMaxConsecutiveNightDays(),
                    "NIGHT_STREAK", "连续夜班");

            if (checkWeekHours) {
                Map<LocalDate, Integer> minutesByWeek = new LinkedHashMap<>();
                Map<LocalDate, String> sampleDate = new HashMap<>();
                for (NurseScheduleVO.Cell c : rows) {
                    if (!Objects.equals(c.getScheduleStatus(), StaffDutyStatusEnum.WORK.getCode())) {
                        continue;
                    }
                    LocalDate monday = mondayOf(LocalDate.parse(c.getScheduleDate()));
                    minutesByWeek.merge(monday, nvlInt(c.getWorkMinutes()), Integer::sum);
                    sampleDate.putIfAbsent(monday, c.getScheduleDate());
                }
                for (Map.Entry<LocalDate, Integer> w : minutesByWeek.entrySet()) {
                    // 跨病区也要算上：本病区取到的行可能只是这个人当周的一部分，
                    // 工时已在循环外按「人×周」批量回查（含其他病区），这里只查缓存。
                    int realMinutes = weekMinutesCache.getOrDefault(employeeId + "|" + w.getKey(), 0);
                    BigDecimal hours = hours(realMinutes);
                    if (hours.compareTo(wardRule.getMaxWeekHours()) > 0) {
                        out.add(personWarning(1, "WEEK_HOURS", sampleDate.get(w.getKey()), null,
                                employeeId, nurseName, "「" + nurseName + "」" + w.getKey() + " 起一周工时 "
                                        + hours + " 小时，超过上限 " + wardRule.getMaxWeekHours() + " 小时"));
                    }
                }
            }
        }

        // 3) 未排班空缺（整段空白只报一条，逐日缺格才逐日报）
        for (NurseScheduleVO.Nurse nurse : nurses) {
            List<NurseScheduleVO.Cell> rows = byNurse.get(nurse.getEmployeeId());
            if (rows == null || rows.isEmpty()) {
                out.add(personWarning(2, "NOT_SCHEDULED", start.toString(), null,
                        nurse.getEmployeeId(), nurse.getNurseName(), "「" + nurse.getNurseName()
                                + "」" + start + "~" + end + " 整段未排班"));
                continue;
            }
            Set<String> has = new HashSet<>();
            for (NurseScheduleVO.Cell c : rows) {
                has.add(c.getScheduleDate());
            }
            for (String date : dates) {
                if (!has.contains(date)) {
                    out.add(personWarning(2, "NOT_SCHEDULED", date, null,
                            nurse.getEmployeeId(), nurse.getNurseName(), "「" + nurse.getNurseName()
                                    + "」" + date + " 未排班（既没上班也没休息）"));
                }
            }
        }

        out.sort(Comparator.comparing(NurseScheduleVO.Warning::getScheduleDate,
                Comparator.nullsLast(Comparator.naturalOrder())));
        return out;
    }

    /**
     * 每日在岗人数明细（矩阵底部「N 人 / 应 M 人」）
     */
    /**
     * 本周发布态计数：整周提交/审核发布按钮按 draft/pending 是否大于 0 显隐，
     * 直接从矩阵已查出的 cells 统计，不再发一条聚合 SQL。
     */
    private NurseScheduleVO.PublishSummary buildPublishSummary(List<NurseScheduleVO.Cell> cells) {
        NurseScheduleVO.PublishSummary summary = new NurseScheduleVO.PublishSummary();
        if (cells == null) {
            return summary;
        }
        for (NurseScheduleVO.Cell c : cells) {
            summary.setTotal(summary.getTotal() + 1);
            Integer ps = c.getPublishStatus();
            if (PublishStatusEnum.DRAFT.getCode().equals(ps)) {
                summary.setDraft(summary.getDraft() + 1);
            } else if (PublishStatusEnum.PENDING.getCode().equals(ps)) {
                summary.setPending(summary.getPending() + 1);
            } else if (PublishStatusEnum.PUBLISHED.getCode().equals(ps)) {
                summary.setPublished(summary.getPublished() + 1);
            } else if (PublishStatusEnum.ADJUSTING.getCode().equals(ps)) {
                summary.setAdjusting(summary.getAdjusting() + 1);
            } else if (PublishStatusEnum.CHANGED.getCode().equals(ps)) {
                summary.setChanged(summary.getChanged() + 1);
            }
        }
        return summary;
    }

    private List<NurseScheduleVO.Staffing> buildStaffing(NurseScheduleVO.Ward ward, LocalDate start, LocalDate end,
                                                         List<NurseScheduleVO.Cell> cells) {
        List<NurseScheduleVO.Rule> rules = selectEnabledRules(ward.getWardId());
        NurseScheduleVO.Rule wardRule = null;
        List<NurseScheduleVO.Rule> shiftRules = new ArrayList<>();
        for (NurseScheduleVO.Rule r : rules) {
            if (r.getShiftId() != null && r.getShiftId() == WARD_LEVEL_SHIFT) {
                wardRule = r;
            } else if (r.getShiftId() != null) {
                shiftRules.add(r);
            }
        }
        Map<String, Integer> dayTotal = new HashMap<>();
        Map<String, Integer> dayShift = new HashMap<>();
        for (NurseScheduleVO.Cell c : cells) {
            if (!Objects.equals(c.getScheduleStatus(), StaffDutyStatusEnum.WORK.getCode())) {
                continue;
            }
            dayTotal.merge(c.getScheduleDate(), 1, Integer::sum);
            if (c.getShiftId() != null) {
                dayShift.merge(c.getScheduleDate() + "|" + c.getShiftId(), 1, Integer::sum);
            }
        }
        List<NurseScheduleVO.Staffing> out = new ArrayList<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            String date = d.toString();
            if (wardRule != null) {
                NurseScheduleVO.Staffing s = new NurseScheduleVO.Staffing();
                s.setScheduleDate(date);
                s.setShiftId(WARD_LEVEL_SHIFT);
                s.setShiftName("病区合计");
                s.setStaffCount(dayTotal.getOrDefault(date, 0));
                s.setMinStaff(wardRule.getMinStaff());
                s.setMaxStaff(wardRule.getMaxStaff());
                out.add(s);
            }
            for (NurseScheduleVO.Rule r : shiftRules) {
                NurseScheduleVO.Staffing s = new NurseScheduleVO.Staffing();
                s.setScheduleDate(date);
                s.setShiftId(r.getShiftId());
                s.setShiftName(r.getShiftName());
                s.setStaffCount(dayShift.getOrDefault(date + "|" + r.getShiftId(), 0));
                s.setMinStaff(r.getMinStaff());
                s.setMaxStaff(r.getMaxStaff());
                out.add(s);
            }
        }
        return out;
    }

    private NurseScheduleVO.Warning staffWarning(NurseScheduleVO.Ward ward, String date, long shiftId,
                                                 String shiftName, int actual, int required, boolean gap) {
        NurseScheduleVO.Warning w = new NurseScheduleVO.Warning();
        w.setLevel(1);
        w.setType(gap ? "STAFF_GAP" : "STAFF_OVER");
        w.setScheduleDate(date);
        w.setShiftId(shiftId);
        w.setShiftName(shiftName);
        w.setActual(actual);
        w.setRequired(required);
        w.setMessage(ward.getWardName() + " " + date + "「" + shiftName + "」在岗 " + actual + " 人，"
                + (gap ? "低于标准 " : "超过上限 ") + required + " 人");
        return w;
    }

    private NurseScheduleVO.Warning personWarning(int level, String type, String date, Long shiftId,
                                                  Long employeeId, String nurseName, String message) {
        NurseScheduleVO.Warning w = new NurseScheduleVO.Warning();
        w.setLevel(level);
        w.setType(type);
        w.setScheduleDate(date);
        w.setShiftId(shiftId);
        w.setEmployeeId(employeeId);
        w.setNurseName(nurseName);
        w.setMessage(message);
        return w;
    }

    /**
     * 最长连班判定：命中必须<b>日历连续</b>才算连班 —— 中间有一天没写行（漏排）或写成休息，
     * 连班就重新起算。「没写行」按缺排班另行告警，不在这里替它圆场。
     */
    private void streakWarning(List<NurseScheduleVO.Warning> out, List<NurseScheduleVO.Cell> sortedRows,
                               String nurseName, Long employeeId,
                               Predicate<NurseScheduleVO.Cell> predicate,
                               Integer limit, String type, String label) {
        if (limit == null || limit <= 0) {
            return;
        }
        int streak = 0;
        int best = 0;
        String bestDate = null;
        LocalDate prevHitDate = null;
        for (NurseScheduleVO.Cell c : sortedRows) {
            LocalDate d = LocalDate.parse(c.getScheduleDate());
            if (!predicate.test(c)) {
                streak = 0;
                prevHitDate = null;
                continue;
            }
            streak = prevHitDate != null && prevHitDate.equals(d.minusDays(1)) ? streak + 1 : 1;
            prevHitDate = d;
            if (streak > best) {
                best = streak;
                bestDate = c.getScheduleDate();
            }
        }
        if (best > limit) {
            out.add(personWarning(1, type, bestDate, null, employeeId, nurseName,
                    "「" + nurseName + "」截至 " + bestDate + " 连续" + label + " " + best + " 天，超过上限 " + limit + " 天"));
        }
    }

    /**
     * 病区合计那一行规则（工时/连班上限的唯一来源）
     */
    private Optional<NurseScheduleVO.Rule> wardRule(Long wardId) {
        return enabledRulesOfWard(wardId).stream()
                .filter(r -> r.getShiftId() != null && r.getShiftId() == WARD_LEVEL_SHIFT)
                .findFirst();
    }

    private List<NurseScheduleVO.Rule> selectEnabledRules(Long wardId) {
        return enabledRulesOfWard(wardId);
    }

    /**
     * 排班单元 ：1-病区 / 2-门诊科室。不传类型按病区处理，存量调用不用跟着改一轮。
     */
    private NurseScheduleVO.Ward requireUnit(Integer unitType, Long unitId) {
        int type = unitType == null || unitType == 0 ? NurseScheduleUnitTypeEnum.WARD.getCode() : unitType;
        // C-非 web 入参：私有 helper，被本类多处排班流程直接以裸 unitId 调用，Bean Validation 不覆盖，保留
        if (unitId == null) {
            throw new BusinessException("请选择排班单元");
        }
        if (!NurseScheduleUnitTypeEnum.isValid(type)) {
            throw new BusinessException("排班单元类型只允许 1-病区 / 2-门诊科室");
        }
        NurseScheduleVO.Ward unit = bizScheduleMapper.selectUnit(type, unitId);
        if (unit == null) {
            throw new BusinessException(type == NurseScheduleUnitTypeEnum.WARD.getCode() ? "病区不存在或已停用" : "门诊科室不存在或已停用");
        }
        if (!deptScopeService.canAccessDept(unit.getDeptId())) {
            throw new BusinessException("无权操作「" + unit.getWardName() + "」的排班（不在当前岗位的数据范围内）");
        }
        return unit;
    }

    /**
     * 单元矩阵取格：从底座按「护理序列 + 单元」取行，再按（人 × 日）归并——
     * 底座允许同人同日多条（多班次），护理矩阵一天一格。
     */
    private List<NurseScheduleVO.Cell> selectCells(NurseScheduleVO.Ward ward, LocalDate startDate, LocalDate endDate) {
        return mergeCellsByPersonDay(bizScheduleMapper.selectCells(
                coreOrgTypeOf(ward), ward.getWardId(), startDate, endDate));
    }

    /**
     * 同格多行归并：有上班行时取最早开始的上班行为主格（SQL 已按 start_time 排序）、
     * 工时取各上班行合计；整天没有上班行取首行。归并后人天的计数（在岗人数、排班天数）不会因多班次翻倍。
     */
    private List<NurseScheduleVO.Cell> mergeCellsByPersonDay(List<NurseScheduleVO.Cell> rows) {
        Map<String, List<NurseScheduleVO.Cell>> byKey = new LinkedHashMap<>();
        for (NurseScheduleVO.Cell c : rows) {
            byKey.computeIfAbsent(c.getEmployeeId() + "|" + c.getScheduleDate(), k -> new ArrayList<>()).add(c);
        }
        List<NurseScheduleVO.Cell> out = new ArrayList<>(byKey.size());
        for (List<NurseScheduleVO.Cell> group : byKey.values()) {
            if (group.size() == 1) {
                out.add(group.get(0));
                continue;
            }
            NurseScheduleVO.Cell primary = null;
            int minutes = 0;
            for (NurseScheduleVO.Cell c : group) {
                if (Objects.equals(c.getScheduleStatus(), StaffDutyStatusEnum.WORK.getCode())) {
                    if (primary == null) {
                        primary = c;
                    }
                    minutes += nvlInt(c.getWorkMinutes());
                }
            }
            if (primary == null) {
                primary = group.get(0);
            } else {
                primary.setWorkMinutes(minutes);
            }
            out.add(primary);
        }
        return out;
    }

    private NurseScheduleVO.Ward requireWard(Long wardId) {
        // C-非 web 入参：私有 helper，多个 service 方法共用的参数守卫，Bean Validation 不覆盖（HTTP 侧必填已由各 DTO @NotNull + @Valid 收口），保留
        if (wardId == null) {
            throw new BusinessException("请选择病区");
        }
        NurseScheduleVO.Ward ward = bizScheduleMapper.selectWard(wardId);
        if (ward == null) {
            throw new BusinessException("病区不存在或已停用");
        }
        if (!deptScopeService.canAccessDept(ward.getDeptId())) {
            throw new BusinessException("无权操作「" + ward.getWardName() + "」的排班（不在当前岗位的数据范围内）");
        }
        return ward;
    }

    /**
     * 当前岗位可见科室；null=不收口（全院），空集合用 -1 兜住，避免 IN () 语法错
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
}
