package com.his.inpatient.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.enums.AdmitStatusEnum;
import com.his.common.enums.BedStatusEnum;
import com.his.common.enums.BedTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.inpatient.dto.*;
import com.his.inpatient.entity.BizAdmission;
import com.his.inpatient.entity.BizIcuMonitor;
import com.his.inpatient.entity.BizIcuStay;
import com.his.common.enums.IcuOutDestEnum;
import com.his.common.enums.IcuStayStatusEnum;
import com.his.inpatient.entity.SysBed;
import com.his.inpatient.mapper.BizAdmissionMapper;
import com.his.inpatient.mapper.BizIcuMonitorMapper;
import com.his.inpatient.mapper.BizIcuStayMapper;
import com.his.inpatient.mapper.SysBedMapper;
import com.his.inpatient.service.IcuService;
import com.his.inpatient.service.InpatientTransferService;
import com.his.inpatient.support.IcuStaySyncSupport;
import com.his.inpatient.vo.IcuVO;
import com.his.common.entity.CurrentUser;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.RedisSequenceService;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * ICU 专科监护服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IcuServiceImpl extends ServiceImpl<BizIcuStayMapper, BizIcuStay> implements IcuService {

    private static final int REASON_MAX = 200;
    private static final int DIAG_MAX = 255;
    private static final int DESC_MAX = 400;

    private final BizIcuStayMapper bizIcuStayMapper;
    private final BizIcuMonitorMapper bizIcuMonitorMapper;
    private final RedisSequenceService redisSequenceService;
    private final DeptScopeService deptScopeService;
    private final BizAdmissionMapper bizAdmissionMapper;
    private final SysBedMapper sysBedMapper;
    private final InpatientTransferService inpatientTransferService;
    private final IcuStaySyncSupport icuStaySyncSupport;

    private static void assertGcs(Integer gcs) {
        if (gcs != null && (gcs < 3 || gcs > 15)) {
            throw new BusinessException("GCS 总分应在 3~15 之间");
        }
    }

    private static BigDecimal balance(BigDecimal intake, BigDecimal output) {
        if (intake == null && output == null) {
            return null;
        }
        return NumUtil.orZero(intake).subtract(NumUtil.orZero(output)).setScale(1, RoundingMode.HALF_UP);
    }

    private static Integer flag(Integer value) {
        return value == null ? 0 : (value == 1 ? 1 : 0);
    }

    @Override
    public PageResult<IcuVO.StayVO> stayListPage(IcuStayPageQueryDTO query) {
        Page<IcuVO.StayVO> page = new Page<>(query.getPageNum(), query.getPageSize());
        List<Long> wardIds = scopedWardIds(query.getWardId());
        List<IcuVO.StayVO> records = bizIcuStayMapper.selectStayPage(page,
                TextUtil.trimToNull(query.getKeyword()),
                query.getStartDate(), query.getEndDate(), query.getWardId(), wardIds,
                query.getCareLevel(), query.getStatus());
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    // 内部工具

    @Override
    public IcuVO.StayVO stayGetById(Long id) {
        IcuVO.StayVO vo = bizIcuStayMapper.selectStayById(id);
        if (vo == null) {
            throw new BusinessException("入科记录不存在或已删除");
        }
        assertWardAccessible(vo.getWardId());
        return vo;
    }

    @Override
    public List<IcuVO.AdmissionVO> admissionsForIcu(String keyword, Long deptId, Integer limit) {
        int size = limit == null || limit <= 0 || limit > 200 ? 50 : limit;
        // 候选患者必须全院可见：ICU 收治来自急诊、手术室、各普通/专科病区，若按岗位科室收口，
        // 护士长/ICU 医生的数据范围只有本科室，下拉会一条候选都看不到（入不了科）。
        // 写入侧仍由 stayUpsert 对目标 ICU 床位做科室数据权限校验，不会越权写到别科。
        // deptId 不是权限收口而是业务筛选：ICU 分床只需要「已转入本科室、等床」的队列。
        return bizIcuStayMapper.selectAdmissionCandidates(TextUtil.trimToNull(keyword),
                deptId == null ? null : List.of(deptId), size);
    }

    @Override
    public List<IcuVO.AdmissionVO> pendingAdmissionsForIcu(Integer limit) {
        int size = limit == null || limit <= 0 || limit > 200 ? 100 : limit;
        // 待入科队列按授权病区收口：能看到几条，取决于本位科室绑了哪些 ICU 病区
        return bizIcuStayMapper.selectPendingAdmissions(scopedWardIds(null), size);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IcuVO.StayVO stayUpsert(IcuStayUpsertDTO dto) {
        IcuVO.AdmissionVO admission = bizIcuStayMapper.selectAdmissionSnapshot(dto.getAdmissionId());
        if (admission == null) {
            throw new BusinessException("入院记录不存在");
        }
        if (!Objects.equals(admission.getAdmitStatus(), AdmitStatusEnum.IN_HOSPITAL.getCode())) {
            throw new BusinessException("患者已出院，不能办理 ICU 入科");
        }
        if (dto.getInTime().isAfter(TimeUtil.nowSeconds())) {
            throw new BusinessException("入科时间不能晚于当前时间");
        }
        if (admission.getAdmitTime() != null && dto.getInTime().isBefore(admission.getAdmitTime())) {
            throw new BusinessException("入科时间不能早于入院时间");
        }
        // 码值白名单已由 DTO @AllowedValues 收口（web 入口 400）
        Integer careLevel = dto.getCareLevel();
        assertGcs(dto.getInGcs());
        IcuVO.BedVO bed = requireIcuBed(dto.getBedId());
        // 数据权限：入科目标病区折算科室判（B 类，越权病区直接拒绝）
        assertWardAccessible(bed.getWardId());
        SysBed bedRow = sysBedMapper.selectById(bed.getBedId());
        if (bedRow == null) {
            throw new BusinessException("床位不存在");
        }
        // 床位占用以 sys_bed 为准（入科/转科都会占床）：除本人当前所在床外，占用中的床不能再入科
        if (Objects.equals(bedRow.getBedStatus(), BedStatusEnum.OCCUPIED.getCode())
                && !Objects.equals(bedRow.getPatientId(), admission.getPatientId())) {
            throw new BusinessException("床位 " + bed.getBedNo() + " 已被其他患者占用，请选择空闲 ICU 床");
        }

        BizIcuStay stay;
        if (dto.getId() == null) {
            if (bizIcuStayMapper.countActiveByAdmission(dto.getAdmissionId()) > 0) {
                throw new BusinessException("该次住院已有在科记录（一次住院同时仅一条）");
            }
            if (bizIcuStayMapper.countActiveByBed(bed.getBedId(), null) > 0) {
                throw new BusinessException("床位 " + bed.getBedNo() + " 已有在科患者，请先安排出科或换床");
            }
            CurrentUser operatorUser = UserUtils.getCurrentUser();
            if (operatorUser == null) {
                throw new BusinessException("当前用户信息不存在");
            }
            // 串联：先把患者从原病区转入 ICU（转科单 + 停长期医嘱 + 换床 + 入院归属 + 回写转科病历），再落 ICU 在科记录
            inpatientTransferService.enterIcu(admission.getAdmissionId(), bed.getBedId(), TimeUtil.toSeconds(dto.getInTime()),
                    TextUtil.hasText(dto.getInDiag()) ? "ICU 入科：" + dto.getInDiag() : "ICU 入科",
                    dto.getRemark());
            stay = new BizIcuStay();
            stay.setStayNo(redisSequenceService.generateIcuStayNo());
            stay.setAdmissionId(admission.getAdmissionId());
            stay.setPatientId(admission.getPatientId());
            stay.setStatus(IcuStayStatusEnum.IN.getCode());
            stay.setMonitorCount(0);
            stay.setInBy(operatorUser.getRealName());
            stay.setFromDeptId(admission.getDeptId());
            stay.setFromDeptName(admission.getDeptName());
        } else {
            stay = requireActiveStay(dto.getId());
            if (!Objects.equals(stay.getAdmissionId(), dto.getAdmissionId())) {
                throw new BusinessException("入科记录不允许改挂到另一次住院");
            }
            if (!Objects.equals(stay.getBedId(), bed.getBedId())) {
                if (bizIcuStayMapper.countActiveByBed(bed.getBedId(), stay.getId()) > 0) {
                    throw new BusinessException("床位 " + bed.getBedNo() + " 已有在科患者，请换床");
                }
                // 在 ICU 内换床：占新床、放旧床、同步入院归属床位（来源科室保持入科时的历史快照）
                icuStaySyncSupport.occupyBed(bedRow, admission.getPatientId());
                icuStaySyncSupport.releaseBed(stay.getBedId());
                BizAdmission admissionRow = bizAdmissionMapper.selectById(admission.getAdmissionId());
                if (admissionRow != null) {
                    admissionRow.setWardId(bed.getWardId());
                    admissionRow.setBedId(bed.getBedId());
                    bizAdmissionMapper.updateById(admissionRow);
                }
            }
        }
        stay.setPatientNo(admission.getPatientNo());
        stay.setPatientName(admission.getPatientName());
        stay.setWardId(bed.getWardId());
        stay.setWardName(bed.getWardName());
        stay.setBedId(bed.getBedId());
        stay.setBedNo(bed.getBedNo());
        stay.setCareLevel(careLevel);
        stay.setInTime(TimeUtil.toSeconds(dto.getInTime()));
        stay.setInDiag(TextUtil.cutToNull(dto.getInDiag(), DIAG_MAX));
        stay.setInGcs(dto.getInGcs());
        stay.setRemark(TextUtil.cutToNull(dto.getRemark(), DIAG_MAX * 2));
        saveStay(stay);
        return stayGetById(stay.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IcuVO.StayVO stayOut(IcuStayOutDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizIcuStay stay = requireActiveStay(dto.getId());
        assertWardAccessible(stay.getWardId());
        LocalDateTime outTime = TimeUtil.toSeconds(dto.getOutTime());
        if (outTime.isAfter(TimeUtil.nowSeconds())) {
            throw new BusinessException("出科时间不能晚于当前时间");
        }
        if (outTime.isBefore(stay.getInTime())) {
            throw new BusinessException("出科时间不能早于入科时间");
        }
        // 码值白名单已由 DTO @AllowedValues 收口（web 入口 400），这里保留 dest 供后续条件分支使用
        Integer dest = dto.getOutDest();
        // ①条件必填：只有转院/死亡/自动离院这三种去向才必填转归说明，@NotBlank 会把普通转科挡成 400
        if ((dest == IcuOutDestEnum.TRANSFER_HOSPITAL.getCode()
                || dest == IcuOutDestEnum.DEATH.getCode()
                || dest == IcuOutDestEnum.SELF_DISCHARGE.getCode())
                && !TextUtil.hasText(dto.getOutReason())) {
            throw new BusinessException("转院/死亡/自动离院必须填写转归说明");
        }
        assertGcs(dto.getOutGcs());
        boolean backToWard = dest == IcuOutDestEnum.NORMAL_WARD.getCode()
                || dest == IcuOutDestEnum.SPECIAL_WARD.getCode();
        if (backToWard) {
            // ①条件必填：转普通/专科病房须指定接收床位，才能把患者接回病区
            if (dto.getToBedId() == null) {
                throw new BusinessException("去向为普通病房/专科病房时必须选择转入病区床位");
            }
            SysBed toBed = sysBedMapper.selectById(dto.getToBedId());
            if (toBed == null) {
                throw new BusinessException("转入床位不存在");
            }
            if (BedTypeEnum.ICU.getCode().equals(toBed.getBedType())) {
                throw new BusinessException("ICU 转出去向不能选择 ICU 床位（ICU 内换床不走出科）");
            }
            if (!Objects.equals(BedStatusEnum.FREE.getCode(), toBed.getBedStatus())) {
                throw new BusinessException("转入床位「" + toBed.getBedNo() + "」当前不可用（"
                        + BedStatusEnum.getLabelOrUnknown(toBed.getBedStatus()) + "）");
            }
            // 串联：写「ICU转出」转科单 + 停 ICU 长期医嘱 + 放 ICU 床/占目标床 + 改入院归属 + 病案首页 + 回写转科记录
            inpatientTransferService.exitIcu(stay.getAdmissionId(), toBed.getBedId(), outTime,
                    TextUtil.hasText(dto.getOutReason()) ? dto.getOutReason()
                            : "ICU 出科转" + IcuOutDestEnum.getLabel(dest), null);
        } else {
            // 转院/死亡/自动离院＝患者离院，住院必须已办理出院登记（离院方式按转归选择），否则会留下
            // 「在院却无 ICU 在科记录」的幽灵患者，床位也会被下一次占用的人撞车
            if (dest == IcuOutDestEnum.TRANSFER_HOSPITAL.getCode()
                    || dest == IcuOutDestEnum.DEATH.getCode()
                    || dest == IcuOutDestEnum.SELF_DISCHARGE.getCode()) {
                BizAdmission admission = bizAdmissionMapper.selectById(stay.getAdmissionId());
                if (admission != null && Objects.equals(AdmitStatusEnum.IN_HOSPITAL.getCode(), admission.getAdmitStatus())) {
                    throw new BusinessException("去向为「" + IcuOutDestEnum.getLabel(dest)
                            + "」时，请先在住院管理办理出院登记（离院方式按转归选择），再登记 ICU 出科");
                }
            }
            // 转手术室（仍在院，手术结束后另走下转/回科）：只放 ICU 床，入院归属仍留 ICU 科室
            icuStaySyncSupport.releaseBed(stay.getBedId());
        }
        // 出科登记（终态；出科后监护记录封账）
        icuStaySyncSupport.closeStay(stay, dest, outTime, dto.getOutReason(), dto.getOutGcs(), operatorUser.getRealName());
        return stayGetById(stay.getId());
    }

    @Override
    public List<IcuVO.BedVO> bedBoard(Long wardId) {
        if (wardId != null) {
            assertWardAccessible(wardId);
        }
        return bizIcuStayMapper.selectBedBoard(wardId, scopedWardIds(wardId));
    }

    @Override
    public PageResult<IcuVO.MonitorVO> monitorListPage(IcuMonitorPageQueryDTO query) {
        Page<IcuVO.MonitorVO> page = new Page<>(query.getPageNum(), query.getPageSize());
        if (query.getStayId() != null) {
            assertWardAccessible(requireStay(query.getStayId()).getWardId());
        }
        List<IcuVO.MonitorVO> records = bizIcuMonitorMapper.selectMonitorPage(page, query.getStayId(),
                query.getStartDate(), query.getEndDate(), scopedWardIds(null));
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public List<IcuVO.MonitorVO> monitorTrend(Long stayId, Integer hours) {
        BizIcuStay stay = requireStay(stayId);
        assertWardAccessible(stay.getWardId());
        LocalDateTime since = hours == null || hours <= 0 ? null : TimeUtil.nowSeconds().minusHours(hours);
        return bizIcuMonitorMapper.selectMonitorTrend(stayId, since, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IcuVO.MonitorVO monitorUpsert(IcuMonitorUpsertDTO dto) {
        BizIcuStay stay = requireStay(dto.getStayId());
        assertWardAccessible(stay.getWardId());
        if (stay.getStatus() != IcuStayStatusEnum.IN.getCode()) {
            throw new BusinessException("患者已出科，监护记录已封账，不能再登记");
        }
        LocalDateTime recordTime = TimeUtil.toSeconds(dto.getRecordTime());
        if (recordTime.isAfter(TimeUtil.nowSeconds())) {
            throw new BusinessException("记录时刻不能晚于当前时间");
        }
        if (recordTime.isBefore(stay.getInTime())) {
            throw new BusinessException("记录时刻不能早于入科时间");
        }
        if (bizIcuMonitorMapper.countAtTime(stay.getId(), recordTime, dto.getId()) > 0) {
            throw new BusinessException("该时刻已有监护记录，请核对记录时刻");
        }
        Integer gcsTotal = resolveGcsTotal(dto);
        if (dto.getSpo2() != null && (dto.getSpo2() < 0 || dto.getSpo2() > 100)) {
            throw new BusinessException("SpO2 应在 0~100 之间");
        }
        if (dto.getFio2() != null && (dto.getFio2() < 21 || dto.getFio2() > 100)) {
            throw new BusinessException("FiO2 应在 21~100 之间");
        }

        BizIcuMonitor monitor;
        if (dto.getId() == null) {
            monitor = new BizIcuMonitor();
            monitor.setStayId(stay.getId());
            CurrentUser operatorUser = UserUtils.getCurrentUser();
            if (operatorUser == null) {
                throw new BusinessException("当前用户信息不存在");
            }
            monitor.setRecorderId(operatorUser.getEmployeeId());
            monitor.setRecorderName(operatorUser.getRealName());
        } else {
            monitor = bizIcuMonitorMapper.selectById(dto.getId());
            if (monitor == null) {
                throw new BusinessException("监护记录不存在或已删除");
            }
            if (!Objects.equals(monitor.getStayId(), stay.getId())) {
                throw new BusinessException("监护记录不允许改挂到另一次入科");
            }
        }
        monitor.setRecordTime(recordTime);
        monitor.setRecordDate(recordTime.toLocalDate());
        monitor.setTemperature(dto.getTemperature());
        monitor.setPulse(dto.getPulse());
        monitor.setRespiratory(dto.getRespiratory());
        monitor.setSbp(dto.getSbp());
        monitor.setDbp(dto.getDbp());
        monitor.setSpo2(dto.getSpo2());
        monitor.setGcsEye(dto.getGcsEye());
        monitor.setGcsVerbal(dto.getGcsVerbal());
        monitor.setGcsMotor(dto.getGcsMotor());
        monitor.setGcsTotal(gcsTotal);
        monitor.setPupil(TextUtil.cutToNull(dto.getPupil(), 128));
        monitor.setCvp(dto.getCvp());
        monitor.setVentMode(dto.getVentMode());
        monitor.setFio2(dto.getFio2());
        monitor.setPeep(dto.getPeep());
        monitor.setIntakeMl(dto.getIntakeMl());
        monitor.setOutputMl(dto.getOutputMl());
        monitor.setFluidBalance(balance(dto.getIntakeMl(), dto.getOutputMl()));
        monitor.setUrineMl(dto.getUrineMl());
        monitor.setHasAirway(flag(dto.getHasAirway()));
        monitor.setHasCvc(flag(dto.getHasCvc()));
        monitor.setHasArterial(flag(dto.getHasArterial()));
        monitor.setHasCatheter(flag(dto.getHasCatheter()));
        monitor.setHasDrain(flag(dto.getHasDrain()));
        monitor.setConditionDesc(TextUtil.cutToNull(dto.getConditionDesc(), DESC_MAX));
        monitor.setHandling(TextUtil.cutToNull(dto.getHandling(), DESC_MAX));
        monitor.setRemark(TextUtil.cutToNull(dto.getRemark(), DIAG_MAX * 2));
        boolean ok = monitor.getId() == null ? bizIcuMonitorMapper.insert(monitor) > 0 : bizIcuMonitorMapper.updateById(monitor) > 0;
        if (!ok) {
            throw new BusinessException("监护记录保存失败");
        }
        refreshMonitorCount(stay.getId());
        return bizIcuMonitorMapper.selectMonitorById(monitor.getId());
    }

    @Override
    public IcuVO.StatsVO stats(LocalDate startDate, LocalDate endDate, Integer lagHours) {
        // 最长统计窗口 30 天，超出就按 end 往前推 30 天，返回体里的 startDate 回显实际口径
        LocalDate end = endDate == null ? LocalDate.now() : endDate;
        LocalDate earliest = end.minusDays(29);
        LocalDate start = startDate == null || startDate.isBefore(earliest) ? earliest : startDate;
        List<Long> wardIds = scopedWardIds(null);
        List<Long> deptIds = deptScopeService.scopedDeptIds(null);
        IcuVO.StatsVO stats = bizIcuStayMapper.selectRangeSummary(TimeUtil.dayStart(start), TimeUtil.dayEnd(end), wardIds);
        if (stats == null) {
            stats = new IcuVO.StatsVO();
        }
        stats.setStartDate(start);
        stats.setEndDate(end);
        int inCount = bizIcuStayMapper.countInDept(wardIds);
        int bedTotal = bizIcuMonitorMapper.countIcuBeds(deptIds);
        stats.setInCount(inCount);
        stats.setBedTotal(bedTotal);
        stats.setBedUseRate(bedTotal == 0 ? null
                : BigDecimal.valueOf(inCount).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(bedTotal), 1, RoundingMode.HALF_UP));
        stats.setMonitorTotalRange(bizIcuMonitorMapper.countRange(TimeUtil.dayStart(start), TimeUtil.dayEnd(end), wardIds));
        int stays = NumUtil.orDefault(stats.getInCountRange(), 0) + NumUtil.orDefault(stats.getOutCountRange(), 0);
        stats.setMonitorsPerStay(stays == 0 ? null
                : BigDecimal.valueOf(NumUtil.orDefault(stats.getMonitorTotalRange(), 0))
                .divide(BigDecimal.valueOf(stays), 2, RoundingMode.HALF_UP));
        stats.setCareLevels(bizIcuStayMapper.selectCareLevelBoard(wardIds));
        stats.setVentModes(bizIcuMonitorMapper.selectLatestVentModes(wardIds));
        IcuVO.StatsVO tubes = bizIcuMonitorMapper.selectTubeSummary(wardIds);
        if (tubes == null) {
            // 在科患者一条监护记录都没有时 SUM() 出全 NULL 行，MyBatis 返回 null 对象；
            // 带管人数是护理质量口径的计数，出参要 0 而不是 null（前端卡片直接渲染）
            tubes = new IcuVO.StatsVO();
        }
        stats.setAirwayCount(NumUtil.orDefault(tubes.getAirwayCount(), 0));
        stats.setCvcCount(NumUtil.orDefault(tubes.getCvcCount(), 0));
        stats.setArterialCount(NumUtil.orDefault(tubes.getArterialCount(), 0));
        stats.setCatheterCount(NumUtil.orDefault(tubes.getCatheterCount(), 0));
        stats.setDrainCount(NumUtil.orDefault(tubes.getDrainCount(), 0));
        stats.setMonitorLagCount(bizIcuStayMapper.countMonitorLag(lagHours == null || lagHours <= 0 ? 6 : lagHours, wardIds));
        return stats;
    }

    private IcuVO.BedVO requireIcuBed(Long bedId) {
        IcuVO.BedVO bed = bizIcuStayMapper.selectBedSnapshot(bedId);
        if (bed == null) {
            throw new BusinessException("床位不存在或已停用");
        }
        if (!"ICU".equals(bed.getBedType())) {
            throw new BusinessException("床位 " + bed.getBedNo() + " 不是 ICU 床，不能办理入科");
        }
        if (Objects.equals(bed.getBedStatus(), 0)) {
            throw new BusinessException("床位 " + bed.getBedNo() + " 已停用，请先在床位管理中启用");
        }
        return bed;
    }

    private BizIcuStay requireStay(Long id) {
        BizIcuStay stay = bizIcuStayMapper.selectById(id);
        if (stay == null) {
            throw new BusinessException("入科记录不存在或已删除");
        }
        return stay;
    }

    private BizIcuStay requireActiveStay(Long id) {
        BizIcuStay stay = requireStay(id);
        if (stay.getStatus() != IcuStayStatusEnum.IN.getCode()) {
            throw new BusinessException("该患者已出科，记录为终态不能再修改");
        }
        return stay;
    }

    private void saveStay(BizIcuStay stay) {
        boolean ok = stay.getId() == null ? bizIcuStayMapper.insert(stay) > 0 : bizIcuStayMapper.updateById(stay) > 0;
        if (!ok) {
            throw new BusinessException("入科记录保存失败");
        }
    }

    private void refreshMonitorCount(Long stayId) {
        BizIcuStay stay = bizIcuStayMapper.selectById(stayId);
        if (stay == null) {
            return;
        }
        stay.setMonitorCount(bizIcuMonitorMapper.countByStay(stayId));
        bizIcuStayMapper.updateById(stay);
    }

    /**
     * GCS 三项要么全空（未评估），要么全填；总分由服务端求和，不接收前端传值。
     */
    private Integer resolveGcsTotal(IcuMonitorUpsertDTO dto) {
        int filled = (dto.getGcsEye() == null ? 0 : 1) + (dto.getGcsVerbal() == null ? 0 : 1) + (dto.getGcsMotor() == null ? 0 : 1);
        if (filled == 0) {
            return null;
        }
        // ①条件必填：GCS 三项要么全空（本轮未评估）要么全填，@NotNull 会堵死"未评估"这条合法路径
        if (filled < 3) {
            throw new BusinessException("GCS 需同时填写睁眼、语言、运动三项");
        }
        if (dto.getGcsEye() < 1 || dto.getGcsEye() > 4
                || dto.getGcsVerbal() < 1 || dto.getGcsVerbal() > 5
                || dto.getGcsMotor() < 1 || dto.getGcsMotor() > 6) {
            throw new BusinessException("GCS 分项超出范围（睁眼1~4、语言1~5、运动1~6）");
        }
        return dto.getGcsEye() + dto.getGcsVerbal() + dto.getGcsMotor();
    }

    // 数据权限

    /**
     * 病区数据权限（ward_id 是 sys_ward 主键不是科室ID，须经 sys_ward.dept_id 折算后再判）
     */
    private void assertWardAccessible(Long wardId) {
        if (wardId == null) {
            return;
        }
        deptScopeService.assertDeptAccessible(bizIcuStayMapper.selectWardDeptId(wardId));
    }

    /**
     * null=不限病区；非空=授权科室折算出的病区集合（空集合一律当配置缺失拒掉，IN () 是语法错误）
     */
    private List<Long> scopedWardIds(Long requestedWardId) {
        if (requestedWardId != null) {
            assertWardAccessible(requestedWardId);
            return List.of(requestedWardId);
        }
        Set<Long> allowed = deptScopeService.allowedDeptIds();
        if (allowed == null) {
            return null;
        }
        if (allowed.isEmpty()) {
            throw new BusinessException("当前岗位未绑定任何科室，无法查看相关数据");
        }
        List<Long> wardIds = bizIcuStayMapper.selectWardIdsByDeptIds(List.copyOf(allowed));
        if (wardIds.isEmpty()) {
            throw new BusinessException("当前岗位授权科室下没有绑定的病区，无法查看相关数据");
        }
        return wardIds;
    }

}
