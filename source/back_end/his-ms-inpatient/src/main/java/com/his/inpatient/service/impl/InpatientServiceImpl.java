package com.his.inpatient.service.impl;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.spi.vo.SettlementStateVO;
import com.his.spi.vo.IcdStdResolveVO;
import com.his.spi.service.ChargeFacadeService;
import com.his.spi.service.ClinicalVetoService;
import com.his.spi.service.DrgGroupFacadeService;
import com.his.spi.dto.ClinicalFactCheckDTO;
import com.his.spi.vo.ClinicalRuleHitVO;
import com.his.common.constant.DictTypeConst;
import com.his.common.constant.InpatientOpsRoleConst;
import com.his.common.enums.AdmissionOrderStatusEnum;
import com.his.common.enums.AdmitStatusEnum;
import com.his.common.enums.BedAllocateStatusEnum;
import com.his.common.enums.BedWaitStatusEnum;
import com.his.common.enums.BillStatusEnum;
import com.his.common.enums.BillTypeEnum;
import com.his.common.enums.EncounterTypeEnum;
import com.his.common.enums.IcdCodeKindEnum;
import com.his.common.enums.InpatientPatientScopeEnum;
import com.his.common.enums.InpatientSettleStatusEnum;
import com.his.common.enums.InsuranceMedTypeEnum;
import com.his.common.enums.InpatientRecordTypeEnum;
import com.his.common.enums.QcRuleEncounterEnum;
import com.his.common.enums.QcRuleStageEnum;
import com.his.common.enums.QcSeverityEnum;
import com.his.common.exception.BusinessException;
import com.his.spi.service.RedisSequenceService;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.common.support.WardAdmissionPolicy;
import com.his.inpatient.dto.*;
import com.his.spi.dto.InpatientAdmitDTO;
import com.his.inpatient.entity.*;
import com.his.common.enums.BedStatusEnum;
import com.his.common.enums.BedTypeEnum;
import com.his.common.enums.DischargeWayEnum;
import com.his.common.enums.PrintBizTypeEnum;
import com.his.common.enums.SummaryStatusEnum;
import com.his.common.enums.YesOrNoEnum;
import com.his.spi.dto.PrintRecordSaveDTO;
import com.his.spi.service.PrintRecordFacadeService;
import com.his.spi.service.PatientFacadeService;
import com.his.spi.service.PatientVisitFacadeService;
import com.his.spi.vo.PatientMasterVO;
import com.his.spi.vo.InsuredVerifyVO;
import com.his.inpatient.mapper.*;
import com.his.inpatient.service.DeathCertificateService;
import com.his.inpatient.service.DischargeAssessmentService;
import com.his.inpatient.service.BedTeamService;
import com.his.inpatient.service.InpatientService;
import com.his.inpatient.service.PatientDeathStatusService;
import com.his.inpatient.support.SummaryOperationSeq;
import com.his.inpatient.support.InpatientTransferConst;
import com.his.inpatient.support.BedScopeOptions;
import com.his.inpatient.vo.*;
import com.his.spi.vo.BedVO;
import com.his.spi.vo.WardVO;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.BizTypeEnum;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.MedSubjectFacadeService;
import com.his.spi.service.DictCacheService;
import com.his.spi.service.SysMessageService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.service.MedicalTechFacadeService;
import com.his.spi.service.AdmissionTeamBindFacadeService;
import com.his.spi.service.WardDutyQueryFacadeService;
import com.his.inpatient.support.InpatientCareAuthSupport;
import com.his.spi.dto.AdmissionTeamBindDTO;
import com.his.spi.vo.EmployeeBriefVO;
import com.his.spi.vo.DeptBriefVO;
import com.his.spi.vo.AiReportVO;
import com.his.spi.vo.Icd10BriefVO;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 住院管理实现（第 1 期）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InpatientServiceImpl extends ServiceImpl<BizInpatientSummaryMapper, BizInpatientSummary> implements InpatientService {

    private final RedisSequenceService redisSequenceService;
    private final DeptScopeService deptScopeService;
    private final WardDutyQueryFacadeService wardDutyQueryFacadeService;
    private final InpatientCareAuthSupport inpatientCareAuthSupport;

    private final BizAdmissionMapper bizAdmissionMapper;

    private final BizDischargeMapper bizDischargeMapper;

    private final SysBedMapper sysBedMapper;

    private final BedMapMapper bedMapMapper;

    private final PatientFacadeService patientFacadeService;

    private final SystemFacadeService systemFacadeService;

    private final MedicalTechFacadeService medicalTechFacadeService;

    private final PatientVisitFacadeService patientVisitFacadeService;

    private final BizInpatientSummaryMapper bizInpatientSummaryMapper;

    private final BizInpatientDiagnosisMapper bizInpatientDiagnosisMapper;

    private final BizInpatientOperationMapper bizInpatientOperationMapper;

    private final BizAdmissionOrderMapper bizAdmissionOrderMapper;

    private final BizBedWaitMapper bizBedWaitMapper;

    private final BedCenterMapper bedCenterMapper;

    private final SysMessageService sysMessageService;
    private final DeathCertificateService deathCertificateService;

    /**
     * 死亡事实 → 患者主索引（死亡离院时立即打标，不必等证明签发）
     */
    private final PatientDeathStatusService patientDeathStatusService;

    /**
     * DRG 入组窄端口：首页保存后重跑入组（已出院才生效，见端口 javadoc）
     */
    private final DrgGroupFacadeService drgGroupFacadeService;

    private final DischargeAssessmentService dischargeAssessmentService;

    private final BizInpatientRecordMapper bizInpatientRecordMapper;

    private final BizDischargeHandoverMapper bizDischargeHandoverMapper;

    private final BedTeamService bedTeamService;

    private final AdmissionTeamBindFacadeService admissionTeamBindFacadeService;

    /**
     * 出院评估门闩：默认开。关掉只给老数据或抢救场景用，且出院备注必须留痕，不能静默放行。
     */
    @Value("${his.discharge.require-assessment:true}")
    private boolean requireAssessment;

    private final DictCacheService dictCacheService;

    private final PrintRecordFacadeService printRecordFacadeService;

    /**
     * 住院结算状态端口（实现在 his-charge）
     */
    private final ChargeFacadeService chargeFacadeService;

    /**
     * 临床规则否决端口（实现在 his-ms-clinical）：出院诊断的性别/年龄/科室/过敏一致性
     */
    private final ClinicalVetoService clinicalVetoService;

    /**
     * 诊疗科目映射端口（实现在 his-ms-platform）：病案首页上报要的是国家卫健委的科目代码，
     * 不是院内 dept_id，只能走端口折算，不能直接查平台模块的表。
     */
    private final MedSubjectFacadeService medSubjectFacadeService;

    /**
     * 时间精度统一到「秒」。
     *
     * <p>库表的时间列是 {@code DATETIME(0)}，MySQL 存进去时会<b>四舍五入</b>（不是截断）：
     * 写 {@code 21:52:44.824}，读出来是 {@code 21:52:45}。后果有两个，都是真踩过的：
     * <ol>
     *   <li>「出院时间不能早于入院时间」会误报——内存里 now() 还停在 44.8 秒，库里的入院时间却已经是 45 秒；</li>
     *   <li>住院天数在跨日边界上会多算一天（23:59:59.7 的入院被存成次日 00:00:00）。</li>
     * </ol>
     * 所以凡是会落库、又会被拿来比较的时间，一律先截到秒，保证「写进去的 = 读回来的」。
     */
    // 查询

    /**
     * 把系统侧的校验结论并进备注（原有备注在前，系统留痕在后，用「 | 」分隔）
     */
    private static String mergeRemark(String original, String note) {
        if (!TextUtil.hasText(note)) {
            return original;
        }
        if (!TextUtil.hasText(original)) {
            return note;
        }
        return original + " | " + note;
    }

    @Override
    public IPage<InpatientVO> listPage(InpatientPageQueryDTO query) {
        clearServerScope(query);
        return executeInpatientPage(query);
    }

    private void clearServerScope(InpatientPageQueryDTO query) {
        query.setScopeDeptIds(null);
        query.setDeptIds(null);
        query.setCareOnly(null);
        query.setCareDoctorId(null);
        query.setCareAdmissionIds(null);
    }

    private IPage<InpatientVO> executeInpatientPage(InpatientPageQueryDTO query) {
        // 科室数据权限收口（M6）：scopeDeptIds 是服务端专用字段，按登录态填充。
        // 传了 deptId → 越权直接拒绝；没传且受限 → 收敛到授权科室集合（不再是"不传=看全院"）。
        Long scopedDeptId = deptScopeService.resolveDeptId(query.getDeptId());
        if (scopedDeptId != null) {
            query.setDeptId(scopedDeptId);
        } else if (deptScopeService.isScoped()) {
            query.setScopeDeptIds(List.copyOf(deptScopeService.allowedDeptIds()));
        }
        Page<InpatientVO> page = new Page<>(query.getPageNum(), query.getPageSize());
        // count 不走那 7 个只为展示字段服务的 LEFT JOIN：MP 自动 count 会把 JOIN 原样带上，实测 700ms；轻量 count 50ms
        page.setSearchCount(false);
        page.setTotal(bizAdmissionMapper.countInpatient(query));
        if (page.getTotal() == 0) {
            page.setRecords(new ArrayList<>());
            return page;
        }
        IPage<InpatientVO> result = bizAdmissionMapper.selectInpatientPage(page, query);

        LocalDateTime now = LocalDateTime.now();
        for (InpatientVO vo : result.getRecords()) {
            if (Objects.equals(AdmitStatusEnum.IN_HOSPITAL.getCode(), vo.getAdmitStatus())) {
                // 在院：天数按「至今」实时算，不能用首页里那个出院时才算出来的值
                vo.setInpatientDays(calcInpatientDays(vo.getAdmitTime(), now));
            } else if (vo.getInpatientDays() == null) {
                vo.setInpatientDays(calcInpatientDays(vo.getAdmitTime(), vo.getDischargeTime()));
            }
        }
        return result;
    }

    @Override
    public IPage<InpatientVO> listMyDeptPage(InpatientPageQueryDTO query) {
        clearServerScope(query);

        // 住院处/全院角色保留原有全院查询能力；科室、医师岗位再按岗位收口。
        if (!deptScopeService.isScoped()) {
            return executeInpatientPage(query);
        }

        CurrentUser user = UserUtils.getCurrentUser();
        Long deptId = user == null ? null : user.getDeptId();
        if (deptId == null) {
            // fail-closed：没有科室就无法划定"本科室"，宁可报错也不能退化成全院列表
            throw new BusinessException("当前账号未绑定科室，无法查看本科室在院患者，请在系统管理中维护所属科室");
        }

        String role = user.getCurrentRole();
        boolean chief = InpatientOpsRoleConst.CHIEF_DOCTOR.equals(role);
        boolean nurse = InpatientOpsRoleConst.BED_OPS_ROLES.contains(role);
        if (chief || nurse) {
            // 科主任默认看「我主管」，需要全科时由页面切到 DEPT：科主任本人管床少，
            // 一进站就把全科 20+ 患者铺满面，没法直达自己的人。
            if (chief && InpatientPatientScopeEnum.MINE == InpatientPatientScopeEnum.fromCode(query.getScope())) {
                Long employeeId = user.getEmployeeId();
                if (employeeId == null) {
                    throw new BusinessException("当前账号未绑定员工，无法查看主管患者");
                }
                query.setCareOnly(true);
                query.setCareDoctorId(employeeId);
                query.setCareAdmissionIds(wardDutyQueryFacadeService.listActiveAdmissionIdsByDoctor(employeeId));
                // 我主管 = 自己的患者，不能再叠加科室子树，否则跨科代管患者会被滤掉
                IPage<InpatientVO> mine = executeInpatientPage(query);
                inpatientCareAuthSupport.fillOrderWritable(mine.getRecords(), user);
                return mine;
            }
            // 科主任/护士站按科室子树（含子病区）看在院患者； wardId 仍可由页面病区筛选传入。
            Set<Long> deptIds = deptScopeService.descendantDeptIds(deptId);
            query.setDeptIds(deptIds.isEmpty() ? List.of(deptId) : List.copyOf(deptIds));
            IPage<InpatientVO> page = executeInpatientPage(query);
            if (chief) {
                inpatientCareAuthSupport.fillOrderWritable(page.getRecords(), user);
            }
            return page;
        }

        if (InpatientOpsRoleConst.DISCHARGE_ROLES.contains(role)) {
            Long employeeId = user.getEmployeeId();
            if (employeeId == null) {
                throw new BusinessException("当前账号未绑定员工，无法查看主管患者");
            }
            // 住院医生站和入出院管理的医师视角都默认是“我的/本医疗组”，不是科室全员；
            // 科室数据权限仍由 execute 收口，避免管床关系跨科时放大。
            query.setCareOnly(true);
            query.setCareDoctorId(employeeId);
            query.setCareAdmissionIds(wardDutyQueryFacadeService.listActiveAdmissionIdsByDoctor(employeeId));
            IPage<InpatientVO> page = executeInpatientPage(query);
            inpatientCareAuthSupport.fillOrderWritable(page.getRecords(), user);
            return page;
        }

        query.setDeptId(deptId);
        return executeInpatientPage(query);
    }

    // 入院登记

    @Override
    public InpatientDetailVO detail(Long admissionId) {
        InpatientDetailVO.AdmissionInfo info = bizAdmissionMapper.selectAdmissionInfo(admissionId);
        if (info == null) {
            throw new BusinessException("入院记录不存在");
        }
        if (Objects.equals(AdmitStatusEnum.IN_HOSPITAL.getCode(), info.getAdmitStatus())) {
            info.setInpatientDays(calcInpatientDays(info.getAdmitTime(), LocalDateTime.now()));
        }

        InpatientDetailVO vo = new InpatientDetailVO();
        vo.setAdmission(info);

        BizInpatientSummary summary = bizInpatientSummaryMapper.selectOne(new LambdaQueryWrapper<BizInpatientSummary>()
                .eq(BizInpatientSummary::getAdmissionId, admissionId));
        if (summary != null) {
            InpatientDetailVO.SummaryInfo si = new InpatientDetailVO.SummaryInfo();
            BeanUtils.copyProperties(summary, si);
            // 上报科目按「出院科室」折算；出院科室为空说明还没办出院，退回入院科室
            Long reportDeptId = summary.getDeptId() != null ? summary.getDeptId() : summary.getAdmitDeptId();
            si.setSubjectCode(medSubjectFacadeService.getPrimarySubjectCode(reportDeptId));
            si.setSubjectName(medSubjectFacadeService.getSubjectName(si.getSubjectCode()));
            vo.setSummary(si);
            vo.setSummaryStatusText(SummaryStatusEnum.getLabel(summary.getSummaryStatus()));
            if (info.getInpatientDays() == null) {
                info.setInpatientDays(summary.getInpatientDays());
            }
        } else {
            // 未生成首页不是「正常」，要如实说
            vo.setSummaryStatusText(SummaryStatusEnum.getLabel(null));
        }

        List<InpatientDetailVO.DiagnosisInfo> diagnoses = new ArrayList<>();
        for (BizInpatientDiagnosis d : bizInpatientDiagnosisMapper.selectList(new LambdaQueryWrapper<BizInpatientDiagnosis>()
                .eq(BizInpatientDiagnosis::getAdmissionId, admissionId)
                .orderByAsc(BizInpatientDiagnosis::getDiagType)
                .orderByAsc(BizInpatientDiagnosis::getSeqNo))) {
            InpatientDetailVO.DiagnosisInfo di = new InpatientDetailVO.DiagnosisInfo();
            BeanUtils.copyProperties(d, di);
            diagnoses.add(di);
        }
        vo.setDiagnoses(diagnoses);

        List<InpatientDetailVO.OperationInfo> operations = new ArrayList<>();
        for (BizInpatientOperation o : bizInpatientOperationMapper.selectList(new LambdaQueryWrapper<BizInpatientOperation>()
                .eq(BizInpatientOperation::getAdmissionId, admissionId)
                .orderByAsc(BizInpatientOperation::getSeqNo))) {
            InpatientDetailVO.OperationInfo oi = new InpatientDetailVO.OperationInfo();
            BeanUtils.copyProperties(o, oi);
            operations.add(oi);
        }
        vo.setOperations(operations);
        return vo;
    }

    @Override
    public DischargePrintMetaVO printMeta(Long admissionId) {
        BizAdmission admission = bizAdmissionMapper.selectById(admissionId);
        if (admission == null) {
            throw new BusinessException("入院记录不存在");
        }
        DischargePrintMetaVO vo = new DischargePrintMetaVO();
        vo.setAttendingDoctorId(admission.getAdmitDoctorId());
        EmployeeBriefVO doctor = systemFacadeService.findEmployee(admission.getAdmitDoctorId());
        if (doctor != null) {
            vo.setAttendingDoctorName(doctor.getEmpName());
        }
        vo.setAttendingDoctorSignature(systemFacadeService.getEmployeeSignImage(admission.getAdmitDoctorId()));

        // 只打印本次住院期间已发布的检查/检验报告；未发布的不进入患者纸质材料
        LocalDateTime end = admission.getDischargeTime() != null ? admission.getDischargeTime() : LocalDateTime.now();
        List<AiReportVO> reports = medicalTechFacadeService.listPublishedReports(
                admission.getPatientId(), admission.getAdmitTime(), end);
        vo.setReports(reports == null ? List.of() : reports);
        return vo;
    }

    // 住院腕带打印

    /** 腕带版式标识（写死在 250x30mm 渲染器里，不做模板表） */
    private static final String WRISTBAND_RENDER_CODE = "wristband_v1";

    /** 腕带纸张规格 */
    private static final String WRISTBAND_PAPER_SPEC = "250x30";

    @Override
    public WristbandVO getWristband(Long admissionId) {
        WristbandVO vo = bizAdmissionMapper.selectWristband(admissionId);
        if (vo == null) {
            throw new BusinessException("入院记录不存在");
        }
        vo.setPrintCount(printRecordFacadeService.countByBiz(PrintBizTypeEnum.WRISTBAND.getCode(), admissionId));
        vo.setRenderCode(WRISTBAND_RENDER_CODE);
        vo.setPaperSpec(WRISTBAND_PAPER_SPEC);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WristbandVO printWristband(WristbandPrintDTO dto) {
        WristbandVO vo = getWristband(dto.getAdmissionId());
        if (!Objects.equals(AdmitStatusEnum.IN_HOSPITAL.getCode(), vo.getAdmitStatus())) {
            throw new BusinessException("该患者已出院，不能打印腕带");
        }
        if (vo.getAdmissionNo() == null || vo.getAdmissionNo().isBlank()) {
            throw new BusinessException("该入院记录没有住院号，不能生成腕带条码");
        }

        PrintRecordSaveDTO saveDTO = new PrintRecordSaveDTO();
        saveDTO.setBizType(PrintBizTypeEnum.WRISTBAND.getCode());
        saveDTO.setBizId(dto.getAdmissionId());
        saveDTO.setCodeValue(vo.getAdmissionNo());
        saveDTO.setPatientId(vo.getPatientId());
        saveDTO.setPrintReason(dto.getPrintReason());
        saveDTO.setPrinterName(dto.getPrinterName());
        saveDTO.setRenderCode(WRISTBAND_RENDER_CODE);
        saveDTO.setPaperSpec(WRISTBAND_PAPER_SPEC);
        saveDTO.setSnapshotJson(wristbandSnapshot(vo));
        printRecordFacadeService.record(saveDTO);

        vo.setPrintCount(printRecordFacadeService.countByBiz(PrintBizTypeEnum.WRISTBAND.getCode(), dto.getAdmissionId()));
        return vo;
    }

    /**
     * 打印当时的字段快照（事后追溯「纸上印的是什么」，不随患者信息变更漂移）
     */
    private String wristbandSnapshot(WristbandVO vo) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("admissionNo", vo.getAdmissionNo());
        snapshot.put("patientName", vo.getPatientName());
        snapshot.put("gender", vo.getGender());
        snapshot.put("age", vo.getAge());
        snapshot.put("patientNo", vo.getPatientNo());
        snapshot.put("deptName", vo.getDeptName());
        snapshot.put("wardName", vo.getWardName());
        snapshot.put("bedNo", vo.getBedNo());
        snapshot.put("bloodType", vo.getBloodType());
        snapshot.put("allergyHistory", vo.getAllergyHistory());
        snapshot.put("admitTime", vo.getAdmitTime());
        snapshot.put("printedAt", LocalDateTime.now().toString());
        return JSONUtil.toJsonStr(snapshot);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long admit(InpatientAdmitDTO dto) {
        // C-非 web 入参：除 InpatientController 外还被 BedCenterServiceImpl:592、his-appoint BizEmergencyServiceImpl:495 以内部构造的 InpatientAdmitDTO 直调，Bean Validation 不覆盖，保留
        if (dto.getPatientId() == null) {
            throw new BusinessException("患者不能为空");
        }
        // C-非 web 入参：同上（病区）——非 web 直调路径无 @Valid，保留
        if (dto.getWardId() == null) {
            throw new BusinessException("病区不能为空");
        }
        // C-非 web 入参：同上（入院医生）——非 web 直调路径无 @Valid，保留。
        // 入院医生不再是硬性人工输入：带床位收治时按「床位包干医疗组」的主诊自动回填，
        // 入院处选完床就不必再从全科医生里挑一遍。没带床位（待床入院）或该床未包干才要求显式指定。
        if (dto.getAdmitDoctorId() == null) {
            BedTeamDefaultVO team = dto.getBedId() == null ? null : bedTeamService.resolveDefaultTeam(dto.getBedId());
            if (team == null || team.getDoctorId() == null) {
                throw new BusinessException(400, "入院医生不能为空（该床位未配置包干医疗组，请选择入院医生，或先到「医护包床」把床位包给医疗组）");
            }
            dto.setAdmitDoctorId(team.getDoctorId());
            log.info("[入院] 未指定入院医生，按床位 {} 包干组「{}」带出主诊 {}", dto.getBedId(), team.getGroupName(), team.getDoctorName());
        }
        // 床位不再必填（C-业务规则）：待床入院是真实场景，先登记在院，床位由病区/床位中心分床。
        // 传了床位仍按「存在 + 属本病区 + 空闲/预留锁定 + 科室一致」严格校验，不传就不占床。

        // 住院证（门诊转住院）
        // 有证 = 门诊转住院：入院途径由证的性质决定（必为门诊），不允许入院处手填；
        // 无证 = 直接入院（急诊 / 转院 / 其他），入院途径必须由调用方显式给出。
        BizAdmissionOrder order = null;
        if (dto.getAdmissionOrderId() != null) {
            order = requireAdmittable(dto.getAdmissionOrderId());
            if (!Objects.equals(order.getPatientId(), dto.getPatientId())) {
                throw new BusinessException("住院证与所选患者不一致（证上患者：" + order.getPatientName() + "）");
            }
            if (dto.getAdmitWay() != null && !Objects.equals(1, dto.getAdmitWay())) {
                log.warn("有住院证（门诊转住院）时忽略传入的入院途径 {}，强制为「门诊」", dto.getAdmitWay());
            }
        } else {
            // B-条件必填：仅无住院证（直接入院）分支才要求入院途径；有证时途径由性质决定，DTO 上的 @NotNull 会把合法的有证收治挡成 400，保留
            if (dto.getAdmitWay() == null) {
                throw new BusinessException("入院途径不能为空（病案首页必填项）");
            }
        }
        int admitWay = order != null ? 1 : dto.getAdmitWay();

        PatientMasterVO patient = patientFacadeService.getPatient(dto.getPatientId());
        if (patient == null) {
            throw new BusinessException("患者不存在");
        }
        // 已死亡患者不得再收治入院：判据是主索引死亡标志，与挂号同一口径
        if (Objects.equals(YesOrNoEnum.YES.getCode(), patient.getDeathFlag())) {
            throw new BusinessException("患者「" + patient.getPatientName() + "」已登记死亡"
                    + (patient.getDeathDate() == null ? "" : "（" + patient.getDeathDate().toLocalDate() + "）")
                    + "，不能办理入院");
        }
        if (bizAdmissionMapper.countInHospitalByPatient(dto.getPatientId()) > 0) {
            throw new BusinessException("该患者已有在院记录，不能重复办理入院");
        }

        // 入院参保核验：提前把参保状态落到入院记录上，后续统计才能区分自费与医保。
        // 查无参保、停保、平台不可用一律降级放行 —— 患者已经站在住院处了，不能被医保专线挡住。
        Integer insuredStatus = 0;
        String insuredType = null;
        String insuredMsg = null;
        LocalDateTime insuredAt = null;
        if (TextUtil.hasText(patient.getMedicalInsuranceNo()) || TextUtil.hasText(patient.getIdCard())) {
            insuredAt = TimeUtil.toSeconds(LocalDateTime.now());
            try {
                InsuredVerifyVO insured = chargeFacadeService.checkInsured(
                        patient.getMedicalInsuranceNo(), patient.getIdCard(), patient.getPatientName());
                if (insured == null) {
                    insuredStatus = 4;
                    insuredMsg = "医保平台不可用";
                } else if (!insured.isFound()) {
                    String msg = insured.getErrMsg();
                    // 远程通道把「平台不可用」也映射成 found=false，按文案前缀区分：
                    // 连接/回执/解析失败属"核验失败"（4），不能记成"查无参保"（2），否则统计里全是未参保。
                    boolean platformDown = msg != null && msg.startsWith("医保平台");
                    insuredStatus = platformDown ? 4 : 2;
                    // 核验说明只落业务结论：平台原文带 certno/psn_no 等报文参数（含身份证号），
                    // 落库后会在住院详情直接摊给窗口，既泄敏又没人看得懂。查无此人 = 本项目没有这条参保信息，留空。
                    insuredMsg = platformDown ? "医保平台不可用" : null;
                } else if (!insured.isActive()) {
                    insuredStatus = 3;
                    insuredMsg = "停保";
                } else {
                    insuredStatus = 1;
                    insuredType = insured.getInsuranceType();
                    // 1101 只说「人在保」，入院还要再查 2001：住院待遇是否成立、异地备案是否生效，
                    // 结果落在快照文案里，出院结算和病案统计都据此判断。
                    try {
                        InsuredVerifyVO treaty = chargeFacadeService.checkTreaty(
                                patient.getMedicalInsuranceNo(), patient.getIdCard(),
                                InsuranceMedTypeEnum.INPATIENT.getCode());
                        if (treaty != null) {
                            insuredMsg = treaty.getTreatyMsg();
                        }
                    } catch (Exception e) {
                        log.warn("[入院登记] 待遇检查失败，按自费放行 patientId={}：{}", dto.getPatientId(), e.getMessage());
                        insuredMsg = "待遇检查未完成";
                    }
                }
            } catch (Exception e) {
                insuredStatus = 4;
                insuredMsg = "医保平台不可用";
                log.warn("[入院登记] 参保核验失败，按自费放行 patientId={}：{}", dto.getPatientId(), e.getMessage());
            }
        } else {
            // 自费患者本就没有医保核验这件事，留空，不写「未做参保核验」这类占位文案
            insuredMsg = null;
        }
        if (insuredMsg != null && insuredMsg.length() > 200) {
            insuredMsg = insuredMsg.substring(0, 200);
        }

        SysBed bed = null;
        if (dto.getBedId() != null) {
            bed = sysBedMapper.selectById(dto.getBedId());
            if (bed == null) {
                throw new BusinessException("床位不存在");
            }
            if (!Objects.equals(bed.getWardId(), dto.getWardId())) {
                throw new BusinessException("所选床位不属于该病区");
            }
            // 床位可用性 = 「空闲」或「床位中心给本患者预留的锁定床」。
            // 第二个分支是床位服务中心能成立的前提：跨科调配会先把床锁给患者（3-锁定 + 挂 patient_id），
            // 这里若只认空闲，所有从床位中心走的收治都会被自己的预留挡在门外。
            // 锁定床必须挂着同一个患者才放行 —— 给别人预留的床依然进不来。
            boolean reservedForSelf = Objects.equals(BedStatusEnum.LOCKED.getCode(), bed.getBedStatus())
                    && Objects.equals(dto.getPatientId(), bed.getPatientId());
            if (!Objects.equals(BedStatusEnum.FREE.getCode(), bed.getBedStatus()) && !reservedForSelf) {
                throw new BusinessException("床位当前不可用（" + BedStatusEnum.getLabelOrUnknown(bed.getBedStatus()) + "），请选择空闲床位");
            }
        }

        WardVO ward = sysBedMapper.selectWardById(dto.getWardId());
        if (ward == null) {
            throw new BusinessException("病区不存在");
        }
        // 收治范围硬闸：儿科不收成人、新生儿只收 28 天以内、妇产只收女性。
        // 早前只在排床页面提示，接口直调（急诊收治、床位中心、仿真）会把成人写进儿科病案。
        WardAdmissionPolicy.assertAdmittable(ward.getWardName(), ward.getDeptName(),
                patient.getBirthDate(), patient.getGender());
        Long deptId = dto.getDeptId() != null ? dto.getDeptId() : ward.getDeptId();
        if (deptId == null) {
            throw new BusinessException("病区未绑定科室，无法确定入院科室");
        }
        if (bed != null && !Objects.equals(deptId, bed.getDeptId())) {
            throw new BusinessException("入院科室与床位所属科室不一致");
        }

        LocalDateTime admitTime = TimeUtil.toSeconds(dto.getAdmitTime() != null ? dto.getAdmitTime() : LocalDateTime.now());

        // 2401 入院办理：核验通过才向医保端建就医登记号；失败不阻断（患者已在住院处），记「待补」
        String mdtrtId = null;
        if (Integer.valueOf(1).equals(insuredStatus)) {
            try {
                mdtrtId = chargeFacadeService.admInpatient(patient.getMedicalInsuranceNo(), patient.getIdCard(),
                        patient.getPatientName(), admitTime, ward.getWardName(),
                        // 未分床时床位号给空：医保端不认编造的床号，分床后再补
                        bed == null ? null : bed.getBedNo(),
                        null, dto.getAdmitDiagnosisCode());
                String tail = mdtrtId != null ? "；医保已登记" : "；医保入院登记未成功（待补）";
                insuredMsg = (insuredMsg == null ? "参保正常" : insuredMsg) + tail;
                if (insuredMsg.length() > 200) {
                    insuredMsg = insuredMsg.substring(0, 200);
                }
            } catch (Exception e) {
                insuredMsg = TextUtil.cut((insuredMsg == null ? "" : insuredMsg + "；") + "医保入院登记未成功（待补）", 200);
                log.warn("[入院登记] 2401 入院办理异常，按待补放行 patientId={}：{}", dto.getPatientId(), e.getMessage());
            }
        }

        // 门诊线索：有证以证为准（证是那次门诊留下的凭据）
        Long registId = order != null ? order.getRegistId() : dto.getRegistId();
        String registNo = order != null ? order.getRegistNo() : dto.getRegistNo();

        BizAdmission admission = new BizAdmission();
        admission.setAdmissionNo(nextAdmissionNo());
        admission.setPatientId(dto.getPatientId());
        // 就诊次：第 1 期漏写这个字段，导致 visit_id 长期是悬空引用。本期补齐。
        admission.setVisitId(ensureVisit(dto.getPatientId(), registId));
        admission.setRegistId(registId);
        admission.setRegistNo(registNo);
        admission.setAdmissionOrderId(order != null ? order.getId() : null);
        admission.setDeptId(deptId);
        admission.setWardId(dto.getWardId());
        admission.setBedId(dto.getBedId());
        admission.setAdmitDoctorId(dto.getAdmitDoctorId());
        admission.setAdmitTime(admitTime);
        // 入院即兜底护理等级：床位图/排班/护理工时都按等级取数，空着会被读成「未评估」。
        // 默认三级（常规护理），来源记 1-默认兜底；护士长评定或护理记录带出后覆盖并改来源。
        admission.setNursingLevel(3);
        admission.setNursingLevelSource(1);
        admission.setNursingLevelTime(admitTime);
        admission.setAdmitWay(admitWay);
        admission.setDiagnosis(dto.getDiagnosis());
        admission.setAdmitDiagnosisCode(resolveAdmitDiagnosisCode(dto.getAdmitDiagnosisName(), dto.getAdmitDiagnosisCode()));
        admission.setAdmitDiagnosisName(dto.getAdmitDiagnosisName());
        admission.setAdmitStatus(AdmitStatusEnum.IN_HOSPITAL.getCode());
        admission.setInsuranceCheckStatus(insuredStatus);
        admission.setInsuranceType(insuredType);
        admission.setInsuranceCheckedAt(insuredAt);
        admission.setInsuranceCheckMsg(insuredMsg);
        admission.setMdtrtId(mdtrtId);
        admission.setRemark(dto.getRemark());
        bizAdmissionMapper.insert(admission);

        occupyBed(bed, dto.getPatientId(), dto.getWardId());
        createSummaryDraft(admission, patient, ward, bed);
        // 分床即按病区包床配置带出管床医师与责任护士（配置层 → 患者级关系）
        autoBindTeam(admission, bed, admitTime);

        // 收治回填必须放在最后：入院记录真的落库了，才把证置为已收治。
        // 顺序反了会出现"证说已收治、但入院记录不存在"的孤儿状态。
        if (order != null) {
            markAdmitted(order, admission.getAdmissionId(), deptId, admitTime);
            // 收治完成 → 站内信通知开证医生（admit，通知型）：医生开完证患者在办理，
            // 收进哪个病区哪张床医生必须知道。通知失败不回滚收治（try/catch，事务边界在业务动作）。
            notifyAdmitted(order, patient, ward, bed, admission.getAdmissionNo());
        }

        // 收治 → 等床队列收口（同一事务）。不做这一步，从入出院管理页直接收治的患者
        // 会在床位中心留下一条"还在等床"的幽灵记录，而他的床位已经是占用状态了。
        try {
            markAdmittedByPatient(dto.getPatientId(), admission.getAdmissionId(), admitTime);
        } catch (Exception e) {
            // 队列记账不是入院的条件：人已经住进来了，不能因为记账失败把整笔入院回滚掉
            log.warn("[入院登记] 回填床位排队队列失败 admissionNo={} patientId={}",
                    admission.getAdmissionNo(), dto.getPatientId(), e);
        }

        log.info("入院登记成功 admissionNo={} admissionId={} patientId={} bedId={} 住院证={} 挂号={} 就诊次={}",
                admission.getAdmissionNo(), admission.getAdmissionId(), dto.getPatientId(), dto.getBedId(),
                order == null ? "-" : order.getOrderNo(), registNo == null ? "-" : registNo, admission.getVisitId());
        return admission.getAdmissionId();
    }

    // 换床

    /**
     * 入院诊断只带了名称、没带编码时，按名称在 ICD-10 码表里做精确同名匹配补码。
     *
     * <p>只认同名，不做前缀/包含/相似匹配：编码要进病案首页主诊断、DRG 入组和医保结算清单，
     * 按「看起来差不多」的名字套一个码，比留空更难查；留空时出院预审会明确驳回，
     * 由临床补一个真诊断。同名多条时优先贯标码（codeStd=1），与开单页下拉排序同口径。
     *
     * @param name 入院诊断名称（可空）
     * @param code 已带过来的编码（非空直接沿用，不做二次解释）
     * @return 解析到的编码；名称为空或字典无同名条目时返回 null
     */
    private String resolveAdmitDiagnosisCode(String name, String code) {
        if (TextUtil.hasText(code)) {
            return code;
        }
        if (!TextUtil.hasText(name)) {
            return null;
        }
        String target = name.trim();
        Icd10BriefVO hit = null;
        for (Icd10BriefVO vo : systemFacadeService.searchIcd10(target, 30)) {
            if (!target.equals(vo.getIcdName() == null ? null : vo.getIcdName().trim())) {
                continue;
            }
            if (hit == null) {
                hit = vo;
                continue;
            }
            boolean hitStd = hit.getCodeStd() != null && hit.getCodeStd() == 1;
            boolean voStd = vo.getCodeStd() != null && vo.getCodeStd() == 1;
            if (voStd && !hitStd) {
                hit = vo;
            }
        }
        return hit == null ? null : hit.getIcdCode();
    }

    /**
     * 收治完成 → 站内信通知开证医生（bizType=admit，通知型：read_status 即闭环）。
     * <p>
     * 收件人 = 住院证 sourceDoctorId（开证医生本人，不是病区全员——病区护士站已有
     * 「本科室在院患者」一手列表，全员 fan-out 只会制造噪音）。通知失败只留 warn 日志，
     * 不回滚收治事务。
     */
    private void notifyAdmitted(BizAdmissionOrder order, PatientMasterVO patient, WardVO ward, SysBed bed, String admissionNo) {
        if (order.getSourceDoctorId() == null) {
            return;
        }
        try {
            String title = "患者已收治入院：" + patient.getPatientName();
            // 未分床也要能通知：这时讲「已入院、待分床」，不能编一个床号出来
            String bedText = bed == null ? "（待分床）"
                    : (bed.getBedNo() == null ? "（床号未记）" : bed.getBedNo() + "床");
            String content = String.format(
                    "您开具住院证（%s）的患者 %s 已办理入院，入住 %s%s，住院号 %s。",
                    order.getOrderNo(),
                    patient.getPatientName(),
                    ward.getWardName() == null ? "" : ward.getWardName(),
                    bedText,
                    admissionNo);
            InpatientAdmitNotifyPayloadVO payload = new InpatientAdmitNotifyPayloadVO();
            payload.setPatientName(patient.getPatientName());
            payload.setOrderNo(order.getOrderNo());
            payload.setWardName(ward.getWardName());
            payload.setBedNo(bed == null ? null : bed.getBedNo());
            payload.setAdmissionNo(admissionNo);
            String payloadJson = JSONUtil.toJsonStr(payload);
            sysMessageService.sendSystemMessage(order.getSourceDoctorId(), order.getSourceDoctorName(),
                    title, content, BizTypeEnum.ADMIT.getType(), order.getId(), "info", payloadJson, null);
        } catch (Exception ex) {
            log.warn("[入院登记] 收治通知发送失败 admissionNo={} sourceDoctorId={}",
                    admissionNo, order.getSourceDoctorId(), ex);
        }
    }

    // 出院办理

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void transfer(InpatientTransferDTO dto) {
        BizAdmission admission = bizAdmissionMapper.selectById(dto.getAdmissionId());
        if (admission == null) {
            throw new BusinessException("入院记录不存在");
        }
        if (!Objects.equals(AdmitStatusEnum.IN_HOSPITAL.getCode(), admission.getAdmitStatus())) {
            throw new BusinessException("该患者已出院，不能换床");
        }
        if (Objects.equals(admission.getBedId(), dto.getNewBedId())) {
            throw new BusinessException("目标床位与原床位相同");
        }
        SysBed newBed = sysBedMapper.selectById(dto.getNewBedId());
        if (newBed == null) {
            throw new BusinessException("目标床位不存在");
        }
        if (!Objects.equals(BedStatusEnum.FREE.getCode(), newBed.getBedStatus())) {
            throw new BusinessException("目标床位当前不可用（" + BedStatusEnum.getLabelOrUnknown(newBed.getBedStatus()) + "）");
        }
        if (!Objects.equals(newBed.getDeptId(), admission.getDeptId())) {
            throw new BusinessException("只能在本病区内换床；跨科室请走转科流程");
        }

        Long oldBedId = admission.getBedId();
        Long oldWardId = admission.getWardId();

        // 包床（主任医师责任制）与换床的交叉点：目标床位若挂在另一个医疗组下，
        // 换完就会出现「病人还挂在原组、床已经算到新组头上」——包床统计、责任划分两头对不上。
        // 待床转分床（oldBedId 为空）不算：那时主管医师本来就是入院处人工选的，包床配置只是补主诊组长。
        BedTeamDefaultVO targetTeam = bedTeamService.resolveDefaultTeam(newBed.getBedId());
        boolean crossTeam = oldBedId != null && oldBedId != 0L && isAcrossTeam(admission, targetTeam);
        String groupName = targetTeam == null || !TextUtil.hasText(targetTeam.getGroupName())
                ? "未分组" : targetTeam.getGroupName();
        if (crossTeam) {
            assertCanSwitchTeam(groupName);
            if (!TextUtil.hasText(dto.getReason())) {
                throw new BusinessException("跨医疗组换床会同步变更主管医师与责任护士，必须填写换床原因");
            }
            if (!Boolean.TRUE.equals(dto.getChangeTeam())) {
                throw new BusinessException(InpatientTransferConst.TEAM_CONFIRM_CODE,
                        "目标床位属于「" + groupName + "」（主诊 " + safeName(targetTeam.getDoctorName())
                                + "），与该患者当前主管医师不是同一医疗组。继续换床会同步把主管医师/责任护士改为该组，是否继续？");
            }
        }

        releaseBed(oldBedId);
        occupyBed(newBed, admission.getPatientId(), newBed.getWardId());

        admission.setBedId(newBed.getBedId());
        admission.setWardId(newBed.getWardId());
        if (crossTeam) {
            admission.setAdmitDoctorId(targetTeam.getDoctorId());
            admission.setRemark("换床转组（" + groupName + "）：" + dto.getReason());
        } else if (TextUtil.hasText(dto.getReason())) {
            admission.setRemark(dto.getReason());
        }
        bizAdmissionMapper.updateById(admission);

        if (!Objects.equals(oldWardId, newBed.getWardId())) {
            sysBedMapper.syncWardOccupied(oldWardId);
        }
        // 待床患者这次才分到床：按包床配置带出医护。普通换床不改责任 —— 病人跟组走，换床不换医生
        if (oldBedId == null || oldBedId == 0L) {
            autoBindTeam(admission, newBed, LocalDateTime.now());
        } else if (crossTeam) {
            switchTeam(admission, newBed, targetTeam, dto.getReason(), LocalDateTime.now());
        }
        log.info("换床成功 admissionId={} bedId {} -> {} crossTeam={}",
                dto.getAdmissionId(), oldBedId, dto.getNewBedId(), crossTeam);
    }

    /**
     * 目标床位是否属于另一个医疗组（只比主诊医师：包床配置里一个床位只落一个组）。
     */
    private boolean isAcrossTeam(BizAdmission admission, BedTeamDefaultVO team) {
        if (team == null || team.getDoctorId() == null || team.getDoctorId() == 0L) {
            return false;
        }
        Long currentDoctorId = admission.getAdmitDoctorId();
        if (currentDoctorId == null || currentDoctorId == 0L) {
            return false;
        }
        return !Objects.equals(currentDoctorId, team.getDoctorId());
    }

    /**
     * 跨组换床的岗位闸（与 Controller 的 BED_OPS_EXPR 叠加）。
     * 护士换床可以，替患者改主管医师不行 —— 与 PatientTeamRoles 的管床关系维护岗同一批人。
     */
    private void assertCanSwitchTeam(String groupName) {
        CurrentUser user = UserUtils.getCurrentUser();
        String role = user == null ? null : user.getCurrentRole();
        if (role == null || InpatientOpsRoleConst.TEAM_SWITCH_ROLES.contains(role)) {
            return;
        }
        throw new BusinessException("目标床位属于「" + groupName + "」，与该患者当前主管医师不是同一医疗组；"
                + "换床不能替患者改主管医师，请由医师或护士长在住院详情变更主管医师（转组）后再换床");
    }

    /**
     * 换床转组：旧组关系整体让位（留痕），按新组包床配置重建。
     */
    private void switchTeam(BizAdmission admission, SysBed bed, BedTeamDefaultVO team,
                            String reason, LocalDateTime effective) {
        if (team == null) {
            return;
        }
        try {
            AdmissionTeamBindDTO bind = new AdmissionTeamBindDTO();
            bind.setAdmissionId(admission.getAdmissionId());
            bind.setPatientId(admission.getPatientId());
            bind.setDeptId(admission.getDeptId());
            DeptBriefVO dept = admission.getDeptId() == null ? null
                    : systemFacadeService.findDepartment(admission.getDeptId());
            bind.setDeptName(dept == null ? "" : dept.getDeptName());
            bind.setWardId(bed.getWardId());
            bind.setBedId(bed.getBedId());
            // 换到该组的床 = 该组主诊医师成为本患者的主管医师（主管与主诊同一人，不重复建一条）
            bind.setAttendingDoctorId(team.getDoctorId());
            bind.setChiefDoctorId(team.getDoctorId());
            bind.setChargeNurseId(team.getNurseId());
            bind.setEffectiveTime(effective);
            bind.setRemark("换床转组：" + reason);
            admissionTeamBindFacadeService.switchTeam(bind);
        } catch (Exception e) {
            // 与 autoBindTeam 同口径：配置层/端口出错不把换床整笔回滚，床位已经换完
            log.warn("[换床转组] 重建管床团队失败 admissionId={}", admission.getAdmissionId(), e);
        }
    }

    /**
     * 出院开单权在临床：Controller 已按医师岗收口，这里再按归属收一道 ——
     * 主管医师本人可办，科主任可代办，别的医生的病人不能顺手开出院。
     */
    private void assertAttendingDoctor(BizAdmission admission) {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            return;
        }
        if (InpatientOpsRoleConst.CHIEF_DOCTOR.equals(user.getCurrentRole())) {
            return;
        }
        Long doctorId = admission.getAdmitDoctorId();
        if (doctorId == null || doctorId == 0L || user.getEmployeeId() == null) {
            return;
        }
        if (!Objects.equals(doctorId, user.getEmployeeId())) {
            throw new BusinessException(403, "只有该患者的主管医师（或科主任）可以办理出院；"
                    + "如需代办，请先在住院详情变更主管医师");
        }
    }

    private String safeName(String name) {
        return TextUtil.hasText(name) ? name : "未指定";
    }

    /**
     * 按病区包床配置带出管床团队（配置层 → 患者级关系）。
     * 配置层只是默认值，人工在住院详情改过的归属由端口侧「已有有效关系不覆盖」保护。
     */
    private void autoBindTeam(BizAdmission admission, SysBed bed, LocalDateTime effective) {
        if (admission == null || bed == null) {
            return;
        }
        try {
            BedTeamDefaultVO team = bedTeamService.resolveDefaultTeam(bed.getBedId());
            if (team == null) {
                return;
            }
            AdmissionTeamBindDTO bind = new AdmissionTeamBindDTO();
            bind.setAdmissionId(admission.getAdmissionId());
            bind.setPatientId(admission.getPatientId());
            bind.setDeptId(admission.getDeptId());
            DeptBriefVO dept = admission.getDeptId() == null ? null
                    : systemFacadeService.findDepartment(admission.getDeptId());
            bind.setDeptName(dept == null ? "" : dept.getDeptName());
            bind.setWardId(admission.getWardId());
            bind.setBedId(bed.getBedId());
            // 入院弹框里人工选的入院医生即主管医师；没选才退回配置层主诊医师
            bind.setAttendingDoctorId(admission.getAdmitDoctorId() != null && admission.getAdmitDoctorId() != 0L
                    ? admission.getAdmitDoctorId() : team.getDoctorId());
            bind.setChiefDoctorId(team.getDoctorId());
            bind.setChargeNurseId(team.getNurseId());
            bind.setEffectiveTime(effective == null ? LocalDateTime.now() : effective);
            bind.setRemark("分床自动带出（病区包床配置：" + (team.getGroupName() == null ? "未分组" : team.getGroupName()) + "）");
            admissionTeamBindFacadeService.autoBindTeam(bind);
        } catch (Exception e) {
            // 配置层出错不能把入院/分床整笔回滚：人已经住进来了
            log.warn("[入院登记] 自动带出管床团队失败 admissionId={}", admission.getAdmissionId(), e);
        }
    }

    // 病案首页

    /**
     * 出院诊断的临床逻辑闸：出院诊断与患者性别/年龄/科室是否矛盾、出院用药指导与过敏史是否冲突。
     *
     * <p>只拦"重要"及以上（提示级不挡出院）：诊断答案错了，后续的结算、首页、DRG 入组全是错的，
     * 所以放在出院办理这个"一次性定稿"的节点上硬拦，而不是等病案室事后抽查。
     */
    private void assertDischargeClinicalFit(BizAdmission admission, InpatientDischargeDTO dto) {
        PatientMasterVO patient = patientFacadeService.getPatient(admission.getPatientId());
        if (patient == null) {
            // 患者主档缺失不是本次出院能修的问题，交给既有闸（出院记录/结算）先暴露
            return;
        }
        ClinicalFactCheckDTO facts = new ClinicalFactCheckDTO();
        facts.setGender(patient.getGender());
        facts.setAge(patient.getAge());
        facts.setBirthDate(patient.getBirthDate());
        facts.setDeptId(admission.getDeptId());
        DeptBriefVO dept = admission.getDeptId() == null
                ? null : systemFacadeService.findDepartment(admission.getDeptId());
        facts.setDeptName(dept == null ? null : dept.getDeptName());
        facts.setEncounter(QcRuleEncounterEnum.INPATIENT.getCode());
        facts.setStage(QcRuleStageEnum.DURING.getCode());
        facts.setDiagnosisText(dto.getDischargeDiagnosis());
        facts.setIcdCode(dto.getDischargeDiagnosisCode());
        facts.setAllergyHistory(patient.getAllergyHistory());
        // 出院带药在库里是自由文本（用药指导），拆成条目再比 —— 整段丢进去，
        // 报错文案会把整篇用药指导当"药品名"念出来
        facts.setDrugs(splitGuideItems(dto.getMedicationGuide()));
        List<ClinicalRuleHitVO> hits = clinicalVetoService.checkClinicalFacts(facts);
        List<ClinicalRuleHitVO> blocking = hits.stream()
                .filter(hit -> hit.getSeverity() != null && hit.getSeverity() >= QcSeverityEnum.MAJOR.getCode())
                .toList();
        if (blocking.isEmpty()) {
            return;
        }
        String details = blocking.stream().map(ClinicalRuleHitVO::getMessage).collect(Collectors.joining("；"));
        throw new BusinessException("出院诊断有 " + blocking.size() + " 项临床逻辑矛盾：" + details
                + "。请更正出院诊断或出院带药后再办理出院。");
    }

    /**
     * 用药指导文本拆条目：按顿号/逗号/分号/换行切，去掉空白项。
     */
    private static List<String> splitGuideItems(String guide) {
        if (!TextUtil.hasText(guide)) {
            return List.of();
        }
        List<String> items = new ArrayList<>();
        for (String part : guide.split("[、,，;；\\n]")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                items.add(trimmed);
            }
        }
        return items;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void discharge(InpatientDischargeDTO dto) {
        BizAdmission admission = bizAdmissionMapper.selectById(dto.getAdmissionId());
        if (admission == null) {
            throw new BusinessException("入院记录不存在");
        }
        if (!Objects.equals(AdmitStatusEnum.IN_HOSPITAL.getCode(), admission.getAdmitStatus())) {
            throw new BusinessException("该患者已办理出院，不能重复办理");
        }
        if (bizDischargeMapper.countByAdmission(dto.getAdmissionId()) > 0) {
            throw new BusinessException("该入院已存在出院记录");
        }
        // 出院是医师开单动作：岗位闸在 Controller，归属闸在这里（主管医师本人 / 科主任代办）
        assertAttendingDoctor(admission);

        LocalDateTime dischargeTime = TimeUtil.toSeconds(dto.getDischargeTime() != null ? dto.getDischargeTime() : LocalDateTime.now());
        // 两边都截到秒再比：库里存的是秒，拿毫秒级的 now() 去比会误报「早于入院时间」
        if (admission.getAdmitTime() != null
                && dischargeTime.isBefore(TimeUtil.toSeconds(admission.getAdmitTime()))) {
            throw new BusinessException("出院时间不能早于入院时间");
        }

        int deathFlag = Objects.equals(1, dto.getDeathFlag()) ? 1 : 0;
        if (deathFlag == 1 && !Objects.equals(DischargeWayEnum.DEATH.getCode(), dto.getDischargeWay())) {
            throw new BusinessException("死亡病例的离院方式必须为「死亡」");
        }
        if (deathFlag == 0 && Objects.equals(DischargeWayEnum.DEATH.getCode(), dto.getDischargeWay())) {
            throw new BusinessException("离院方式为「死亡」时，死亡标志必须为「是」");
        }
        // 死亡证明若已填（家属来办证常常在出院前后），出院时间必须与证明的死亡时间是同一时点
        if (deathFlag == 1) {
            deathCertificateService.assertDischargeConsistent(dto.getAdmissionId(), dischargeTime);
        }

        // 出院诊断的临床逻辑闸：性别/年龄/科室/过敏四个维度，与门诊结诊同一套判定（词表与年龄区间
        // 在 biz_qc_rule 后台维护）。位置放在结算之前 —— 诊断错了先改诊断，别让医生结完账才发现要退。
        assertDischargeClinicalFit(admission, dto);

        // 出院前必须已结算：一次住院没有结算单就出院，财务侧永远追不到这笔账。
        // 欠费结算也算已结算 —— 拦的是"完全没结算"，不是"没交钱"。
        String settleNote = null;
        SettlementStateVO state = settlementState(dto.getAdmissionId());
        if (state == null) {
            throw new BusinessException("未能确认该住院的结算状态，暂不允许出院（请稍后重试或联系收费处）");
        }
        if (!state.isSettled()) {
            throw new BusinessException("该住院尚未办理住院结算，请先结算（欠费可办理欠费结算）再出院");
        }
        settleNote = "出院结算校验：" + state.getText();

        // 出院评估：系统不替医生判，但必须有 HIS 里那张已签的评估单作依据。
        // 结论「不符合」只能走非医嘱离院；「需上级确认」没复签一律不放行；死亡病例不走出院评估。
        String assessmentNote;
        if (deathFlag == 1) {
            assessmentNote = "死亡病例，不走出院评估";
        } else if (!requireAssessment) {
            assessmentNote = "出院评估：本次未走评估（require-assessment=false）";
        } else {
            BizDischargeAssessment assessment = dischargeAssessmentService.latestSigned(dto.getAdmissionId());
            if (assessment == null) {
                throw new BusinessException("该住院尚未完成出院评估，请先由医师完成评估并签名");
            }
            Integer conclusion = assessment.getConclusion();
            if (!Objects.equals(conclusion, 1) && !Objects.equals(conclusion, 2)
                    && !Objects.equals(conclusion, 3)) {
                throw new BusinessException("出院评估结论未填写，不能办理出院");
            }
            if (Objects.equals(conclusion, 2)
                    && !Objects.equals(DischargeWayEnum.UNMEDICAL.getCode(), dto.getDischargeWay())) {
                throw new BusinessException("出院评估结论为「不符合」，离院方式只能选「非医嘱离院」");
            }
            if (Objects.equals(conclusion, 3)) {
                throw new BusinessException("出院评估结论为「需上级确认」，请上级医师复签后再办理出院");
            }
            assessmentNote = "出院评估：" + assessment.getAssessorName() + " 签名，结论 "
                    + (Objects.equals(conclusion, 1) ? "符合" : "不符合");
        }

        // 出院记录：国家病案质控口径是「出院后 24 小时内完成」（MER-TL-03），出院当时没有强制闸。
        // 出过一张已签的出院记录就挂上外键；一份都没有也允许出院，缺陷由
        // InpatDischargeRecordMissingTrigger 在 24 小时后扫出来：催主管医师补写 + 落 F08 病案质控单。
        // 死亡病例对应死亡记录，同一口径。
        String recordNote;
        Long dischargeRecordId = null;
        int requiredType = deathFlag == 1
                ? InpatientRecordTypeEnum.DEATH_RECORD.getCode()
                : InpatientRecordTypeEnum.DISCHARGE_RECORD.getCode();
        BizInpatientRecord record = bizInpatientRecordMapper.selectOne(
                new LambdaQueryWrapper<BizInpatientRecord>()
                        .eq(BizInpatientRecord::getAdmissionId, admission.getAdmissionId())
                        .eq(BizInpatientRecord::getRecordType, requiredType)
                        .eq(BizInpatientRecord::getSignStatus, 1)
                        .orderByDesc(BizInpatientRecord::getId)
                        .last("LIMIT 1"));
        if (record != null) {
            dischargeRecordId = record.getId();
            recordNote = "出院记录：" + record.getRecordNo() + " 已签名";
        } else {
            recordNote = deathFlag == 1
                    ? "死亡记录：未完成，须于死亡后 24 小时内补录"
                    : "出院记录：未完成，须于出院后 24 小时内补录（病案质控 MER-TL-03）";
        }

        // 再入院判定必须在把本人置为出院之前做（查询里已排除本人，顺序不影响，但先算更直观）
        boolean readmit31d = bizAdmissionMapper.countReadmitWithin31d(
                admission.getPatientId(), admission.getAdmissionId(), dischargeTime) > 0;

        int days = calcInpatientDays(admission.getAdmitTime(), dischargeTime);

        BizDischarge discharge = new BizDischarge();
        discharge.setDischargeNo(nextDischargeNo());
        discharge.setAdmissionId(admission.getAdmissionId());
        discharge.setPatientId(admission.getPatientId());
        discharge.setDischargeTime(dischargeTime);
        discharge.setDischargeDoctorId(dto.getDischargeDoctorId());
        discharge.setDischargeDiagnosis(dto.getDischargeDiagnosis());
        discharge.setDischargeDiagnosisCode(dto.getDischargeDiagnosisCode());
        discharge.setDischargeWay(dto.getDischargeWay());
        discharge.setDeathFlag(deathFlag);
        discharge.setDischargeSummary(dto.getDischargeSummary());
        discharge.setDischargeRecordId(dischargeRecordId);
        discharge.setFollowupDate(dto.getFollowupDate());
        discharge.setDietGuide(dto.getDietGuide());
        discharge.setActivityGuide(dto.getActivityGuide());
        discharge.setMedicationGuide(dto.getMedicationGuide());
        discharge.setDischargeStatus(1);
        discharge.setRemark(mergeRemark(mergeRemark(mergeRemark(dto.getRemark(), settleNote), assessmentNote), recordNote));
        bizDischargeMapper.insert(discharge);

        admission.setAdmitStatus(AdmitStatusEnum.DISCHARGED.getCode());
        admission.setDischargeTime(dischargeTime);
        bizAdmissionMapper.updateById(admission);

        // 死亡离院 = 死亡事实成立：当场在主索引打死亡标志，后续挂号/预约/入院一律拦在这里，
        // 不等家属回来开证明（证明签发与否是文书流程，不能决定人还能不能被挂号）。
        if (deathFlag == 1) {
            patientDeathStatusService.markDeceased(admission.getPatientId(), dischargeTime);
        }

        // 交接单可能先于出院办理（护士站提前清点物品），出院时刻在这里补齐
        bizDischargeHandoverMapper.update(null, new LambdaUpdateWrapper<BizDischargeHandover>()
                .eq(BizDischargeHandover::getAdmissionId, admission.getAdmissionId())
                .set(BizDischargeHandover::getDischargeTime, dischargeTime));

        // 2402 出院办理：把医保就医登记翻成已出院。失败不回滚出院（临床已办结），
        // 但 mdtrt_id 仍留着，窗口可在医保端补办后再结算。
        if (TextUtil.hasText(admission.getMdtrtId())) {
            try {
                boolean done = chargeFacadeService.dchgInpatient(admission.getMdtrtId(), null, dischargeTime);
                if (!done) {
                    log.warn("[出院办理] 2402 未办成 admissionId={} mdtrt_id={}", admission.getAdmissionId(), admission.getMdtrtId());
                }
            } catch (Exception e) {
                log.warn("[出院办理] 2402 异常（不阻断出院）admissionId={}：{}", admission.getAdmissionId(), e.getMessage());
            }
        }

        releaseBed(admission.getBedId());

        BizInpatientSummary summary = getOrCreateSummary(admission);
        summary.setDischargeTime(dischargeTime);
        summary.setInpatientDays(days);
        summary.setDischargeWay(dto.getDischargeWay());
        summary.setDeathFlag(deathFlag);
        summary.setReadmit31d(readmit31d ? 1 : 0);
        // 首页「已提交」的门槛是这份病案齐套：出院记录已签名 + 主诊断 ICD 编码已录。
        // 缺项就留在草稿，由病案室补齐后再提交 —— 真实医院首页本来就是编码员提交的，
        // 出院那一刻无条件置「已提交」等于自己给自己的病案签字，归档时才发现缺出院记录。
        boolean recordSigned = dischargeRecordId != null;
        boolean diagnosisCoded = TextUtil.hasText(summary.getMainDiagnosisCode());
        if (summary.getSummaryStatus() == null
                || Objects.equals(SummaryStatusEnum.DRAFT.getCode(), summary.getSummaryStatus())) {
            if (recordSigned && diagnosisCoded) {
                summary.setSummaryStatus(SummaryStatusEnum.SUBMITTED.getCode());
            } else {
                summary.setSummaryStatus(SummaryStatusEnum.DRAFT.getCode());
                summary.setRemark((recordSigned ? "" : "出院记录未签名；")
                        + (diagnosisCoded ? "" : "主诊断ICD编码未录入；")
                        + "首页保持草稿，补齐后由病案室提交");
            }
        }
        bizInpatientSummaryMapper.updateById(summary);

        log.info("出院办理成功 admissionId={} dischargeNo={} days={} way={} readmit31d={}",
                admission.getAdmissionId(), discharge.getDischargeNo(), days, dto.getDischargeWay(), readmit31d);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String reAdmitInsurance(Long admissionId) {
        BizAdmission admission = bizAdmissionMapper.selectById(admissionId);
        if (admission == null) {
            throw new BusinessException("入院记录不存在");
        }
        if (!Objects.equals(AdmitStatusEnum.IN_HOSPITAL.getCode(), admission.getAdmitStatus())) {
            throw new BusinessException("患者已出院，不能补办医保入院登记");
        }
        // 已有登记号：幂等返回，不重复向医保端建号
        if (TextUtil.hasText(admission.getMdtrtId())) {
            return admission.getMdtrtId();
        }
        PatientMasterVO patient = patientFacadeService.getPatient(admission.getPatientId());
        if (patient == null) {
            throw new BusinessException("患者不存在");
        }
        if (!TextUtil.hasText(patient.getMedicalInsuranceNo()) && !TextUtil.hasText(patient.getIdCard())) {
            throw new BusinessException("患者主档缺少医保号与身份证，无法办理医保登记");
        }

        // 1101 参保核验：查无参保 / 停保 / 平台不可用都不登记，原因抛给窗口人工判断
        InsuredVerifyVO insured;
        try {
            insured = chargeFacadeService.checkInsured(patient.getMedicalInsuranceNo(), patient.getIdCard(),
                    patient.getPatientName());
        } catch (Exception e) {
            throw new BusinessException("参保核验失败：" + TextUtil.cut(e.getMessage(), 200));
        }
        if (insured == null || !insured.isFound()) {
            String reason = insured == null ? "医保平台未返回参保结果"
                    : TextUtil.cut(insured.getErrMsg() != null ? insured.getErrMsg() : "未查询到参保信息", 200);
            throw new BusinessException("参保核验未通过：" + reason);
        }
        if (!insured.isActive()) {
            throw new BusinessException("参保状态异常（停保）：" + TextUtil.cut(
                    insured.getErrMsg() != null ? insured.getErrMsg() : "停保", 200));
        }

        // 2001 待遇检查：异地备案是否生效、慢特病认定是否有效
        InsuredVerifyVO treaty;
        try {
            treaty = chargeFacadeService.checkTreaty(patient.getMedicalInsuranceNo(), patient.getIdCard(),
                    InsuranceMedTypeEnum.INPATIENT.getCode());
        } catch (Exception e) {
            throw new BusinessException("待遇检查失败：" + TextUtil.cut(e.getMessage(), 200));
        }
        if (treaty != null && treaty.getEntitled() != null && !treaty.getEntitled()) {
            throw new BusinessException("待遇检查不通过：" + TextUtil.cut(
                    treaty.getErrMsg() != null ? treaty.getErrMsg() : "本次住院待遇不成立", 200));
        }
        if (treaty == null || treaty.getEntitled() == null) {
            throw new BusinessException("待遇检查未完成，暂不能登记医保，请稍后重试或按自费结算");
        }

        SysBed bed = sysBedMapper.selectById(admission.getBedId());
        WardVO ward = bed == null ? null : sysBedMapper.selectWardById(admission.getWardId());
        String mdtrtId;
        try {
            mdtrtId = chargeFacadeService.admInpatient(patient.getMedicalInsuranceNo(), patient.getIdCard(),
                    patient.getPatientName(), admission.getAdmitTime(),
                    ward == null ? null : ward.getWardName(), bed == null ? null : bed.getBedNo(),
                    null, admission.getAdmitDiagnosisCode());
        } catch (Exception e) {
            throw new BusinessException("医保入院登记未成功：" + TextUtil.cut(e.getMessage(), 200));
        }
        if (!TextUtil.hasText(mdtrtId)) {
            throw new BusinessException("医保入院登记未成功，可先按自费结算后回参保地手工报销");
        }

        String treatyMsg = treaty.getTreatyMsg();
        admission.setInsuranceCheckStatus(1);
        admission.setInsuranceType(insured.getInsuranceType());
        admission.setInsuranceCheckedAt(TimeUtil.toSeconds(LocalDateTime.now()));
        admission.setInsuranceCheckMsg(TextUtil.cut(
                (TextUtil.hasText(treatyMsg) ? treatyMsg : "待遇正常") + "；医保已登记", 200));
        admission.setMdtrtId(mdtrtId);
        bizAdmissionMapper.updateById(admission);
        log.info("[补登记] 2401 补办成功 admissionId={} mdtrtId={}", admissionId, mdtrtId);
        return mdtrtId;
    }

    // 统计 / 床位

    @Override
    @Transactional(rollbackFor = Exception.class)
    public InpatientDetailVO saveSummary(InpatientSummaryUpsertDTO dto) {
        BizAdmission admission = bizAdmissionMapper.selectById(dto.getAdmissionId());
        if (admission == null) {
            throw new BusinessException("入院记录不存在");
        }
        BizInpatientSummary summary = getOrCreateSummary(admission);
        if (Objects.equals(SummaryStatusEnum.ARCHIVED.getCode(), summary.getSummaryStatus())) {
            throw new BusinessException("病案首页已归档，不允许修改");
        }

        List<InpatientSummaryUpsertDTO.DiagnosisItem> diagnoses = dto.getDiagnoses();
        if (diagnoses != null) {
            if (diagnoses.isEmpty()) {
                // 允许清空（比如录错整份重来），但要显式提示这是有意为之
                log.info("病案首页诊断明细被清空 admissionId={}", dto.getAdmissionId());
            } else {
                long mainCount = diagnoses.stream().filter(d -> Objects.equals(1, d.getDiagType())).count();
                if (mainCount != 1) {
                    throw new BusinessException("主要诊断必须且只能有 1 条（当前 " + mainCount + " 条）");
                }
            }
        }

        List<InpatientSummaryUpsertDTO.OperationItem> operations = dto.getOperations();
        if (operations != null) {
            if (!operations.isEmpty()) {
                long mainOpCount = operations.stream().filter(o -> Objects.equals(1, o.getIsMain())).count();
                if (mainOpCount > 1) {
                    throw new BusinessException("主要手术最多只能有 1 条（当前 " + mainOpCount + " 条）");
                }
            }
            summary.setIsSurgery(operations.isEmpty() ? 0 : 1);
        }

        // 只更新非空字段（MyBatis-Plus 默认 NOT_NULL 策略），清空字段请走整表替换的明细
        copySummaryFields(dto, summary);

        if (diagnoses != null && !diagnoses.isEmpty()) {
            InpatientSummaryUpsertDTO.DiagnosisItem main = diagnoses.stream()
                    .filter(d -> Objects.equals(1, d.getDiagType())).findFirst().orElse(null);
            if (main != null) {
                summary.setMainDiagnosisCode(main.getIcdCode());
                summary.setMainDiagnosisName(main.getIcdName());
            }
        }
        bizInpatientSummaryMapper.updateById(summary);

        if (diagnoses != null) {
            bizInpatientDiagnosisMapper.delete(new LambdaQueryWrapper<BizInpatientDiagnosis>()
                    .eq(BizInpatientDiagnosis::getAdmissionId, dto.getAdmissionId()));
            List<InpatientSummaryUpsertDTO.DiagnosisItem> sorted = new ArrayList<>(diagnoses);
            // 主要诊断恒为第 1 条
            sorted.sort(Comparator.comparing(d -> Objects.equals(1, d.getDiagType()) ? 0 : 1));
            int seq = 1;
            for (InpatientSummaryUpsertDTO.DiagnosisItem item : sorted) {
                BizInpatientDiagnosis entity = new BizInpatientDiagnosis();
                entity.setAdmissionId(dto.getAdmissionId());
                entity.setSeqNo(seq++);
                entity.setDiagType(item.getDiagType());
                entity.setIcdCode(item.getIcdCode());
                entity.setIcdName(item.getIcdName());
                entity.setYbCode(resolveYbCode(IcdCodeKindEnum.DIAGNOSIS.getCode(), item.getIcdCode()));
                entity.setAdmitCondition(item.getAdmitCondition());
                entity.setCcLevel(item.getCcLevel());
                entity.setDiagnosisBasis(item.getDiagnosisBasis());
                bizInpatientDiagnosisMapper.insert(entity);
            }
        }

        if (operations != null) {
            // 保护手术闭环回写的行（P4.3）
            // 病案首页手术明细现在有两个写入方：手术闭环完成时回写 + 首页表单。
            // 表单整表 delete+insert 会把闭环回写的行一起删掉，表现就是
            // "手术做了、状态也已完成，但首页查不到这条手术明细" —— 四核对当场失败。
            // 区分靠 apply_id：非空 = 闭环回写（表单不得删除/覆盖），为空 = 表单手工行。
            // 刻意不靠 remark 文本前缀判断 —— 文本会被改、会被人抄，列不会。
            List<BizInpatientOperation> systemRows = bizInpatientOperationMapper.selectList(
                    new LambdaQueryWrapper<BizInpatientOperation>()
                            .eq(BizInpatientOperation::getAdmissionId, dto.getAdmissionId())
                            .isNotNull(BizInpatientOperation::getApplyId));

            bizInpatientOperationMapper.delete(new LambdaQueryWrapper<BizInpatientOperation>()
                    .eq(BizInpatientOperation::getAdmissionId, dto.getAdmissionId())
                    .isNull(BizInpatientOperation::getApplyId));

            if (!systemRows.isEmpty()) {
                Set<String> systemNames = systemRows.stream()
                        .map(BizInpatientOperation::getOperationName)
                        .filter(TextUtil::hasText)
                        .map(String::trim)
                        .collect(Collectors.toSet());
                for (InpatientSummaryUpsertDTO.OperationItem o : operations) {
                    if (TextUtil.hasText(o.getOperationName())
                            && systemNames.contains(o.getOperationName().trim())) {
                        throw new BusinessException("手术「" + o.getOperationName().trim()
                                + "」已由手术闭环回写（见 biz_inpatient_operation.apply_id），"
                                + "首页不能再手工录一条同名手术，否则首页会出现两条重复明细；"
                                + "要改这台手术的信息，请回到「手术排期」里改手术单");
                    }
                }
                boolean manualHasMain = operations.stream()
                        .anyMatch(o -> Objects.equals(1, o.getIsMain()));
                if (manualHasMain && systemRows.stream().anyMatch(r -> Objects.equals(1, r.getIsMain()))) {
                    throw new BusinessException("该住院已有手术闭环回写的「主要手术」，"
                            + "首页不能再手工录入一条主要手术（首页主要手术只能有 1 条）");
                }
            }

            List<InpatientSummaryUpsertDTO.OperationItem> sorted = new ArrayList<>(operations);
            sorted.sort(Comparator.comparing(o -> Objects.equals(1, o.getIsMain()) ? 0 : 1));
            // 序号从"闭环回写行的条数"之后开始：前面那些行的序号归它们，不能被手工行覆盖
            int seq = systemRows.size() + 1;
            for (InpatientSummaryUpsertDTO.OperationItem item : sorted) {
                BizInpatientOperation entity = new BizInpatientOperation();
                entity.setAdmissionId(dto.getAdmissionId());
                entity.setSeqNo(seq++);
                entity.setIsMain(item.getIsMain());
                entity.setOperationCode(item.getOperationCode());
                entity.setOperationName(item.getOperationName());
                entity.setYbCode(resolveYbCode(IcdCodeKindEnum.OPERATION.getCode(), item.getOperationCode()));
                entity.setOperationDate(item.getOperationDate());
                entity.setOperationLevel(item.getOperationLevel());
                entity.setIncisionLevel(item.getIncisionLevel());
                entity.setAnesthesiaType(item.getAnesthesiaType());
                entity.setSurgeonId(item.getSurgeonId());
                entity.setSurgeonName(item.getSurgeonName());
                entity.setAssistantName(item.getAssistantName());
                entity.setOperationBasis(item.getOperationBasis());
                // 手工行：apply_id 必须保持 null，它是"可被表单删除"的唯一标记
                entity.setApplyId(null);
                bizInpatientOperationMapper.insert(entity);
            }
            // 两个写入方共用同一套序号规则（主要手术恒为第 1 条），必须一处实现
            SummaryOperationSeq.reseq(bizInpatientOperationMapper, dto.getAdmissionId());
        }

        // 首页保存后重跑入组：编码员补完主诊断 ICD，DRG 组号当场就要出来 ——
        // 不能等下一次出院结算，也不能指望有人记得去模拟页点一次。
        // 分组是可选增强，任何异常都不影响首页保存（端口内部独立事务，不会把本事务带成 rollback-only）
        try {
            drgGroupFacadeService.regroupByAdmission(dto.getAdmissionId());
        } catch (Exception e) {
            log.warn("[DRG分组] 首页保存后重跑入组失败 admissionId={}：{}", dto.getAdmissionId(), e.getMessage());
        }

        log.info("病案首页保存成功 admissionId={} 诊断={} 手术={}",
                dto.getAdmissionId(), diagnoses == null ? "-" : diagnoses.size(),
                operations == null ? "-" : operations.size());
        return detail(dto.getAdmissionId());
    }

    @Override
    public InpatientStatsVO stats() {
        InpatientStatsVO vo = new InpatientStatsVO();

        CurrentUser user = UserUtils.getCurrentUser();
        boolean allScope = !deptScopeService.isScoped();
        List<Long> scopeDeptIds = null;
        List<Long> bedDeptIds = null;
        Long careDoctorId = null;
        List<Long> careAdmissionIds = null;

        if (!allScope) {
            Long deptId = user == null ? null : user.getDeptId();
            String role = user == null ? null : user.getCurrentRole();
            boolean chief = InpatientOpsRoleConst.CHIEF_DOCTOR.equals(role);
            boolean nurse = InpatientOpsRoleConst.BED_OPS_ROLES.contains(role);
            if (chief || nurse) {
                if (deptId == null) {
                    throw new BusinessException("当前账号未绑定科室，无法查看科室住院统计");
                }
                Set<Long> deptIds = deptScopeService.descendantDeptIds(deptId);
                scopeDeptIds = deptIds.isEmpty() ? List.of(deptId) : List.copyOf(deptIds);
                bedDeptIds = scopeDeptIds;
            } else if (InpatientOpsRoleConst.DISCHARGE_ROLES.contains(role)) {
                careDoctorId = user.getEmployeeId();
                if (careDoctorId == null) {
                    throw new BusinessException("当前账号未绑定员工，无法查看主管患者统计");
                }
                careAdmissionIds = wardDutyQueryFacadeService.listActiveAdmissionIdsByDoctor(careDoctorId);
            } else {
                scopeDeptIds = List.copyOf(deptScopeService.allowedDeptIds());
                bedDeptIds = scopeDeptIds;
            }
        }

        LocalDateTime dayStart = LocalDateTime.now().toLocalDate().atStartOfDay();

        LambdaQueryWrapper<BizAdmission> inHospitalWrapper = new LambdaQueryWrapper<BizAdmission>()
                .eq(BizAdmission::getAdmitStatus, AdmitStatusEnum.IN_HOSPITAL.getCode());
        applyAdmissionStatsScope(inHospitalWrapper, scopeDeptIds, careDoctorId, careAdmissionIds);
        vo.setInHospitalCount(bizAdmissionMapper.selectCount(inHospitalWrapper));

        LambdaQueryWrapper<BizAdmission> admittedWrapper = new LambdaQueryWrapper<BizAdmission>()
                .ge(BizAdmission::getAdmitTime, dayStart);
        applyAdmissionStatsScope(admittedWrapper, scopeDeptIds, careDoctorId, careAdmissionIds);
        vo.setTodayAdmitted(bizAdmissionMapper.selectCount(admittedWrapper));

        LambdaQueryWrapper<BizAdmission> dischargedWrapper = new LambdaQueryWrapper<BizAdmission>()
                .eq(BizAdmission::getAdmitStatus, AdmitStatusEnum.DISCHARGED.getCode())
                .ge(BizAdmission::getDischargeTime, dayStart);
        applyAdmissionStatsScope(dischargedWrapper, scopeDeptIds, careDoctorId, careAdmissionIds);
        vo.setTodayDischarged(bizAdmissionMapper.selectCount(dischargedWrapper));

        vo.setPendingAdmissionOrderCount(bizAdmissionOrderMapper.countPending(deptScopeService.scopedDeptIds(null)));

        // 医师个人视角不展示床位资源；住院处为全院床位，科主任/护士为科室子树床位。
        if (careDoctorId == null) {
            LambdaQueryWrapper<SysBed> totalBedWrapper = new LambdaQueryWrapper<>();
            LambdaQueryWrapper<SysBed> freeBedWrapper = new LambdaQueryWrapper<SysBed>()
                    .eq(SysBed::getBedStatus, BedStatusEnum.FREE.getCode());
            LambdaQueryWrapper<SysBed> occupiedBedWrapper = new LambdaQueryWrapper<SysBed>()
                    .eq(SysBed::getBedStatus, BedStatusEnum.OCCUPIED.getCode());
            if (bedDeptIds != null && !bedDeptIds.isEmpty()) {
                totalBedWrapper.in(SysBed::getDeptId, bedDeptIds);
                freeBedWrapper.in(SysBed::getDeptId, bedDeptIds);
                occupiedBedWrapper.in(SysBed::getDeptId, bedDeptIds);
            }
            long total = sysBedMapper.selectCount(totalBedWrapper);
            long free = sysBedMapper.selectCount(freeBedWrapper);
            long occupied = sysBedMapper.selectCount(occupiedBedWrapper);
            vo.setTotalBeds(total);
            vo.setFreeBeds(free);
            vo.setOccupiedBeds(occupied);
            vo.setBedUsageRate(percent(occupied, total));
        }
        return vo;
    }

    private void applyAdmissionStatsScope(LambdaQueryWrapper<BizAdmission> wrapper,
                                          List<Long> scopeDeptIds,
                                          Long careDoctorId,
                                          List<Long> careAdmissionIds) {
        if (scopeDeptIds != null && !scopeDeptIds.isEmpty()) {
            wrapper.in(BizAdmission::getDeptId, scopeDeptIds);
        }
        if (careDoctorId != null) {
            wrapper.and(w -> {
                w.eq(BizAdmission::getAdmitDoctorId, careDoctorId);
                if (careAdmissionIds != null && !careAdmissionIds.isEmpty()) {
                    w.or().in(BizAdmission::getAdmissionId, careAdmissionIds);
                }
            });
        }
    }

    @Override
    public List<WardVO> listWards() {
        List<WardVO> wards = sysBedMapper.selectWardList();
        for (WardVO w : wards) {
            int total = w.getTotalBeds() == null ? 0 : w.getTotalBeds();
            int occupied = w.getOccupiedBeds() == null ? 0 : w.getOccupiedBeds();
            w.setUsageRate(percent(occupied, total));
        }
        return wards;
    }

    @Override
    public List<BedVO> listBeds(Long wardId, Long deptId, Integer bedStatus) {
        List<BedVO> beds = sysBedMapper.selectBedList(wardId, deptId, bedStatus);
        for (BedVO b : beds) {
            b.setBedStatusText(BedStatusEnum.getLabel(b.getBedStatus()));
            b.setBedTypeText(BedTypeEnum.getLabel(b.getBedType()));
        }
        return beds;
    }

    @Override
    public BedMapVO bedMap(BedMapQueryDTO query) {
        return bedMap(query, false);
    }

    @Override
    public BedMapVO boardBedMap(BedMapQueryDTO query) {
        return bedMap(query, true);
    }

    /**
     * @param hospitalBoard true = 大屏观察台口径（全院，不按岗位科室收口）；false = 业务页（按岗位科室收口）
     */
    private BedMapVO bedMap(BedMapQueryDTO query, boolean hospitalBoard) {
        BedMapVO result = new BedMapVO();

        // 下拉数据一次取回：科室下拉与病区下拉原本各打一条全表聚合（两条 SQL 扫同一张 sys_bed），
        // 现在一条「科室 × 病区」分组查询，两个下拉在内存里折叠
        List<BedScopeCountVO> scopeRows = bedMapMapper.selectBedScopeCounts();

        // 1) 科室收口
        Long deptId;
        Set<Long> deptIds;
        if (hospitalBoard) {
            // 大屏：传哪个科室看哪个科室；不传就是全院 36 个科室、1998 张床，不做越权拒绝。
            // 入口权限仍是 isAuthenticated（见 BoardWardController），写操作不在这条链路上。
            deptId = query.getDeptId();
            deptIds = deptId == null ? null : deptScopeService.descendantDeptIds(deptId);
        } else {
            // 业务页：显式传的 deptId 先过授权校验（越权直接拒，不静默改写）
            deptId = deptScopeService.resolveDeptId(query.getDeptId());
            if (deptId == null) {
                // 不受限（data_scope=1）也没指定科室 → 落主岗位科室。
                // 不退化成"全院 1000+ 张卡"：那样既画不开，也不是任何人关心的视图。
                CurrentUser user = UserUtils.getCurrentUser();
                deptId = user == null ? null : user.getDeptId();
            }
            if (deptId == null) {
                throw new BusinessException("当前账号未绑定科室，请在系统管理中维护所属科室或直接指定科室后查看床位图");
            }
            // 选中父科室时按子树聚合：床位/病区都落在「自身 + 后代」科室集合内
            deptIds = deptScopeService.descendantDeptIds(deptId);
        }
        result.setDeptId(deptId);

        // 2) 病区收口：病区必须落在已确定科室的子树内，否则视为越界（跨科窥探）
        //    大屏不传 deptId 时是全院视图，此时只按 wardId 过滤，不做归属校验
        Long wardId = query.getWardId();
        if (wardId != null) {
            BedMapVO.WardOption owner = bedMapMapper.selectWardOwner(wardId);
            if (owner == null) {
                throw new BusinessException("病区不存在");
            }
            if (deptIds != null && !deptIds.contains(owner.getDeptId())) {
                throw new BusinessException("该病区不属于当前科室，无法查看");
            }
            result.setWardId(wardId);
            result.setWardName(owner.getWardName());
        }

        List<BedMapVO.BedCard> beds = bedMapMapper.selectBedCards(deptIds, wardId);
        for (BedMapVO.BedCard bed : beds) {
            bed.setBedStatusText(BedStatusEnum.getLabel(bed.getBedStatus()));
            bed.setNursingLevelText(bed.getNursingLevel() == null
                    ? "未评估" : dictCacheService.getDicDataLabel(DictTypeConst.NURSING_LEVEL, bed.getNursingLevel()));
        }
        result.setBeds(beds);
        if (!beds.isEmpty() && deptId != null) {
            result.setDeptName(beds.get(0).getDeptName());
        }
        result.setSummary(summarize(beds));
        if (hospitalBoard) {
            // 大屏的科室下拉要能切到全院，与岗位授权无关
            result.setDeptOptions(BedScopeOptions.deptOptions(scopeRows));
            result.setWardOptions(BedScopeOptions.wardOptions(scopeRows, deptIds));
        } else {
            result.setDeptOptions(resolveDeptOptions(scopeRows, deptId, result.getDeptName()));
            result.setWardOptions(BedScopeOptions.wardOptions(scopeRows, deptIds));
        }
        return result;
    }

    /**
     * 顶部统计：全部由本次返回的床位现算，保证"卡片数 = 统计数"自洽
     */
    private BedMapVO.Summary summarize(List<BedMapVO.BedCard> beds) {
        BedMapVO.Summary s = new BedMapVO.Summary();
        for (BedMapVO.BedCard bed : beds) {
            s.setTotalBeds(s.getTotalBeds() + 1);
            Integer status = bed.getBedStatus();
            if (status == null) {
                continue;
            }
            BedStatusEnum bedStatus = BedStatusEnum.fromCode(status);
            if (bedStatus == null) {
                continue;
            }
            switch (bedStatus) {
                case FREE -> s.setFree(s.getFree() + 1);
                case OCCUPIED -> s.setOccupied(s.getOccupied() + 1);
                case REPAIR -> s.setRepair(s.getRepair() + 1);
                case LOCKED -> s.setLocked(s.getLocked() + 1);
            }
            if (bedStatus != BedStatusEnum.OCCUPIED) {
                continue;
            }
            if (Boolean.TRUE.equals(bed.getNewToday())) {
                s.setNewToday(s.getNewToday() + 1);
            }
            if (TextUtil.hasText(bed.getAllergyHistory())) {
                s.setAllergyCount(s.getAllergyCount() + 1);
            }
            if (Boolean.TRUE.equals(bed.getCritical())) {
                s.setCriticalCount(s.getCriticalCount() + 1);
            }
            Integer postOpDays = bed.getPostOpDays();
            if (postOpDays != null && postOpDays >= 0 && postOpDays <= 30) {
                s.setPostOpCount(s.getPostOpCount() + 1);
            }
            Integer level = bed.getNursingLevel();
            if (level == null) {
                s.setLevelUnknown(s.getLevelUnknown() + 1);
            } else if (level == 1) {
                s.setLevelSpecial(s.getLevelSpecial() + 1);
            } else if (level == 2) {
                s.setLevelOne(s.getLevelOne() + 1);
            } else if (level == 3) {
                s.setLevelTwo(s.getLevelTwo() + 1);
            } else if (level == 4) {
                s.setLevelThree(s.getLevelThree() + 1);
            }
        }
        // 维修/锁定的床不能住人，把它们算进分母会把使用率压得比事实好看
        s.setUsageRate(percent(s.getOccupied(), s.getTotalBeds() - s.getRepair() - s.getLocked()));
        return s;
    }

    // 内部方法

    /**
     * 科室下拉：按授权范围收口，且只保留真的有床位的科室
     */
    private List<BedMapVO.DeptOption> resolveDeptOptions(List<BedScopeCountVO> scopeRows,
                                                        Long currentDeptId, String currentDeptName) {
        Set<Long> allowed = deptScopeService.allowedDeptIds();
        List<BedMapVO.DeptOption> options = new ArrayList<>();
        for (BedMapVO.DeptOption option : BedScopeOptions.deptOptions(scopeRows)) {
            if (allowed == null || allowed.contains(option.getDeptId())) {
                options.add(option);
            }
        }
        if (options.stream().noneMatch(o -> Objects.equals(o.getDeptId(), currentDeptId))) {
            // 当前科室一个床位都没有时也要能显示出来，否则下拉里没有它、卡片区却是空的，看着像坏了
            BedMapVO.DeptOption self = new BedMapVO.DeptOption();
            self.setDeptId(currentDeptId);
            self.setDeptName(TextUtil.hasText(currentDeptName) ? currentDeptName : "当前科室");
            options.add(0, self);
        }
        return options;
    }

    /**
     * 床位占用：状态置占用 + 记患者 + 同步病区冗余计数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void occupyBedForObservation(Long bedId, Long patientId) {
        if (bedId == null || patientId == null) {
            throw new BusinessException("留观占床需要床位与患者");
        }
        SysBed bed = sysBedMapper.selectById(bedId);
        if (bed == null) {
            throw new BusinessException("床位不存在");
        }
        if (!Objects.equals(BedStatusEnum.FREE.getCode(), bed.getBedStatus())) {
            throw new BusinessException("床位当前不可用（" + BedStatusEnum.getLabelOrUnknown(bed.getBedStatus()) + "），请选择空闲床位");
        }
        occupyBed(bed, patientId, bed.getWardId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void releaseBedForObservation(Long bedId, Long patientId) {
        if (bedId == null) {
            return;
        }
        SysBed bed = sysBedMapper.selectById(bedId);
        if (bed == null || !Objects.equals(bed.getPatientId(), patientId)) {
            return;
        }
        releaseBed(bedId);
    }

    private void occupyBed(SysBed bed, Long patientId, Long wardId) {
        if (bed == null) {
            // 未分床入院：没有床位可占，病区占用数也不必重算
            return;
        }
        sysBedMapper.update(null, new LambdaUpdateWrapper<SysBed>()
                .eq(SysBed::getBedId, bed.getBedId())
                .set(SysBed::getBedStatus, BedStatusEnum.OCCUPIED.getCode())
                .set(SysBed::getPatientId, patientId)
                .set(SysBed::getUpdateTime, LocalDateTime.now()));
        sysBedMapper.syncWardOccupied(wardId);
    }

    /**
     * 床位释放：状态置空闲 + 清患者
     * <p>注意必须用 UpdateWrapper 显式 {@code set(patientId, null)}——{@code updateById} 的
     * NOT_NULL 策略会跳过 null 字段，导致患者一直挂在床位上（脏占用）。
     */
    private void releaseBed(Long bedId) {
        if (bedId == null) {
            return;
        }
        SysBed bed = sysBedMapper.selectById(bedId);
        if (bed == null) {
            return;
        }
        sysBedMapper.update(null, new LambdaUpdateWrapper<SysBed>()
                .eq(SysBed::getBedId, bedId)
                .set(SysBed::getBedStatus, BedStatusEnum.FREE.getCode())
                .set(SysBed::getPatientId, null)
                .set(SysBed::getUpdateTime, LocalDateTime.now()));
        sysBedMapper.syncWardOccupied(bed.getWardId());
    }

    /**
     * 住院天数：出院日期 - 入院日期，不足 1 天按 1 天（真实首页口径）
     */
    private int calcInpatientDays(LocalDateTime admitTime, LocalDateTime endTime) {
        if (admitTime == null || endTime == null) {
            return 0;
        }
        long days = ChronoUnit.DAYS.between(admitTime.toLocalDate(), endTime.toLocalDate());
        return days < 1 ? 1 : (int) days;
    }

    private String nextAdmissionNo() {
        return redisSequenceService.generateAdmissionNo();
    }

    private String nextDischargeNo() {
        return redisSequenceService.generateDischargeNo();
    }

    /**
     * 保证本次入院挂得上一个「就诊次」。就诊次事实归患者域，这里只调端口：
     * 当日有进行中就诊次则复用（挂号ID并入 regist_ids），没有则新建，返回就诊次ID。
     */
    private Long ensureVisit(Long patientId, Long registId) {
        return patientVisitFacadeService.ensureOpenVisit(patientId, registId);
    }

    /**
     * 取病案首页，不存在则补建（兼容第 1 期上线前就已入院的既有数据）
     */
    private BizInpatientSummary getOrCreateSummary(BizAdmission admission) {
        BizInpatientSummary summary = bizInpatientSummaryMapper.selectOne(new LambdaQueryWrapper<BizInpatientSummary>()
                .eq(BizInpatientSummary::getAdmissionId, admission.getAdmissionId()));
        if (summary == null) {
            summary = new BizInpatientSummary();
            summary.setAdmissionId(admission.getAdmissionId());
            summary.setPatientId(admission.getPatientId());
            summary.setAdmitTime(admission.getAdmitTime());
            summary.setAdmitWay(admission.getAdmitWay());
            summary.setMainDiagnosisName(admission.getDiagnosis());
            summary.setSummaryStatus(SummaryStatusEnum.DRAFT.getCode());
            bizInpatientSummaryMapper.insert(summary);
        }
        return summary;
    }

    /**
     * 入院时生成病案首页草稿，把患者与床位信息快照进去。
     * <p>快照的意义：患者姓名、床位在住院期间可能变，首页要留「当时是什么」。
     */
    private void createSummaryDraft(BizAdmission admission, PatientMasterVO patient, WardVO ward, SysBed bed) {
        BizInpatientSummary summary = new BizInpatientSummary();
        summary.setAdmissionId(admission.getAdmissionId());
        summary.setPatientId(admission.getPatientId());
        summary.setPatientName(patient.getPatientName());
        summary.setGender(patient.getGender());
        summary.setAge(patient.getAge());
        // 年龄单位：只有明确年龄段时才写；不足 1 岁的月/天口径需录入者确认，不猜
        summary.setAgeUnit(patient.getAge() == null || patient.getAge() > 0 ? 1 : null);
        summary.setIdCard(patient.getIdCard());
        summary.setMedicalInsuranceNo(patient.getMedicalInsuranceNo());
        summary.setDeptId(admission.getDeptId());
        summary.setDeptName(ward.getDeptName());
        summary.setWardId(admission.getWardId());
        summary.setWardName(ward.getWardName());
        summary.setBedNo(bed == null ? null : bed.getBedNo());
        summary.setAdmitTime(admission.getAdmitTime());
        summary.setAdmitWay(admission.getAdmitWay());
        summary.setDeathFlag(0);
        summary.setReadmit31d(0);
        summary.setIsSurgery(0);
        summary.setIsRescue(0);
        summary.setIsCritical(0);
        summary.setMainDiagnosisCode(admission.getAdmitDiagnosisCode());
        summary.setMainDiagnosisName(TextUtil.hasText(admission.getAdmitDiagnosisName())
                ? admission.getAdmitDiagnosisName() : admission.getDiagnosis());
        summary.setSummaryStatus(SummaryStatusEnum.DRAFT.getCode());
        bizInpatientSummaryMapper.insert(summary);
        // 入院主诊断要直接成为首页「主要诊断」，否则医生打开首页看到「暂无诊断」，
        // DRG 也无法分组；只在诊断明细为空时补，避免覆盖医生已录的其它诊断。
        if (bizInpatientDiagnosisMapper.selectCount(new LambdaQueryWrapper<BizInpatientDiagnosis>()
                .eq(BizInpatientDiagnosis::getAdmissionId, admission.getAdmissionId())) == 0
                && TextUtil.hasText(summary.getMainDiagnosisName())) {
            BizInpatientDiagnosis diagnosis = new BizInpatientDiagnosis();
            diagnosis.setAdmissionId(admission.getAdmissionId());
            diagnosis.setSeqNo(1);
            diagnosis.setDiagType(1);
            diagnosis.setIcdCode(summary.getMainDiagnosisCode());
            diagnosis.setIcdName(summary.getMainDiagnosisName());
            diagnosis.setYbCode(resolveYbCode(IcdCodeKindEnum.DIAGNOSIS.getCode(), summary.getMainDiagnosisCode()));
            diagnosis.setAdmitCondition(1);
            diagnosis.setCcLevel("NONE");
            bizInpatientDiagnosisMapper.insert(diagnosis);
        }
    }

    /**
     * 解析医保版贯标码
     *
     * <p>只在解析结果唯一确定（state=1）时返回；一对多需编码员选定、无对应、未维护一律返回 null，
     * 由结算前的编码规则 A02/A09 拦住，绝不按字符串规则猜码。
     */
    private String resolveYbCode(Integer kind, String code) {
        if (!TextUtil.hasText(code)) {
            return null;
        }
        try {
            IcdStdResolveVO vo = systemFacadeService.resolveIcdStd(kind, code);
            return vo != null && Integer.valueOf(1).equals(vo.getState()) ? vo.getYbCode() : null;
        } catch (Exception e) {
            log.error("解析医保贯标码失败 kind={} code={}", kind, code, e);
            return null;
        }
    }

    /**
     * 首页字段拷贝（只覆盖 DTO 里非空的字段）
     */
    private void copySummaryFields(InpatientSummaryUpsertDTO dto, BizInpatientSummary summary) {
        if (dto.getAgeUnit() != null) {
            summary.setAgeUnit(dto.getAgeUnit());
        }
        if (dto.getAdmitWay() != null) {
            summary.setAdmitWay(dto.getAdmitWay());
        }
        if (dto.getDischargeWay() != null) {
            summary.setDischargeWay(dto.getDischargeWay());
        }
        if (dto.getIsRescue() != null) {
            summary.setIsRescue(dto.getIsRescue());
        }
        if (dto.getIsCritical() != null) {
            summary.setIsCritical(dto.getIsCritical());
        }
        if (dto.getTotalAmount() != null) {
            summary.setTotalAmount(dto.getTotalAmount());
        }
        if (dto.getWesternDrugAmount() != null) {
            summary.setWesternDrugAmount(dto.getWesternDrugAmount());
        }
        if (dto.getChineseDrugAmount() != null) {
            summary.setChineseDrugAmount(dto.getChineseDrugAmount());
        }
        if (dto.getHerbalAmount() != null) {
            summary.setHerbalAmount(dto.getHerbalAmount());
        }
        if (dto.getExamAmount() != null) {
            summary.setExamAmount(dto.getExamAmount());
        }
        if (dto.getLabAmount() != null) {
            summary.setLabAmount(dto.getLabAmount());
        }
        if (dto.getTreatmentAmount() != null) {
            summary.setTreatmentAmount(dto.getTreatmentAmount());
        }
        if (dto.getOperationAmount() != null) {
            summary.setOperationAmount(dto.getOperationAmount());
        }
        if (dto.getMaterialAmount() != null) {
            summary.setMaterialAmount(dto.getMaterialAmount());
        }
        if (dto.getBedAmount() != null) {
            summary.setBedAmount(dto.getBedAmount());
        }
        if (dto.getNursingAmount() != null) {
            summary.setNursingAmount(dto.getNursingAmount());
        }
        if (dto.getOtherAmount() != null) {
            summary.setOtherAmount(dto.getOtherAmount());
        }
        if (dto.getRemark() != null) {
            summary.setRemark(dto.getRemark());
        }
    }

    private BigDecimal percent(long part, long total) {
        if (total <= 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(part)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }

    @Override
    public BizAdmission getAdmissionById(Long admissionId) {
        return admissionId == null ? null : bizAdmissionMapper.selectById(admissionId);
    }

    @Override
    public WardVO getWardById(Long wardId) {
        return wardId == null ? null : sysBedMapper.selectWardById(wardId);
    }

    @Override
    public String getBedNoById(Long bedId) {
        if (bedId == null) {
            return null;
        }
        SysBed bed = sysBedMapper.selectById(bedId);
        return bed == null ? null : bed.getBedNo();
    }

    @Override
    public boolean isSummaryArchived(Long admissionId) {
        BizInpatientSummary summary = bizInpatientSummaryMapper.selectOne(new LambdaQueryWrapper<BizInpatientSummary>()
                .eq(BizInpatientSummary::getAdmissionId, admissionId)
                .last("LIMIT 1"));
        return summary != null && Objects.equals(SummaryStatusEnum.ARCHIVED.getCode(), summary.getSummaryStatus());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BizInpatientOperation appendSurgeryOperation(BizInpatientOperation operation) {
        List<BizInpatientOperation> existing = bizInpatientOperationMapper.selectList(
                new LambdaQueryWrapper<BizInpatientOperation>()
                        .eq(BizInpatientOperation::getAdmissionId, operation.getAdmissionId()));

        if (Objects.equals(1, operation.getIsMain()) && existing.stream()
                .anyMatch(o -> Objects.equals(1, o.getIsMain()))) {
            throw new BusinessException("该住院的病案首页已有一条主要手术，本单也是「主要手术」，"
                    + "回写会让首页出现两条主手术。请先在首页把原主手术改次要，或把本单改次要");
        }
        // 首页手工录入过同名手术 → 先让病案室删掉，避免出现两条重复明细
        String actualName = operation.getOperationName().trim();
        boolean manualDuplicate = existing.stream()
                .anyMatch(o -> o.getApplyId() == null
                        && TextUtil.hasText(o.getOperationName())
                        && o.getOperationName().trim().equals(actualName));
        if (manualDuplicate) {
            throw new BusinessException("病案首页已手工录入同名手术「" + actualName
                    + "」，回写会变成两条重复明细。请先在首页删除该行，再登记本次手术完成");
        }

        operation.setSeqNo(existing.size() + 1);          // 先占位，插完统一重排
        bizInpatientOperationMapper.insert(operation);
        SummaryOperationSeq.reseq(bizInpatientOperationMapper, operation.getAdmissionId());

        BizInpatientSummary summary = bizInpatientSummaryMapper.selectOne(new LambdaQueryWrapper<BizInpatientSummary>()
                .eq(BizInpatientSummary::getAdmissionId, operation.getAdmissionId())
                .last("LIMIT 1"));
        // 只标记手术事实，不碰费用列：手术费用要走收费明细，不在这里猜价格
        if (summary != null && !Objects.equals(1, summary.getIsSurgery())) {
            BizInpatientSummary upd = new BizInpatientSummary();
            upd.setId(summary.getId());
            upd.setIsSurgery(1);
            bizInpatientSummaryMapper.updateById(upd);
        }
        return operation;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markSummaryTransfused(Long admissionId) {
        BizInpatientSummary summary = bizInpatientSummaryMapper.selectOne(new LambdaQueryWrapper<BizInpatientSummary>()
                .eq(BizInpatientSummary::getAdmissionId, admissionId)
                .last("LIMIT 1"));
        // 只标记输血事实，不碰费用列：输血费用要走收费明细，不在这里猜价格
        if (summary != null && !Objects.equals(1, summary.getIsTransfusion())) {
            BizInpatientSummary upd = new BizInpatientSummary();
            upd.setId(summary.getId());
            upd.setIsTransfusion(1);
            bizInpatientSummaryMapper.updateById(upd);
        }
    }

    // ---------- 收治 / 结算状态 ----------

    private BizAdmissionOrder requireAdmittable(Long orderId) {
        if (orderId == null) {
            throw new BusinessException("住院证ID不能为空");
        }
        BizAdmissionOrder order = bizAdmissionOrderMapper.selectById(orderId);
        if (order == null) {
            throw new BusinessException("住院证不存在");
        }
        if (!Objects.equals(AdmissionOrderStatusEnum.PENDING.getCode(), order.getOrderStatus())) {
            throw new BusinessException("住院证当前状态为「"
                    + AdmissionOrderStatusEnum.getLabelOrUnknown(order.getOrderStatus()) + "」，不能收治");
        }
        if (order.getValidUntil() != null && order.getValidUntil().isBefore(TimeUtil.nowSeconds())) {
            throw new BusinessException("住院证已于 " + order.getValidUntil() + " 过期，不能再收治，请重新开证");
        }
        return order;
    }

    private void markAdmitted(BizAdmissionOrder order, Long admissionId, Long admitDeptId, LocalDateTime admitTime) {
        // 重新取一次并再判状态：并发下两个入院处同时点"收治"时，靠这里的乐观判断挡住第二个人
        BizAdmissionOrder latest = bizAdmissionOrderMapper.selectById(order.getId());
        if (latest == null) {
            throw new BusinessException("住院证不存在");
        }
        if (!Objects.equals(AdmissionOrderStatusEnum.PENDING.getCode(), latest.getOrderStatus())) {
            throw new BusinessException("住院证已被收治或作废，不能重复收治");
        }
        latest.setOrderStatus(AdmissionOrderStatusEnum.ADMITTED.getCode());
        latest.setAdmissionId(admissionId);
        latest.setAdmitTime(admitTime);
        latest.setAdmitDeptId(admitDeptId);
        bizAdmissionOrderMapper.updateById(latest);
        log.info("住院证已收治 orderNo={} admissionId={} admitDeptId={}",
                latest.getOrderNo(), admissionId, admitDeptId);
    }

    private void markAdmittedByPatient(Long patientId, Long admissionId, LocalDateTime admitTime) {
        if (patientId == null || admissionId == null) {
            return;
        }
        List<BizBedWait> rows = bizBedWaitMapper.selectList(new LambdaQueryWrapper<BizBedWait>()
                .eq(BizBedWait::getDelFlag, 0)
                .eq(BizBedWait::getPatientId, patientId)
                .in(BizBedWait::getWaitStatus, BedWaitStatusEnum.PENDING.getCode(), BedWaitStatusEnum.ARRANGED.getCode()));
        if (rows.isEmpty()) {
            return;
        }
        LocalDateTime time = TimeUtil.toSeconds(admitTime == null ? LocalDateTime.now() : admitTime);
        for (BizBedWait w : rows) {
            BizBedWait upd = new BizBedWait();
            upd.setId(w.getId());
            upd.setWaitStatus(BedWaitStatusEnum.ADMITTED.getCode());
            upd.setAdmissionId(admissionId);
            upd.setAdmitTime(time);
            bizBedWaitMapper.updateById(upd);

            LambdaUpdateWrapper<BizBedAllocate> allocUpd = new LambdaUpdateWrapper<>();
            allocUpd.eq(BizBedAllocate::getWaitId, w.getId())
                    .eq(BizBedAllocate::getAllocStatus, BedAllocateStatusEnum.RESERVED.getCode())
                    .set(BizBedAllocate::getAllocStatus, BedAllocateStatusEnum.ADMITTED.getCode())
                    .set(BizBedAllocate::getAdmissionId, admissionId);
            bedCenterMapper.update(null, allocUpd);
        }
        log.info("入院回填队列：patientId={} 收治={} 条，admissionId={}", patientId, rows.size(), admissionId);
    }

    private SettlementStateVO settlementState(Long admissionId) {
        // 结算状态口径归收费域，住院域不再自建账单/流水查询，避免两套口径漂移
        return chargeFacadeService.state(admissionId);
    }
}