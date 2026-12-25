package com.his.inpatient.service.impl;

import cn.hutool.json.JSONUtil;
import com.his.spi.service.PatientFacadeService;
import com.his.spi.vo.PatientMasterVO;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.enums.*;
import com.his.common.constant.SubmitVetoConst;
import com.his.common.exception.BusinessException;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.ClinicalVetoService;
import com.his.spi.vo.ClinicalRuleHitVO;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.inpatient.dto.*;
import com.his.inpatient.entity.*;
import com.his.common.enums.InpatientRecordStatusEnum;
import com.his.common.enums.InpatientRecordTypeEnum;
import com.his.common.enums.SummaryStatusEnum;
import com.his.inpatient.mapper.*;
import com.his.inpatient.service.InpatientRecordService;
import com.his.inpatient.support.RecordStructuredFields;
import com.his.inpatient.vo.InpatientRecordVO;
import com.his.inpatient.vo.InpatientRecordDetailVO;
import com.his.inpatient.vo.InpatientRecordLogVO;
import com.his.inpatient.vo.RecordQualityStatVO;
import com.his.inpatient.vo.InpatOverdueDraftVO;
import com.his.inpatient.vo.InpatMissingDischargeRecordVO;
import com.his.inpatient.vo.InpatDraftOverduePayloadVO;
import com.his.inpatient.vo.InpatDischargeMissingPayloadVO;
import com.his.common.vo.CodeOptionVO;
import com.his.spi.vo.WardVO;
import com.his.spi.dto.SignCommandDTO;
import com.his.common.entity.CurrentUser;
import com.his.common.support.EmpTitleCode;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.EmrSignatureFacadeService;
import com.his.spi.service.QcMissingDischargeRecordFacadeService;
import com.his.spi.dto.QcMissingDischargeRecordDTO;
import com.his.spi.service.SysMessageService;
import com.his.spi.service.SystemFacadeService;
import com.his.common.utils.UserUtils;
import com.his.spi.vo.EmployeeBriefVO;
import com.his.spi.vo.EmployeePostBriefVO;
import com.his.spi.vo.RoleBriefVO;
import com.his.spi.vo.SignatureVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 住院病历文书服务实现（P2）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InpatientRecordServiceImpl extends ServiceImpl<BizInpatientRecordMapper, BizInpatientRecord> implements InpatientRecordService {

    private final PatientFacadeService patientFacadeService;

    /**
     * 临床规则否决端口（实现在 his-ms-clinical）：文书提交前跑全量质控规则
     */
    private final ClinicalVetoService clinicalVetoService;
    private final RedisSequenceService redisSequenceService;
    private final DeptScopeService deptScopeService;
    /**
     * 员工岗位/角色只读取数：催办收件人必须落在生效中的临床医生岗位上（不在则按科室回落）
     */
    private final SystemFacadeService systemFacadeService;
    private final BizInpatientRecordMapper bizInpatientRecordMapper;
    private final BizInpatientRecordLogMapper bizInpatientRecordLogMapper;
    private final BizNursingRecordMapper bizNursingRecordMapper;
    private final BizAdmissionMapper bizAdmissionMapper;
    /**
     * 出院记录允许「出院后 24 小时内补录」：补录签名后回填出院单的病历外键，
     * 否则出院单永远挂着空 record_id，后续质控/病案调阅只能靠住院号猜。
     */
    private final BizDischargeMapper bizDischargeMapper;
    private final SysBedMapper sysBedMapper;
    /**
     * 病案首页 + 首页诊断明细：出院记录上录的诊断要能自动带进首页，
     * 否则医生写完出院记录还得去首页再录一遍，结算闸门（首页主诊断编码）就卡在"没人录"上。
     * <p>回填**只填空位**：编码员已录/已修订的编码一律不动（那是医保上传口径，不能被临床文本覆盖）。
     */
    private final BizInpatientSummaryMapper bizInpatientSummaryMapper;
    private final BizInpatientDiagnosisMapper bizInpatientDiagnosisMapper;
    /**
     * 电子签名（P5.5）：提交即签名、归档补签、签名即锁定
     */
    private final EmrSignatureFacadeService signatureService;
    /**
     * 超时草稿催办消息投递（窄端口，跨模块只发消息不碰对方表）
     */
    private final SysMessageService sysMessageService;
    /**
     * 病案时限缺陷登记（窄端口，实现在 his-ms-clinical）：出院记录整份缺失 → 落一张 F08 质控单。
     * 质控单落库归质控域，住院侧只提供「谁、超时多久」这些事实。
     */
    private final QcMissingDischargeRecordFacadeService qcMissingDischargeRecordFacadeService;

    /**
     * 出院记录「应建而未建」回看窗口（天）。
     * <p>只兜近期：首次上线若扫全库，历史存量会一次性变成几百条催办 + 几百张质控单。
     */
    @Value("${his.discharge.missing-record-lookback-days:7}")
    private int missingRecordLookbackDays;

    // 保存（新增 / 修改）

    /**
     * 签名状态文案：未知码值渲染成「未知(n)」，不回落成"未签名" —— 那是两次不同的事实
     */
    private static String signStatusText(Integer signStatus) {
        return ObjectSignStatusEnum.getLabel(signStatus);
    }

    /**
     * 已签名时给前端一句能照做的话；没锁死时返回 null（前端不显示提示条）
     */
    private static String signLockHint(BizInpatientRecord r) {
        if (!Objects.equals(1, r.getSignStatus())) {
            return null;
        }
        return "本文书已于 " + r.getSignedTime() + " 完成电子签名（签名即锁定），内容不可再修改；"
                + "如确需更正，请先在「签名验签」作废该签名，再修改并重新提交";
    }

    private static String asText(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof BigDecimal bd) {
            return bd.stripTrailingZeros().toPlainString();
        }
        return String.valueOf(v);
    }

    private static String rateText(BigDecimal rate) {
        return rate == null ? "" : rate.toPlainString() + "%";
    }

    // 校验

    // 查询

    @Override
    @Transactional(rollbackFor = Exception.class)
    public InpatientRecordDetailVO save(InpatientRecordUpsertDTO dto) {
        if (dto.getId() == null) {
            return create(dto);
        }
        return update(dto);
    }

    private InpatientRecordDetailVO create(InpatientRecordUpsertDTO dto) {
        // B-条件必填：save 按 dto.id 分新增/修改，此项只在新增分支必填，挂 @NotNull 会把合法的修改请求挡成 400，保留
        if (dto.getAdmissionId() == null) {
            throw new BusinessException("入院ID不能为空");
        }
        // B-条件必填：同上，文书类型只在新增分支必填，DTO 注解无法表达分支，保留
        if (dto.getRecordType() == null) {
            throw new BusinessException("文书类型不能为空");
        }
        if (InpatientRecordTypeEnum.isConsultRecord(dto.getRecordType())) {
            throw new BusinessException("会诊记录由会诊完成时自动回写，不支持手工新增；"
                    + "请在「住院会诊」里申请并由会诊科室完成");
        }
        if (InpatientRecordTypeEnum.isTransferRecord(dto.getRecordType())) {
            throw new BusinessException("转科记录由转科接收时自动回写，不支持手工新增；"
                    + "请在「转科 / 交接班」里发起并由转入科室接收");
        }

        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizAdmission admission = bizAdmissionMapper.selectById(dto.getAdmissionId());
        if (admission == null) {
            throw new BusinessException("入院记录不存在");
        }
        PatientMasterVO patient = patientFacadeService.getPatient(admission.getPatientId());
        if (patient == null) {
            throw new BusinessException("患者不存在");
        }

        BizInpatientRecord record = new BizInpatientRecord();
        record.setRecordNo(nextRecordNo());
        record.setAdmissionId(admission.getAdmissionId());
        record.setPatientId(admission.getPatientId());
        record.setPatientNo(patient.getPatientNo());
        record.setPatientName(patient.getPatientName());
        record.setGender(patient.getGender());
        fillAge(record, patient);

        // 归属快照：文书上写下的必须是"书写当时"的科室/病区/床位（换床、转科不该追溯改历史文书）
        Long deptId = admission.getDeptId();
        String deptName = null;
        String wardName = null;
        if (admission.getWardId() != null) {
            WardVO ward = sysBedMapper.selectWardById(admission.getWardId());
            if (ward != null) {
                wardName = ward.getWardName();
                deptName = ward.getDeptName();
                if (deptId == null) {
                    deptId = ward.getDeptId();
                }
            }
        }
        record.setDeptId(deptId);
        record.setDeptName(deptName);
        record.setWardId(admission.getWardId());
        record.setWardName(wardName);
        String bedNo = null;
        if (admission.getBedId() != null) {
            SysBed bed = sysBedMapper.selectById(admission.getBedId());
            if (bed != null) {
                bedNo = bed.getBedNo();
            }
        }
        record.setBedNo(bedNo);

        record.setRecordType(dto.getRecordType());
        record.setRecordTitle(TextUtil.hasText(dto.getRecordTitle())
                ? dto.getRecordTitle() : InpatientRecordTypeEnum.getLabel(dto.getRecordType()));
        record.setRecordTime(TimeUtil.toSeconds(dto.getRecordTime() != null ? dto.getRecordTime() : LocalDateTime.now()));

        applyContent(record, dto);
        applyDiagnosisList(record, dto);
        record.setRecordStatus(RecordStatusEnum.DRAFT.getCode());
        record.setDoctorId(operatorUser.getEmployeeId());
        record.setDoctorName(operatorUser.getRealName());
        record.setRemark(dto.getRemark());

        // 新建入院记录时把患者档案里的过敏史带出来当初始值 —— 仍是医生可改的快照，
        // 但"忘填过敏史"这种最危险的缺项从源头少一次
        if (Objects.equals(1, dto.getRecordType())
                && !TextUtil.hasText(record.getAllergyHistory())
                && TextUtil.hasText(patient.getAllergyHistory())) {
            record.setAllergyHistory(patient.getAllergyHistory());
        }

        validateContent(record);
        bizInpatientRecordMapper.insert(record);
        writeActionLog(record, "创建");
        log.info("新建病历文书 recordNo={} admissionId={} type={} 医生={}",
                record.getRecordNo(), record.getAdmissionId(),
                InpatientRecordTypeEnum.getLabel(record.getRecordType()), record.getDoctorName());
        return detail(record.getId());
    }

    private InpatientRecordDetailVO update(InpatientRecordUpsertDTO dto) {
        BizInpatientRecord record = bizInpatientRecordMapper.selectById(dto.getId());
        if (record == null) {
            throw new BusinessException("病历文书不存在");
        }
        if (InpatientRecordStatusEnum.isArchived(record.getRecordStatus())) {
            throw new BusinessException("病历文书 " + record.getRecordNo()
                    + " 已归档，不允许修改（归档是单向门；如确需更正请走病案室流程）");
        }
        // 签名即锁定：锁挂在**内容**上，而不是挂在"已归档"这个状态字段上。
        // 只有这一条能防住"已提交（但还没归档）的病历被悄悄改掉"——
        // 归档单向门管不到这一段，而这一段恰恰是签名生效的区间。
        if (Objects.equals(1, record.getSignStatus())) {
            throw new BusinessException("病历文书 " + record.getRecordNo()
                    + " 已由 " + record.getDoctorName() + " 签名（" + record.getSignedTime()
                    + "），签名即锁定，不允许修改；如确需更正，请先在「签名验签」作废该签名"
                    + "（作废会留痕并解除锁定），改完重新提交");
        }
        if (dto.getRecordType() != null && !Objects.equals(dto.getRecordType(), record.getRecordType())) {
            throw new BusinessException("不能修改文书类型（改类型 = 换一份文书，会毁掉质控统计口径）；请另建新文书");
        }

        // 逐字段 diff：先留痕，再落库（顺序反过来，异常时日志和库会不一致）
        List<BizInpatientRecordLog> changes = diffContent(record, dto);
        record.setRecordTitle(TextUtil.hasText(dto.getRecordTitle())
                ? dto.getRecordTitle() : record.getRecordTitle());
        if (dto.getRecordTime() != null) {
            record.setRecordTime(TimeUtil.toSeconds(dto.getRecordTime()));
        }
        record.setRemark(dto.getRemark());
        applyContent(record, dto);
        applyDiagnosisList(record, dto);

        validateContent(record);
        bizInpatientRecordMapper.updateById(record);
        for (BizInpatientRecordLog row : changes) {
            bizInpatientRecordLogMapper.insert(row);
        }
        if (!changes.isEmpty()) {
            CurrentUser operatorUser = UserUtils.getCurrentUser();
            if (operatorUser == null) {
                throw new BusinessException("当前用户信息不存在");
            }
            log.info("修改病历文书 recordNo={} 变更字段数={} 医生={}",
                    record.getRecordNo(), changes.size(), operatorUser.getRealName());
        }
        return detail(record.getId());
    }

    /**
     * 把入参内容拷到实体（"传什么覆盖什么"，不传 = 置空，配合逐字段 diff 才留得住"医生删掉了主诉"）
     */
    private void applyContent(BizInpatientRecord record, InpatientRecordUpsertDTO dto) {
        record.setChiefComplaint(dto.getChiefComplaint());
        record.setPresentIllness(dto.getPresentIllness());
        record.setPastHistory(dto.getPastHistory());
        record.setPersonalHistory(dto.getPersonalHistory());
        record.setFamilyHistory(dto.getFamilyHistory());
        record.setAllergyHistory(dto.getAllergyHistory());
        record.setTemperature(dto.getTemperature());
        record.setPulse(dto.getPulse());
        record.setRespiration(dto.getRespiration());
        record.setSystolicPressure(dto.getSystolicPressure());
        record.setDiastolicPressure(dto.getDiastolicPressure());
        record.setHeight(dto.getHeight());
        record.setWeight(dto.getWeight());
        record.setGeneralCondition(dto.getGeneralCondition());
        record.setSkinMucosa(dto.getSkinMucosa());
        record.setHeadNeck(dto.getHeadNeck());
        record.setChestLung(dto.getChestLung());
        record.setHeart(dto.getHeart());
        record.setAbdomen(dto.getAbdomen());
        record.setSpineLimbs(dto.getSpineLimbs());
        record.setNervousSystem(dto.getNervousSystem());
        record.setSpecialistExam(dto.getSpecialistExam());
        record.setAuxiliaryExam(dto.getAuxiliaryExam());
        record.setDiagnosisName(dto.getDiagnosisName());
        record.setDiagnosisCode(dto.getDiagnosisCode());
        record.setTreatmentPlan(dto.getTreatmentPlan());
        record.setCourseNote(dto.getCourseNote());
    }

    /**
     * 出院 / 死亡记录的诊断处理（三步，顺序不能换）：
     * <ol>
     *   <li>把「主诊断 + 其他诊断」规范化后存成本文书的 <b>诊断快照</b>（diagnosis_list）——
     *       签名后内容冻结，打印要能复现当时那张纸；病案首页上的诊断会被编码员继续修订，不能直接借读；</li>
     *   <li>主诊断回填到 {@code diagnosis_code / diagnosis_name}——列表行、DRG 预分组、历史打印都读这两列；</li>
     *   <li>病案首页的**空位**顺手带过去（主诊断编码为空才填、诊断明细为空才插）——
     *       编码员已录/已修订的医保贯标编码一律不动，那是上传医保的口径，不能被临床文本覆盖。</li>
     * </ol>
     */
    private void applyDiagnosisList(BizInpatientRecord record, InpatientRecordUpsertDTO dto) {
        if (!InpatientRecordTypeEnum.isDischargeOrDeath(record.getRecordType())) {
            return;
        }
        List<InpatientRecordDiagnosisItemDTO> raw = dto.getDiagnoses();
        List<InpatientRecordDiagnosisItemDTO> items = new ArrayList<>();
        if (raw != null) {
            for (InpatientRecordDiagnosisItemDTO item : raw) {
                if (item == null || !TextUtil.hasText(item.getIcdName())) {
                    continue;
                }
                InpatientRecordDiagnosisItemDTO one = new InpatientRecordDiagnosisItemDTO();
                one.setDiagType(Objects.equals(2, item.getDiagType()) ? 2 : 1);
                one.setIcdCode(TextUtil.cutToNull(item.getIcdCode(), 32));
                one.setIcdName(TextUtil.cut(item.getIcdName(), 200));
                items.add(one);
            }
        }
        // 老前端只传单条 diagnosisName / diagnosisCode：按主诊断单条处理，别把已填的诊断清掉
        if (items.isEmpty() && TextUtil.hasText(record.getDiagnosisName())) {
            InpatientRecordDiagnosisItemDTO one = new InpatientRecordDiagnosisItemDTO();
            one.setDiagType(1);
            one.setIcdCode(TextUtil.cutToNull(record.getDiagnosisCode(), 32));
            one.setIcdName(TextUtil.cut(record.getDiagnosisName(), 200));
            items.add(one);
        }
        if (items.isEmpty()) {
            record.setDiagnosisList(null);
            return;
        }
        // 主诊断只留一条：多条标 1 的取第一条降级为其他诊断，避免首页出现两个"主要诊断"
        InpatientRecordDiagnosisItemDTO main = null;
        for (InpatientRecordDiagnosisItemDTO item : items) {
            if (Objects.equals(1, item.getDiagType())) {
                if (main == null) {
                    main = item;
                } else {
                    item.setDiagType(2);
                }
            }
        }
        if (main == null) {
            main = items.get(0);
            main.setDiagType(1);
        }
        record.setDiagnosisList(JSONUtil.toJsonStr(items));
        record.setDiagnosisName(main.getIcdName());
        record.setDiagnosisCode(main.getIcdCode());
        backfillSummaryDiagnosis(record.getAdmissionId(), items);
    }

    /**
     * 把出院记录的诊断带进病案首页（**只填空位**）。
     *
     * <p>为什么需要这一步：结算闸门卡的是首页 {@code main_diagnosis_code}，而这个字段归病案室编码。
     * 医生在出院记录上已经写清楚了主诊断，首页却空着，就会出现"病历写完了、结算办不了"。
     * 反过来，如果编码员已经录过（含医保贯标 ybCode、CC/MCC 级别），一个字都不能动。
     */
    private void backfillSummaryDiagnosis(Long admissionId, List<InpatientRecordDiagnosisItemDTO> items) {
        if (admissionId == null || items.isEmpty()) {
            return;
        }
        InpatientRecordDiagnosisItemDTO main = items.stream()
                .filter(i -> Objects.equals(1, i.getDiagType())).findFirst().orElse(items.get(0));
        BizInpatientSummary summary = bizInpatientSummaryMapper.selectOne(
                new LambdaQueryWrapper<BizInpatientSummary>()
                        .eq(BizInpatientSummary::getAdmissionId, admissionId)
                        .last("LIMIT 1"));
        if (summary != null && !TextUtil.hasText(summary.getMainDiagnosisCode())
                && TextUtil.hasText(main.getIcdCode())) {
            summary.setMainDiagnosisCode(main.getIcdCode());
            summary.setMainDiagnosisName(main.getIcdName());
            bizInpatientSummaryMapper.updateById(summary);
        }
        // 明细只在整份为空时补：有行说明编码员在编，逐行改会把 ccLevel / 入院病情一起洗掉
        Long existing = bizInpatientDiagnosisMapper.selectCount(
                new LambdaQueryWrapper<BizInpatientDiagnosis>()
                        .eq(BizInpatientDiagnosis::getAdmissionId, admissionId));
        if (existing != null && existing > 0) {
            return;
        }
        int seq = 1;
        for (InpatientRecordDiagnosisItemDTO item : items) {
            BizInpatientDiagnosis row = new BizInpatientDiagnosis();
            row.setAdmissionId(admissionId);
            row.setSeqNo(Objects.equals(1, item.getDiagType()) ? 1 : ++seq);
            row.setDiagType(item.getDiagType());
            row.setIcdCode(item.getIcdCode());
            row.setIcdName(item.getIcdName());
            bizInpatientDiagnosisMapper.insert(row);
        }
    }

    /**
     * 内容校验。入院记录的必填要素是**服务层强制**的（不是前端提醒）：
     * 主诉 / 现病史 / 既往史 / 过敏史 / 诊断 + 五项体征，一次说清缺哪几项。
     */
    private void validateContent(BizInpatientRecord record) {
        int type = record.getRecordType() == null ? 0 : record.getRecordType();

        // 会诊记录（9）是**系统文书**：只由会诊完成时回写，不接受手工新增/修改。
        // 允许手工写，就会出现"会诊表里没有这次会诊、病历里却有一份会诊记录"的假证据。
        if (InpatientRecordTypeEnum.isConsultRecord(type)) {
            throw new BusinessException("会诊记录由会诊完成时自动回写，不支持手工新增或修改；"
                    + "请在「住院会诊」里申请并由会诊科室完成");
        }

        // 转科记录（10）同理：只由转科「接收」时回写。
        // 手工能写，就会出现"转科表里没有这次转科、病历里却有一份转科记录"的假证据 ——
        // 而转科记录恰恰是病案首页"入院科别 / 出院科别"的推断依据。
        if (InpatientRecordTypeEnum.isTransferRecord(type)) {
            throw new BusinessException("转科记录由转科接收时自动回写，不支持手工新增或修改；"
                    + "请在「转科 / 交接班」里发起并由转入科室接收");
        }

        // 保留（类别③业务规则 + 类别①条件必填）：这一组是入院记录（type=1）独有的三甲评审硬口径要素，
        // 且校验对象是服务端组装好的文书实体（不是入参字段），注解校验覆盖不到
        if (type == 1) {
            List<String> missing = new ArrayList<>();
            if (!TextUtil.hasText(record.getChiefComplaint())) {
                missing.add("主诉");
            }
            if (!TextUtil.hasText(record.getPresentIllness())) {
                missing.add("现病史");
            }
            if (!TextUtil.hasText(record.getPastHistory())) {
                missing.add("既往史");
            }
            if (!TextUtil.hasText(record.getAllergyHistory())) {
                missing.add("过敏史（无过敏史也必须显式写「否认」，不允许留空代替）");
            }
            if (!TextUtil.hasText(record.getDiagnosisName())) {
                missing.add("诊断名称");
            }
            if (record.getTemperature() == null) {
                missing.add("体温");
            }
            if (record.getPulse() == null) {
                missing.add("脉搏");
            }
            if (record.getRespiration() == null) {
                missing.add("呼吸");
            }
            if (record.getSystolicPressure() == null || record.getDiastolicPressure() == null) {
                missing.add("血压");
            }
            if (!missing.isEmpty()) {
                throw new BusinessException("入院记录缺少必填要素：" + String.join("、", missing));
            }
        }

        // 保留（类别①条件必填）：诊断名称只对「要求诊断的文书类型」必填，是否必填取决于同批内容
        if (InpatientRecordTypeEnum.requiresDiagnosis(type) && !TextUtil.hasText(record.getDiagnosisName())) {
            throw new BusinessException(InpatientRecordTypeEnum.getLabelOrUnknown(type) + "必须填写诊断名称");
        }

        // 保留（类别③）：体征值域与「收缩压>舒张压」是临床取值合理性规则，注解（@Max 一类）表达不了成对比较
        if (record.getTemperature() != null
                && (record.getTemperature().compareTo(new BigDecimal("34")) < 0
                || record.getTemperature().compareTo(new BigDecimal("43")) > 0)) {
            throw new BusinessException("体温取值超出可信范围（34~43℃），请核对单位（℃）");
        }
        if (record.getPulse() != null && (record.getPulse() < 20 || record.getPulse() > 250)) {
            throw new BusinessException("脉搏取值超出可信范围（20~250 次/分），请核对");
        }
        if (record.getRespiration() != null && (record.getRespiration() < 5 || record.getRespiration() > 80)) {
            throw new BusinessException("呼吸取值超出可信范围（5~80 次/分），请核对");
        }
        if (record.getSystolicPressure() != null && record.getDiastolicPressure() != null
                && record.getSystolicPressure() <= record.getDiastolicPressure()) {
            throw new BusinessException("收缩压必须大于舒张压（当前 "
                    + record.getSystolicPressure() + "/" + record.getDiastolicPressure() + "）");
        }
    }

    @Override
    public InpatientRecordDetailVO detail(Long id) {
        BizInpatientRecord record = bizInpatientRecordMapper.selectById(id);
        if (record == null) {
            throw new BusinessException("病历文书不存在");
        }
        return toDetail(record);
    }

    @Override
    public IPage<InpatientRecordVO> listPage(InpatientRecordPageQueryDTO query) {
        // 科室数据权限收口（M6）：文书归属科室（dept_id），受限角色只看授权科室的文书。
        // scopeDeptIds 是服务端专用字段，先清掉前端可能伪造的值。
        query.setScopeDeptIds(deptScopeService.isScoped()
                ? List.copyOf(deptScopeService.allowedDeptIds()) : null);
        IPage<BizInpatientRecord> page = bizInpatientRecordMapper.selectRecordPage(
                new Page<>(query.getPageNum(), query.getPageSize()), query);
        List<InpatientRecordVO> rows = new ArrayList<>(page.getRecords().size());
        for (BizInpatientRecord r : page.getRecords()) {
            rows.add(toRow(r));
        }
        Page<InpatientRecordVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(rows);
        return result;
    }

    private InpatientRecordVO toRow(BizInpatientRecord r) {
        InpatientRecordVO vo = new InpatientRecordVO();
        vo.setId(r.getId());
        vo.setRecordNo(r.getRecordNo());
        vo.setAdmissionId(r.getAdmissionId());
        vo.setPatientId(r.getPatientId());
        vo.setPatientName(r.getPatientName());
        vo.setWardName(r.getWardName());
        vo.setBedNo(r.getBedNo());
        vo.setRecordType(r.getRecordType());
        vo.setRecordTypeText(InpatientRecordTypeEnum.getLabel(r.getRecordType()));
        vo.setRecordTitle(r.getRecordTitle());
        vo.setRecordTime(r.getRecordTime());
        vo.setRecordStatus(r.getRecordStatus());
        vo.setRecordStatusText(SummaryStatusEnum.getLabel(r.getRecordStatus()));
        vo.setDoctorName(r.getDoctorName());
        vo.setChiefComplaint(r.getChiefComplaint());
        vo.setDiagnosisName(r.getDiagnosisName());
        vo.setArchiveTime(r.getArchiveTime());
        vo.setArchiveByName(r.getArchiveByName());
        vo.setSignStatus(r.getSignStatus());
        vo.setSignStatusText(signStatusText(r.getSignStatus()));
        vo.setSignId(r.getSignId());
        vo.setSignedTime(r.getSignedTime());
        fillStructured(r, vo::setStructuredFilled, vo::setStructuredTotal,
                vo::setStructuredRate, vo::setStructuredRateText, vo::setMissingLabels);
        fillButtons(vo::setCanEdit, vo::setCanSubmit, vo::setCanArchive, r.getRecordStatus(), r.getSignStatus());
        return vo;
    }

    // 提交 / 归档

    private InpatientRecordDetailVO toDetail(BizInpatientRecord r) {
        InpatientRecordDetailVO vo = new InpatientRecordDetailVO();
        vo.setId(r.getId());
        vo.setRecordNo(r.getRecordNo());
        vo.setAdmissionId(r.getAdmissionId());
        vo.setPatientId(r.getPatientId());
        vo.setPatientNo(r.getPatientNo());
        vo.setPatientName(r.getPatientName());
        vo.setGender(r.getGender());
        vo.setGenderText(SysGenderEnum.getLabel(r.getGender()));
        vo.setAge(r.getAge());
        vo.setAgeUnit(r.getAgeUnit());
        vo.setAgeUnitText(AgeUnitEnum.getLabel(r.getAgeUnit()));
        vo.setAgeText(r.getAge() == null ? "" : r.getAge() + AgeUnitEnum.getLabel(r.getAgeUnit()));
        vo.setDeptName(r.getDeptName());
        vo.setWardName(r.getWardName());
        vo.setBedNo(r.getBedNo());
        vo.setRecordType(r.getRecordType());
        vo.setRecordTypeText(InpatientRecordTypeEnum.getLabel(r.getRecordType()));
        vo.setRecordTitle(r.getRecordTitle());
        vo.setRecordTime(r.getRecordTime());
        vo.setChiefComplaint(r.getChiefComplaint());
        vo.setPresentIllness(r.getPresentIllness());
        vo.setPastHistory(r.getPastHistory());
        vo.setPersonalHistory(r.getPersonalHistory());
        vo.setFamilyHistory(r.getFamilyHistory());
        vo.setAllergyHistory(r.getAllergyHistory());
        vo.setTemperature(r.getTemperature());
        vo.setPulse(r.getPulse());
        vo.setRespiration(r.getRespiration());
        vo.setSystolicPressure(r.getSystolicPressure());
        vo.setDiastolicPressure(r.getDiastolicPressure());
        vo.setHeight(r.getHeight());
        vo.setWeight(r.getWeight());
        vo.setVitalSignsText(vitalText(r));
        vo.setGeneralCondition(r.getGeneralCondition());
        vo.setSkinMucosa(r.getSkinMucosa());
        vo.setHeadNeck(r.getHeadNeck());
        vo.setChestLung(r.getChestLung());
        vo.setHeart(r.getHeart());
        vo.setAbdomen(r.getAbdomen());
        vo.setSpineLimbs(r.getSpineLimbs());
        vo.setNervousSystem(r.getNervousSystem());
        vo.setSpecialistExam(r.getSpecialistExam());
        vo.setAuxiliaryExam(r.getAuxiliaryExam());
        vo.setDiagnosisName(r.getDiagnosisName());
        vo.setDiagnosisCode(r.getDiagnosisCode());
        vo.setTreatmentPlan(r.getTreatmentPlan());
        vo.setCourseNote(r.getCourseNote());
        vo.setRecordStatus(r.getRecordStatus());
        vo.setRecordStatusText(SummaryStatusEnum.getLabel(r.getRecordStatus()));
        vo.setDoctorName(r.getDoctorName());
        vo.setSubmitTime(r.getSubmitTime());
        vo.setArchiveTime(r.getArchiveTime());
        vo.setArchiveByName(r.getArchiveByName());
        vo.setRemark(r.getRemark());
        vo.setSignStatus(r.getSignStatus());
        vo.setSignStatusText(signStatusText(r.getSignStatus()));
        vo.setSignId(r.getSignId());
        vo.setSignedTime(r.getSignedTime());
        vo.setSignLockHint(signLockHint(r));
        fillAdmissionNo(vo, r);
        fillDischargeExtra(vo, r);
        fillStructured(r, vo::setStructuredFilled, vo::setStructuredTotal,
                vo::setStructuredRate, vo::setStructuredRateText, vo::setMissingLabels);
        vo.setElements(elementDetails(r));
        fillButtons(vo::setCanEdit, vo::setCanSubmit, vo::setCanArchive, r.getRecordStatus(), r.getSignStatus());
        return vo;
    }

    /**
     * 住院号：任何文书详情都要带。待办、催办里只给了「几床」，没有住院号就分不清同名患者。
     */
    private void fillAdmissionNo(InpatientRecordDetailVO vo, BizInpatientRecord r) {
        if (r.getAdmissionId() == null) {
            return;
        }
        BizAdmission admission = bizAdmissionMapper.selectById(r.getAdmissionId());
        if (admission != null) {
            vo.setAdmissionNo(admission.getAdmissionNo());
        }
    }

    /**
     * 出院 / 死亡记录的补充出参：入院诊断（来自入院登记）、出院诊断明细（文书快照）、上级审签状态。
     * <p>其他文书类型不填：这几项是出院环节文书专有，不该出现在日常病程的详情里。
     */
    private void fillDischargeExtra(InpatientRecordDetailVO vo, BizInpatientRecord r) {
        if (!InpatientRecordTypeEnum.isDischargeOrDeath(r.getRecordType())) {
            vo.setCanSeniorReview(false);
            return;
        }
        BizAdmission admission = r.getAdmissionId() == null ? null : bizAdmissionMapper.selectById(r.getAdmissionId());
        if (admission != null) {
            vo.setAdmitDiagnosisCode(admission.getAdmitDiagnosisCode());
            vo.setAdmitDiagnosisName(TextUtil.hasText(admission.getAdmitDiagnosisName())
                    ? admission.getAdmitDiagnosisName() : admission.getDiagnosis());
        }
        List<InpatientRecordDetailVO.DiagnosisVO> diagnoses = new ArrayList<>();
        if (TextUtil.hasText(r.getDiagnosisList())) {
            try {
                for (Object obj : JSONUtil.parseArray(r.getDiagnosisList())) {
                    cn.hutool.json.JSONObject row = (cn.hutool.json.JSONObject) obj;
                    InpatientRecordDetailVO.DiagnosisVO d = new InpatientRecordDetailVO.DiagnosisVO();
                    Integer diagType = row.getInt("diagType");
                    d.setDiagType(diagType);
                    d.setDiagTypeText(CdrDiagTypeEnum.getLabel(diagType));
                    d.setIcdCode(row.getStr("icdCode"));
                    d.setIcdName(row.getStr("icdName"));
                    diagnoses.add(d);
                }
            } catch (Exception ex) {
                log.warn("[病历详情] 诊断快照解析失败 recordNo={} 原文={}", r.getRecordNo(), r.getDiagnosisList(), ex);
            }
        }
        // 历史文书只有单条诊断：照样渲染成一行主诊断，前端不必再写一套兜底
        if (diagnoses.isEmpty() && TextUtil.hasText(r.getDiagnosisName())) {
            InpatientRecordDetailVO.DiagnosisVO d = new InpatientRecordDetailVO.DiagnosisVO();
            d.setDiagType(CdrDiagTypeEnum.MAIN.getCode());
            d.setDiagTypeText(CdrDiagTypeEnum.MAIN.getLabel());
            d.setIcdCode(r.getDiagnosisCode());
            d.setIcdName(r.getDiagnosisName());
            diagnoses.add(d);
        }
        vo.setDiagnoses(diagnoses);
        vo.setSeniorDoctorName(r.getSeniorDoctorName());
        vo.setSeniorSignStatus(r.getSeniorSignStatus());
        vo.setSeniorSignStatusText(ObjectSignStatusEnum.getLabel(r.getSeniorSignStatus()));
        vo.setSeniorSignId(r.getSeniorSignId());
        vo.setSeniorReviewTime(r.getSeniorReviewTime());
        vo.setSeniorSignedTime(r.getSeniorSignedTime());
        // 已归档的文书不再提示审签：归档是既成事实，追签只会让存量记录全变成"待审签"噪音
        vo.setCanSeniorReview(Objects.equals(1, r.getSignStatus())
                && !InpatientRecordStatusEnum.isArchived(r.getRecordStatus())
                && !Objects.equals(ObjectSignStatusEnum.SIGNED.getCode(), r.getSeniorSignStatus()));
    }

    private String vitalText(BizInpatientRecord r) {
        if (r.getTemperature() == null && r.getPulse() == null && r.getRespiration() == null
                && r.getSystolicPressure() == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (r.getTemperature() != null) {
            sb.append("T").append(r.getTemperature()).append("℃ ");
        }
        if (r.getPulse() != null) {
            sb.append("P").append(r.getPulse()).append("次/分 ");
        }
        if (r.getRespiration() != null) {
            sb.append("R").append(r.getRespiration()).append("次/分 ");
        }
        if (r.getSystolicPressure() != null && r.getDiastolicPressure() != null) {
            sb.append("BP").append(r.getSystolicPressure()).append("/").append(r.getDiastolicPressure()).append("mmHg");
        }
        return sb.toString().trim();
    }

    private List<InpatientRecordDetailVO.ElementVO> elementDetails(BizInpatientRecord r) {
        List<InpatientRecordDetailVO.ElementVO> list = new ArrayList<>();
        Map<String, String> groups = RecordStructuredFields.groupLabels();
        for (RecordStructuredFields.KeyElement e : RecordStructuredFields.elementsFor(r.getRecordType())) {
            InpatientRecordDetailVO.ElementVO el = new InpatientRecordDetailVO.ElementVO();
            el.setCode(e.code());
            el.setLabel(e.label());
            el.setGroup(e.group());
            el.setGroupLabel(groups.getOrDefault(e.group(), e.group()));
            Object value = e.getter().apply(r);
            el.setFilled(RecordStructuredFields.isFilled(value));
            el.setValue(RecordStructuredFields.isFilled(value) ? String.valueOf(value) : null);
            list.add(el);
        }
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int submit(InpatientRecordSubmitDTO dto, String pin) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        List<BizInpatientRecord> records = loadForBatch(dto.getIds());

        // 先全量校验再写：部分成功会让医生不知道哪些生效了
        for (BizInpatientRecord r : records) {
            if (!Objects.equals(RecordStatusEnum.DRAFT.getCode(), r.getRecordStatus())) {
                throw new BusinessException("文书 " + r.getRecordNo() + " 当前状态为「"
                        + SummaryStatusEnum.getLabelOrUnknown(r.getRecordStatus())
                        + "」，只有「草稿」可以提交");
            }
        }
        // 临床规则否决闸：与门诊结诊同一套规则（完整性/规范性/逻辑性），命中否决项就让医生先改。
        // 按「一份文书一份清单」分别报 —— 批量提交时医生要知道是哪份文书、哪几条。
        if (!Boolean.TRUE.equals(dto.getForceSubmit())) {
            for (BizInpatientRecord r : records) {
                assertNoClinicalVeto(r);
            }
        } else {
            log.warn("[病历提交] 操作者选择「仍要提交」，跳过临床规则否决闸：{}",
                    records.stream().map(BizInpatientRecord::getRecordNo).toList());
        }
        LocalDateTime now = TimeUtil.nowSeconds();
        Long empId = operatorUser.getEmployeeId();
        String name = operatorUser.getRealName();
        for (BizInpatientRecord r : records) {
            // **先把「已提交」落到库，再签名**。签名服务是从库里读状态做放行判断的，
            // 只改内存对象没用 —— 反过来的话 blockReason 会读到「还是草稿」，
            // 提交动作会被自己的签名校验拦死（这条不是理论，是实测踩出来的）。
            r.setRecordStatus(RecordStatusEnum.SUBMITTED.getCode());
            r.setSubmitTime(now);
            bizInpatientRecordMapper.updateById(r);

            SignatureVO sig = signOrFail(r, SignSceneEnum.SUBMIT,
                    "病历提交", pin);
            if (sig != null) {
                // 签名服务已经 UPDATE 过锚点。把新值同步回内存实体后再写一次，
                // 否则内存里的旧 signStatus=0 会在别处 updateById 时把锚点**覆盖回去**
                // （这是最难查的一类"签名莫名消失"）。
                r.setSignStatus(1);
                r.setSignId(sig.getId());
                r.setSignedTime(sig.getSignedTime());
                // 重新签名 = 内容变了，原上级审签审的是旧版本，一并失效（须由上级医师重新复签）
                r.setSeniorDoctorId(null);
                r.setSeniorDoctorName(null);
                r.setSeniorReviewTime(null);
                r.setSeniorSignStatus(ObjectSignStatusEnum.UNSIGNED.getCode());
                r.setSeniorSignId(null);
                r.setSeniorSignedTime(null);
                bizInpatientRecordMapper.updateById(r);
                backfillDischargeRecord(r);
                // 出院记录补齐签名 → 闭环「出院记录超时未建」催办。
                // 判重键是入院ID（这份缺陷按住院记，不按文书记），与扫描侧的 bizId 一致。
                if (Objects.equals(InpatientRecordTypeEnum.DISCHARGE_RECORD.getCode(), r.getRecordType())
                        && r.getAdmissionId() != null) {
                    try {
                        sysMessageService.closeTodoByBiz(BizTypeEnum.INPAT_DISCHARGE_MISSING.getType(),
                                r.getAdmissionId(), 1);
                    } catch (Exception ex) {
                        log.warn("[提交收尾] 关闭出院记录超时未建待办失败 admissionId={}", r.getAdmissionId(), ex);
                    }
                }
            }
            BizInpatientRecordLog row = actionLog(r, "提交");
            row.setUserId(empId);
            row.setUserName(name);
            row.setRemark(dto.getRemark());
            bizInpatientRecordLogMapper.insert(row);

            // 闭环「住院文书草稿超时」催办：文书已提交，名下待办置为已处理（与门诊病历结诊收尾同一口径）
            try {
                sysMessageService.closeTodoByBiz(BizTypeEnum.INPAT_DRAFT_OVERDUE.getType(), r.getId(), 1);
            } catch (Exception ex) {
                log.warn("[提交收尾] 关闭文书超时催办待办失败 recordNo={}", r.getRecordNo(), ex);
            }
        }
        log.info("提交病历文书 {} 份：{}", records.size(),
                records.stream().map(BizInpatientRecord::getRecordNo).toList());
        return records.size();
    }

    // 修改日志

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int archive(InpatientRecordArchiveDTO dto, String pin) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        List<BizInpatientRecord> records = loadForBatch(dto.getIds());

        for (BizInpatientRecord r : records) {
            if (!Objects.equals(RecordStatusEnum.SUBMITTED.getCode(), r.getRecordStatus())) {
                throw new BusinessException("文书 " + r.getRecordNo() + " 当前状态为「"
                        + SummaryStatusEnum.getLabelOrUnknown(r.getRecordStatus())
                        + "」，只有「已提交」可以归档（草稿请先提交）");
            }
        }
        // 归档是单向门：首页必填项缺失（F10-F13）、性别年龄与诊断矛盾（L01/L07）在归档前必须拦一次。
        // 提交闸拦过的那批规则这里会再跑一遍 —— 两者之间文书可能被改过，归档看的是最终版本。
        if (!Boolean.TRUE.equals(dto.getForceSubmit())) {
            for (BizInpatientRecord r : records) {
                assertNoClinicalVeto(r);
            }
        } else {
            log.warn("[病历归档] 操作者选择「仍要归档」，跳过临床规则否决闸：{}",
                    records.stream().map(BizInpatientRecord::getRecordNo).toList());
        }
        LocalDateTime now = TimeUtil.nowSeconds();
        Long empId = operatorUser.getEmployeeId();
        String name = operatorUser.getRealName();
        for (BizInpatientRecord r : records) {
            // 归档补签：正常情况下提交时已经签过，这里只兜住"提交时签名失败/历史数据"两种缺口。
            // 已签名的直接跳过（blockReason 会拒绝重复签，不能把整个归档批次拖挂）。
            if (!Objects.equals(1, r.getSignStatus())) {
                SignatureVO sig = signOrFail(r,
                        SignSceneEnum.ARCHIVE, "病历归档", pin);
                if (sig != null) {
                    r.setSignStatus(1);
                    r.setSignId(sig.getId());
                    r.setSignedTime(sig.getSignedTime());
                    backfillDischargeRecord(r);
                }
            }
            r.setRecordStatus(RecordStatusEnum.ARCHIVED.getCode());
            r.setArchiveTime(now);
            r.setArchiveBy(empId);
            r.setArchiveByName(name);
            bizInpatientRecordMapper.updateById(r);
            BizInpatientRecordLog row = actionLog(r, "归档");
            row.setUserId(empId);
            row.setUserName(name);
            row.setRemark(dto.getRemark());
            bizInpatientRecordLogMapper.insert(row);
        }
        log.info("归档病历文书 {} 份：{}", records.size(),
                records.stream().map(BizInpatientRecord::getRecordNo).toList());
        return records.size();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void seniorReview(InpatientRecordSeniorReviewDTO dto, String pin) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizInpatientRecord record = bizInpatientRecordMapper.selectById(dto.getId());
        if (record == null) {
            throw new BusinessException("病历文书不存在");
        }
        if (!InpatientRecordTypeEnum.isDischargeOrDeath(record.getRecordType())) {
            throw new BusinessException("只有出院记录 / 死亡记录需要上级审签，当前文书为「"
                    + InpatientRecordTypeEnum.getLabel(record.getRecordType(), "—") + "」");
        }
        if (!Objects.equals(1, record.getSignStatus())) {
            throw new BusinessException("须先由书写医师完成电子签名，才能提交上级审签");
        }
        if (Objects.equals(ObjectSignStatusEnum.SIGNED.getCode(), record.getSeniorSignStatus())) {
            throw new BusinessException("该文书已完成上级审签（" + record.getSeniorDoctorName() + "），不能重复签名");
        }
        Long me = operatorUser.getEmployeeId();
        String myName = operatorUser.getRealName();
        if (me == null || !TextUtil.hasText(myName)) {
            throw new BusinessException("当前登录账号未绑定员工档案，无法以上级医师身份审签");
        }
        // 自审无效：书写医师不能给自己的文书做上级审签
        if (Objects.equals(record.getDoctorId(), me)) {
            throw new BusinessException("上级审签医师不能是书写医师本人（须由主治医师及以上职称的上级医师复签）");
        }
        deptScopeService.assertDeptAccessible(record.getDeptId());
        String title = bizInpatientRecordMapper.selectEmployeeTitle(me);
        if (!EmpTitleCode.isPhysicianSenior(title)) {
            throw new BusinessException("上级审签须由主治医师及以上职称的医师完成，当前登录医师职称不符合");
        }

        SignCommandDTO cmd = new SignCommandDTO();
        cmd.setBizType(SignBizTypeEnum.INPATIENT_RECORD.getCode());
        cmd.setBizId(record.getId());
        cmd.setSignScene(SignSceneEnum.RECORD_SENIOR_REVIEW.getCode());
        cmd.setSignerId(me);
        cmd.setSignerName(TextUtil.cut(myName, 50));
        cmd.setSignerDeptId(operatorUser.getDeptId());
        cmd.setSignerDeptName(operatorUser.getDeptName());
        cmd.setSignerTitle(TextUtil.cutToNull(title, 50));
        cmd.setClientIp(dto.getClientIp());
        cmd.setRemark("病历上级审签（" + record.getRecordNo() + "）");
        // PIN 走签名域校验：明文只在这一层流过，不落库、不进日志
        cmd.setPin(pin);
        SignatureVO sig;
        try {
            sig = signatureService.sign(cmd);
        } catch (BusinessException e) {
            throw new BusinessException("上级审签失败（" + record.getRecordNo() + "）：" + e.getMessage());
        }
        record.setSeniorDoctorId(me);
        record.setSeniorDoctorName(TextUtil.cut(myName, 50));
        record.setSeniorReviewTime(TimeUtil.nowSeconds());
        record.setSeniorSignStatus(ObjectSignStatusEnum.SIGNED.getCode());
        record.setSeniorSignId(sig.getId());
        record.setSeniorSignedTime(sig.getSignedTime());
        bizInpatientRecordMapper.updateById(record);

        BizInpatientRecordLog row = actionLog(record, "上级审签");
        row.setUserId(me);
        row.setUserName(myName);
        row.setRemark(TextUtil.hasText(dto.getRemark()) ? dto.getRemark() : "上级医师复核签名");
        bizInpatientRecordLogMapper.insert(row);
        log.info("病历上级审签 recordNo={} 书写医师={} 审签医师={} 职称={}",
                record.getRecordNo(), record.getDoctorName(), myName, title);
    }

    /**
     * 出院/死亡记录补录签名后，把 record_id 回填到出院单。
     *
     * <p>只在出院单该字段为空时写：出院办理当下已签名的情况由 discharge() 直接写入，
     * 这里的补录路径不能反过来覆盖既有锚点。
     */
    private void backfillDischargeRecord(BizInpatientRecord r) {
        if (!Objects.equals(InpatientRecordTypeEnum.DISCHARGE_RECORD.getCode(), r.getRecordType())
                && !Objects.equals(InpatientRecordTypeEnum.DEATH_RECORD.getCode(), r.getRecordType())) {
            return;
        }
        bizDischargeMapper.update(null, new LambdaUpdateWrapper<BizDischarge>()
                .eq(BizDischarge::getAdmissionId, r.getAdmissionId())
                .isNull(BizDischarge::getDischargeRecordId)
                .set(BizDischarge::getDischargeRecordId, r.getId()));
    }

    /**
     * 住院文书提交前的临床规则否决闸：把"即将提交"的文书交给临床模块的质控引擎挑一遍否决项。
     *
     * <p>报错文案就是给医生看的那份清单（逐条问题描述），不许缩成一句「质控不通过」——
     * 医生得知道改哪一条。放行（forceSubmit）后质控单照旧生成，这些项仍然留痕。
     */
    private void assertNoClinicalVeto(BizInpatientRecord record) {
        List<ClinicalRuleHitVO> hits = clinicalVetoService.inspectInpatientRecord(record.getId());
        if (hits.isEmpty()) {
            return;
        }
        String details = hits.stream()
                .map(ClinicalRuleHitVO::getMessage)
                .collect(Collectors.joining("；"));
        throw new BusinessException(SubmitVetoConst.QC_CONFIRM_CODE,
                "文书 " + record.getRecordNo() + " 有 " + hits.size() + " 项否决项缺陷：" + details
                        + "。修改后可重新提交。");
    }

    /**
     * 给一份文书签名；失败时抛业务异常（**不吞**）。
     *
     * <p>为什么让签名失败直接中断提交/归档，而不是"记个日志继续"：
     * 签名是这套能力的唯一产出，静默失败等于"页面显示已提交、实际没有签名证据"，
     * 事后无法分辨是漏签还是被篡改。失败时医生/病案室能立刻看到原因并重试，
     * 代价远小于留下无法追溯的缺口。
     */
    private SignatureVO signOrFail(BizInpatientRecord r,
                                   SignSceneEnum scene,
                                   String actionLabel,
                                   String pin) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        SignCommandDTO cmd = new SignCommandDTO();
        cmd.setBizType(SignBizTypeEnum.INPATIENT_RECORD.getCode());
        cmd.setBizId(r.getId());
        cmd.setSignScene(scene.getCode());
        cmd.setSignerId(operatorUser.getEmployeeId());
        cmd.setSignerName(operatorUser.getRealName());
        cmd.setSignerDeptId(operatorUser.getDeptId());
        cmd.setSignerDeptName(operatorUser.getDeptName());
        // PIN 走签名域校验：明文只在这一层流过，不落库、不进日志
        cmd.setPin(pin);
        try {
            return signatureService.sign(cmd);
        } catch (BusinessException e) {
            throw new BusinessException(actionLabel + "失败（文书 " + r.getRecordNo() + "）："
                    + e.getMessage());
        }
    }

    /**
     * 批量加载（保持入参顺序），逐个确认存在
     */
    private List<BizInpatientRecord> loadForBatch(List<Long> ids) {
        List<BizInpatientRecord> records = new ArrayList<>(ids.size());
        for (Long id : ids) {
            BizInpatientRecord r = bizInpatientRecordMapper.selectById(id);
            if (r == null) {
                throw new BusinessException("病历文书不存在（id=" + id + "）");
            }
            records.add(r);
        }
        return records;
    }

    @Override
    public IPage<InpatientRecordLogVO> logPage(InpatientRecordLogPageQueryDTO query) {
        LambdaQueryWrapper<BizInpatientRecordLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(query.getDocType() != null, BizInpatientRecordLog::getDocType, query.getDocType());
        wrapper.eq(query.getRecordId() != null, BizInpatientRecordLog::getRecordId, query.getRecordId());
        wrapper.eq(TextUtil.hasText(query.getRecordNo()),
                BizInpatientRecordLog::getRecordNo, query.getRecordNo());
        if (query.getAdmissionId() != null) {
            // 日志表不存 admission_id：按"这次住院全部文书的号"圈定范围（病历 + 护理一起给，
            // 除非显式指定了 docType —— 查"这次住院"的人关心的是轨迹，不是单据类型）
            List<String> nos = new ArrayList<>();
            if (query.getDocType() == null || query.getDocType() == RecordDocTypeEnum.MEDICAL.getCode()) {
                nos.addAll(bizInpatientRecordMapper.selectRecordNosByAdmission(query.getAdmissionId()));
            }
            if (query.getDocType() == null || query.getDocType() == 2) {
                nos.addAll(bizNursingRecordMapper.selectRecordNosByAdmission(query.getAdmissionId()));
            }
            if (nos.isEmpty()) {
                return new Page<>(query.getPageNum(), query.getPageSize());
            }
            wrapper.in(BizInpatientRecordLog::getRecordNo, nos);
        }
        wrapper.orderByDesc(BizInpatientRecordLog::getCreateTime).orderByDesc(BizInpatientRecordLog::getId);

        IPage<BizInpatientRecordLog> page = bizInpatientRecordLogMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        Page<InpatientRecordLogVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        List<InpatientRecordLogVO> rows = new ArrayList<>(page.getRecords().size());
        for (BizInpatientRecordLog l : page.getRecords()) {
            rows.add(toLogVO(l));
        }
        result.setRecords(rows);
        return result;
    }

    // 结构化率统计

    @Override
    public List<InpatientRecordLogVO> logList(Integer docType, Long recordId) {
        List<BizInpatientRecordLog> list = bizInpatientRecordLogMapper.selectByRecord(docType, recordId);
        List<InpatientRecordLogVO> rows = new ArrayList<>(list.size());
        for (BizInpatientRecordLog l : list) {
            rows.add(toLogVO(l));
        }
        return rows;
    }

    // 下拉

    private InpatientRecordLogVO toLogVO(BizInpatientRecordLog l) {
        InpatientRecordLogVO vo = new InpatientRecordLogVO();
        vo.setId(l.getId());
        vo.setDocType(l.getDocType());
        vo.setDocTypeText(RecordDocTypeEnum.getLabel(l.getDocType()));
        vo.setRecordId(l.getRecordId());
        vo.setRecordNo(l.getRecordNo());
        vo.setRecordType(l.getRecordType());
        vo.setFieldName(l.getFieldName());
        vo.setFieldLabel(fieldLabel(l.getDocType(), l.getFieldName()));
        vo.setOperation(l.getOperation());
        vo.setUserId(l.getUserId());
        vo.setUserName(l.getUserName());
        vo.setOldValue(l.getOldValue());
        vo.setNewValue(l.getNewValue());
        vo.setCreateTime(l.getCreateTime());
        vo.setRemark(l.getRemark());
        return vo;
    }

    /**
     * 字段中文名：病历走结构化要素清单，护理走护理字段表；查不到**原样返回不猜**
     */
    private String fieldLabel(Integer docType, String code) {
        if (code == null) {
            return "";
        }
        if (Objects.equals(RecordDocTypeEnum.MEDICAL.getCode(), docType)) {
            for (RecordStructuredFields.KeyElement e : RecordStructuredFields.allElements()) {
                if (e.code().equals(code)) {
                    return e.label();
                }
            }
            if ("record_title".equals(code)) {
                return "文书标题";
            }
            if ("record_time".equals(code)) {
                return "记录时间";
            }
            if ("remark".equals(code)) {
                return "备注";
            }
            return code;
        }
        return NursingDocFieldEnum.getLabel(code);
    }

    @Override
    public RecordQualityStatVO qualityStat(Long admissionId) {
        BizAdmission admission = bizAdmissionMapper.selectById(admissionId);
        if (admission == null) {
            throw new BusinessException("入院记录不存在");
        }
        List<BizInpatientRecord> records = bizInpatientRecordMapper.selectByAdmission(admissionId);

        RecordQualityStatVO stat = new RecordQualityStatVO();
        stat.setAdmissionId(admissionId);
        stat.setPatientName(patientNameOf(admission.getPatientId()));
        stat.setRecordCount(records.size());
        stat.setGroups(new ArrayList<>());
        stat.setElements(new ArrayList<>());
        stat.setRecords(new ArrayList<>());

        if (records.isEmpty()) {
            // 没有文书：总体率是"算不出来"（null），不是 0%，更不是 100%
            stat.setElementTotal(0);
            stat.setElementFilled(0);
            stat.setStructuredRate(null);
            stat.setStructuredRateText("");
            return stat;
        }

        int totalFilled = 0;
        int totalAll = 0;
        Map<String, int[]> groupAcc = new LinkedHashMap<>();
        for (String g : RecordStructuredFields.groupLabels().keySet()) {
            groupAcc.put(g, new int[2]);
        }
        Map<String, int[]> elementAcc = new LinkedHashMap<>();
        List<RecordQualityStatVO.RecordStatVO> recordStats = new ArrayList<>(records.size());

        for (BizInpatientRecord r : records) {
            List<RecordStructuredFields.KeyElement> elements = RecordStructuredFields.elementsFor(r.getRecordType());
            int filled = 0;
            List<String> missing = new ArrayList<>();
            for (RecordStructuredFields.KeyElement e : elements) {
                boolean ok = RecordStructuredFields.isFilled(e.getter().apply(r));
                if (ok) {
                    filled++;
                } else {
                    missing.add(e.label());
                }
                groupAcc.get(e.group())[0] += ok ? 1 : 0;
                groupAcc.get(e.group())[1] += 1;
                int[] acc = elementAcc.computeIfAbsent(e.code(), k -> new int[3]);
                acc[0] += ok ? 1 : 0;
                acc[1] += 1;
            }
            totalFilled += filled;
            totalAll += elements.size();

            RecordQualityStatVO.RecordStatVO rs = new RecordQualityStatVO.RecordStatVO();
            rs.setRecordId(r.getId());
            rs.setRecordNo(r.getRecordNo());
            rs.setRecordType(r.getRecordType());
            rs.setRecordTypeText(InpatientRecordTypeEnum.getLabel(r.getRecordType()));
            rs.setRecordStatusText(SummaryStatusEnum.getLabel(r.getRecordStatus()));
            rs.setFilled(filled);
            rs.setTotal(elements.size());
            rs.setRate(RecordStructuredFields.rate(filled, elements.size()));
            rs.setRateText(rateText(rs.getRate()));
            rs.setMissingLabels(missing);
            recordStats.add(rs);
        }
        stat.setElementFilled(totalFilled);
        stat.setElementTotal(totalAll);
        stat.setStructuredRate(RecordStructuredFields.rate(totalFilled, totalAll));
        stat.setStructuredRateText(rateText(stat.getStructuredRate()));

        Map<String, String> groupLabels = RecordStructuredFields.groupLabels();
        for (Map.Entry<String, int[]> en : groupAcc.entrySet()) {
            RecordQualityStatVO.GroupStatVO g = new RecordQualityStatVO.GroupStatVO();
            g.setGroup(en.getKey());
            g.setGroupLabel(groupLabels.getOrDefault(en.getKey(), en.getKey()));
            g.setElementFilled(en.getValue()[0]);
            g.setElementTotal(en.getValue()[1]);
            g.setRate(RecordStructuredFields.rate(g.getElementFilled(), g.getElementTotal()));
            g.setRateText(rateText(g.getRate()));
            stat.getGroups().add(g);
        }

        for (RecordStructuredFields.KeyElement e : RecordStructuredFields.allElements()) {
            int[] acc = elementAcc.get(e.code());
            if (acc == null) {
                continue;
            }
            RecordQualityStatVO.ElementStatVO es = new RecordQualityStatVO.ElementStatVO();
            es.setCode(e.code());
            es.setLabel(e.label());
            es.setGroup(e.group());
            es.setGroupLabel(groupLabels.getOrDefault(e.group(), e.group()));
            es.setFilledCount(acc[0]);
            es.setMissingCount(acc[1] - acc[0]);
            es.setRate(RecordStructuredFields.rate(acc[0], acc[1]));
            es.setRateText(rateText(es.getRate()));
            stat.getElements().add(es);
        }
        stat.setRecords(recordStats);
        return stat;
    }

    // diff 留痕

    @Override
    public List<CodeOptionVO> typeOptions() {
        List<CodeOptionVO> list = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            list.add(new CodeOptionVO(i, InpatientRecordTypeEnum.getLabel(i)));
        }
        return list;
    }

    @Override
    public List<CodeOptionVO> statusOptions() {
        List<CodeOptionVO> list = new ArrayList<>();
        list.add(new CodeOptionVO(RecordStatusEnum.DRAFT.getCode(), SummaryStatusEnum.getLabel(RecordStatusEnum.DRAFT.getCode())));
        list.add(new CodeOptionVO(RecordStatusEnum.SUBMITTED.getCode(), SummaryStatusEnum.getLabel(RecordStatusEnum.SUBMITTED.getCode())));
        list.add(new CodeOptionVO(RecordStatusEnum.ARCHIVED.getCode(), SummaryStatusEnum.getLabel(RecordStatusEnum.ARCHIVED.getCode())));
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BizInpatientRecord appendClosedLoopRecord(BizInpatientRecord record) {
        record.setRecordNo(nextRecordNo());
        bizInpatientRecordMapper.insert(record);
        return record;
    }

    /**
     * 逐字段 diff：只对「值真的变了」的字段生成日志行。
     * 字段清单与 {@code RecordStructuredFields} 的要素编码保持同源（再加标题/记录时间/备注）。
     */
    private List<BizInpatientRecordLog> diffContent(BizInpatientRecord oldRecord, InpatientRecordUpsertDTO dto) {
        List<Object[]> pairs = new ArrayList<>();
        pairs.add(new Object[]{"record_title", oldRecord.getRecordTitle(), dto.getRecordTitle()});
        if (dto.getRecordTime() != null) {
            pairs.add(new Object[]{"record_time",
                    oldRecord.getRecordTime() == null ? null : oldRecord.getRecordTime().toString(),
                    TimeUtil.toSeconds(dto.getRecordTime()).toString()});
        }
        pairs.add(new Object[]{"chief_complaint", oldRecord.getChiefComplaint(), dto.getChiefComplaint()});
        pairs.add(new Object[]{"present_illness", oldRecord.getPresentIllness(), dto.getPresentIllness()});
        pairs.add(new Object[]{"past_history", oldRecord.getPastHistory(), dto.getPastHistory()});
        pairs.add(new Object[]{"personal_history", oldRecord.getPersonalHistory(), dto.getPersonalHistory()});
        pairs.add(new Object[]{"family_history", oldRecord.getFamilyHistory(), dto.getFamilyHistory()});
        pairs.add(new Object[]{"allergy_history", oldRecord.getAllergyHistory(), dto.getAllergyHistory()});
        pairs.add(new Object[]{"temperature", oldRecord.getTemperature(), dto.getTemperature()});
        pairs.add(new Object[]{"pulse", oldRecord.getPulse(), dto.getPulse()});
        pairs.add(new Object[]{"respiration", oldRecord.getRespiration(), dto.getRespiration()});
        pairs.add(new Object[]{"systolic_pressure", oldRecord.getSystolicPressure(), dto.getSystolicPressure()});
        pairs.add(new Object[]{"diastolic_pressure", oldRecord.getDiastolicPressure(), dto.getDiastolicPressure()});
        pairs.add(new Object[]{"height", oldRecord.getHeight(), dto.getHeight()});
        pairs.add(new Object[]{"weight", oldRecord.getWeight(), dto.getWeight()});
        pairs.add(new Object[]{"general_condition", oldRecord.getGeneralCondition(), dto.getGeneralCondition()});
        pairs.add(new Object[]{"skin_mucosa", oldRecord.getSkinMucosa(), dto.getSkinMucosa()});
        pairs.add(new Object[]{"head_neck", oldRecord.getHeadNeck(), dto.getHeadNeck()});
        pairs.add(new Object[]{"chest_lung", oldRecord.getChestLung(), dto.getChestLung()});
        pairs.add(new Object[]{"heart", oldRecord.getHeart(), dto.getHeart()});
        pairs.add(new Object[]{"abdomen", oldRecord.getAbdomen(), dto.getAbdomen()});
        pairs.add(new Object[]{"spine_limbs", oldRecord.getSpineLimbs(), dto.getSpineLimbs()});
        pairs.add(new Object[]{"nervous_system", oldRecord.getNervousSystem(), dto.getNervousSystem()});
        pairs.add(new Object[]{"specialist_exam", oldRecord.getSpecialistExam(), dto.getSpecialistExam()});
        pairs.add(new Object[]{"auxiliary_exam", oldRecord.getAuxiliaryExam(), dto.getAuxiliaryExam()});
        pairs.add(new Object[]{"diagnosis_name", oldRecord.getDiagnosisName(), dto.getDiagnosisName()});
        pairs.add(new Object[]{"diagnosis_code", oldRecord.getDiagnosisCode(), dto.getDiagnosisCode()});
        pairs.add(new Object[]{"treatment_plan", oldRecord.getTreatmentPlan(), dto.getTreatmentPlan()});
        pairs.add(new Object[]{"course_note", oldRecord.getCourseNote(), dto.getCourseNote()});
        if (dto.getRemark() != null) {
            pairs.add(new Object[]{"remark", oldRecord.getRemark(), dto.getRemark()});
        }

        List<BizInpatientRecordLog> changes = new ArrayList<>();
        for (Object[] p : pairs) {
            String code = (String) p[0];
            Object oldV = p[1];
            Object newV = p[2];
            if (Objects.equals(asText(oldV), asText(newV))) {
                continue;
            }
            BizInpatientRecordLog row = actionLog(oldRecord, "修改");
            row.setFieldName(code);
            row.setOldValue(asText(oldV));
            row.setNewValue(asText(newV));
            changes.add(row);
        }
        return changes;
    }

    // 私有辅助

    /**
     * 动作日志（创建/提交/归档）：不带字段三件套，靠 operation 表达
     */
    private BizInpatientRecordLog actionLog(BizInpatientRecord record, String operation) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizInpatientRecordLog row = new BizInpatientRecordLog();
        row.setDocType(RecordDocTypeEnum.MEDICAL.getCode());
        row.setRecordId(record.getId());
        row.setRecordNo(record.getRecordNo());
        row.setRecordType(record.getRecordType());
        row.setUserId(operatorUser.getEmployeeId());
        row.setUserName(operatorUser.getRealName());
        row.setOperation(operation);
        return row;
    }

    private void writeActionLog(BizInpatientRecord record, String operation) {
        bizInpatientRecordLogMapper.insert(actionLog(record, operation));
    }

    private void fillStructured(BizInpatientRecord r,
                                java.util.function.Consumer<Integer> filledSetter,
                                java.util.function.Consumer<Integer> totalSetter,
                                java.util.function.Consumer<BigDecimal> rateSetter,
                                java.util.function.Consumer<String> rateTextSetter,
                                java.util.function.Consumer<List<String>> missingSetter) {
        int filled = RecordStructuredFields.filledCount(r);
        int total = RecordStructuredFields.totalCount(r);
        BigDecimal rate = RecordStructuredFields.rate(filled, total);
        filledSetter.accept(filled);
        totalSetter.accept(total);
        rateSetter.accept(rate);
        rateTextSetter.accept(rateText(rate));
        missingSetter.accept(RecordStructuredFields.missingLabels(r));
    }

    private void fillButtons(java.util.function.Consumer<Boolean> edit,
                             java.util.function.Consumer<Boolean> submit,
                             java.util.function.Consumer<Boolean> archive,
                             Integer status,
                             Integer signStatus) {
        // 已签名 = 内容锁定：按钮先灰掉，别让医生白填一遍才被服务端拒绝
        boolean signed = Objects.equals(1, signStatus);
        edit.accept(!InpatientRecordStatusEnum.isArchived(status) && !signed);
        submit.accept(Objects.equals(RecordStatusEnum.DRAFT.getCode(), status) && !signed);
        archive.accept(Objects.equals(RecordStatusEnum.SUBMITTED.getCode(), status));
    }

    private String patientNameOf(Long patientId) {
        PatientMasterVO p = patientFacadeService.getPatient(patientId);
        return p == null ? null : p.getPatientName();
    }

    /**
     * 年龄：档案里有 age 用 age（单位=岁）；没有则按出生日期算（算不出就留空，不猜）
     */
    private void fillAge(BizInpatientRecord record, PatientMasterVO patient) {
        if (patient.getAge() != null) {
            record.setAge(patient.getAge());
            record.setAgeUnit(1);
            return;
        }
        if (patient.getBirthDate() != null) {
            int years = Period.between(patient.getBirthDate(), LocalDate.now()).getYears();
            if (years < 1) {
                long months = ChronoUnit.MONTHS.between(patient.getBirthDate(), LocalDate.now());
                record.setAge((int) Math.max(months, 0));
                record.setAgeUnit(2);
            } else {
                record.setAge(years);
                record.setAgeUnit(1);
            }
        }
    }

    @Override
    public int remindOverdueDrafts(int limit) {
        int batch = Math.min(Math.max(limit, 1), 200);
        List<InpatOverdueDraftVO> candidates = bizInpatientRecordMapper.selectOverdueDraftCandidates(batch);
        LocalDateTime now = LocalDateTime.now();
        // 同一批里同一书写人/科室会重复出现，缓存岗位判定，别把定时任务打成 N+1
        Map<Long, Boolean> clinicianCache = new HashMap<>();
        Map<Long, EmployeeBriefVO> deptReceiverCache = new HashMap<>();
        int reminded = 0;
        for (InpatOverdueDraftVO draft : candidates) {
            if (draft.getBaselineTime() == null || draft.getDeadlineHours() == null) {
                continue;
            }
            LocalDateTime deadline = draft.getBaselineTime().plusHours(draft.getDeadlineHours());
            if (!now.isAfter(deadline)) {
                continue;
            }
            long overdueHours = Math.max(ChronoUnit.HOURS.between(deadline, now), 1);

            // 收件人必须是「此刻仍在临床医生岗位」的人。书写人离职/换岗，或草稿由管理员等非临床账号登记时，
            // 逐级回落：入院医生 → 科室上级医师 → 科室在职医生；一个都找不到就跳过本轮，
            // 绝不把住院文书的催办发给超管/收费等非临床账号（发过去也没人写）。
            Long receiverId = draft.getDoctorId();
            String receiverName = draft.getDoctorName();
            EmployeeBriefVO fallback = null;
            if (!isActiveClinician(receiverId, clinicianCache)) {
                fallback = resolveFallbackReceiver(draft, clinicianCache, deptReceiverCache);
                if (fallback == null) {
                    log.warn("[住院文书催办] 跳过：书写人 {}（{}）不在临床医生岗位，科室 {} 也无可接手的在职医生，recordNo={}",
                            draft.getDoctorId(), draft.getDoctorName(), draft.getDeptId(), draft.getRecordNo());
                    continue;
                }
                receiverId = fallback.getId();
                receiverName = fallback.getEmpName();
            }
            if (receiverId == null) {
                continue;
            }
            // 24h 判重：挂住的草稿次日还会再催，不做永久判重
            if (sysMessageService.sentWithinHours(BizTypeEnum.INPAT_DRAFT_OVERDUE.getType(),
                    draft.getRecordId(), receiverId, "urgent", 24)) {
                continue;
            }
            // 再催之前先关掉这份文书名下还没办的旧待办：同一份草稿挂三天就该是「一条待办 + 今天的逾期小时数」，
            // 不是每天叠一条把收件箱刷成 9 条一样的
            sysMessageService.closeTodoByBiz(BizTypeEnum.INPAT_DRAFT_OVERDUE.getType(), draft.getRecordId(), 2);
            draft.setOverdueHours(overdueHours);
            InpatDraftOverduePayloadVO payload = new InpatDraftOverduePayloadVO();
            payload.setPatientName(draft.getPatientName());
            payload.setRecordNo(draft.getRecordNo());
            payload.setRecordTypeText(InpatientRecordTypeEnum.getLabel(draft.getRecordType()));
            payload.setOverdueHours(overdueHours);
            String typeText = InpatientRecordTypeEnum.getLabel(draft.getRecordType(), "住院文书");
            String patientNameText = draft.getPatientName() == null ? "未知" : draft.getPatientName();
            String recordNo = draft.getRecordNo();
            String content = fallback == null
                    ? String.format("您书写的%s（%s，患者 %s）已超过规范时限 %d 小时未提交，请尽快补写并完成提交；已提交病历如需更正请走病历更正流程。",
                    typeText, recordNo, patientNameText, overdueHours)
                    : String.format("贵科一份%s（%s，患者 %s）已超过规范时限 %d 小时未提交，原书写人当前不在临床岗位，请及时跟进补写并完成提交；已提交病历如需更正请走病历更正流程。",
                    typeText, recordNo, patientNameText, overdueHours);
            sysMessageService.sendSystemMessage(receiverId, receiverName,
                    "住院文书超时未提交：" + recordNo, content,
                    BizTypeEnum.INPAT_DRAFT_OVERDUE.getType(), draft.getRecordId(),
                    "urgent", JSONUtil.toJsonStr(payload), 0);
            reminded++;
        }
        if (!candidates.isEmpty()) {
            log.info("[住院文书催办] 超时草稿候选 {} 份，本轮催办 {} 份", candidates.size(), reminded);
        }
        return reminded;
    }

    /**
     * 出院记录「应建而未建」扫描：出院满 24 小时仍一份出院记录都没有 → 催主管医师补写并签名 + 落 F08 质控单。
     *
     * <p>只从病案首页捞人：这类病例没有任何文书行，文书表扫不到；首页每次住院必有一份，
     * 患者/科室/离院方式都是现成快照 —— 这也是质控单挂首页的原因。
     */
    @Override
    public int remindMissingDischargeRecords(int limit) {
        int batch = Math.min(Math.max(limit, 1), 200);
        int lookbackDays = Math.max(missingRecordLookbackDays, 1);
        List<InpatMissingDischargeRecordVO> candidates =
                bizInpatientRecordMapper.selectMissingDischargeRecordCandidates(batch, lookbackDays);
        if (candidates.isEmpty()) {
            return 0;
        }
        Map<Long, Boolean> clinicianCache = new HashMap<>();
        Map<Long, EmployeeBriefVO> deptReceiverCache = new HashMap<>();
        int reminded = 0;
        for (InpatMissingDischargeRecordVO row : candidates) {
            // 质控先落：收件人离岗、科室找不到接手人这些情况都可能让催办发不出去，
            // 但「这份病案缺出院记录」是客观事实，不能因为没人可催就不登记缺陷。
            reportMissingDischargeQc(row);

            Long receiverId = row.getDoctorId();
            String receiverName = row.getDoctorName();
            if (!isActiveClinician(receiverId, clinicianCache)) {
                EmployeeBriefVO fallback = resolveDeptClinician(row.getDeptId(), clinicianCache, deptReceiverCache);
                if (fallback == null) {
                    log.warn("[出院记录补录催办] 跳过：主管医师 {}（{}）不在临床岗位，科室 {} 也无可接手医生，admissionId={}",
                            row.getDoctorId(), row.getDoctorName(), row.getDeptId(), row.getAdmissionId());
                    continue;
                }
                receiverId = fallback.getId();
                receiverName = fallback.getEmpName();
            }
            if (receiverId == null) {
                continue;
            }
            // 24h 判重：患者一直没补写就每天催一次，不做永久判重
            if (sysMessageService.sentWithinHours(BizTypeEnum.INPAT_DISCHARGE_MISSING.getType(),
                    row.getAdmissionId(), receiverId, "urgent", 24)) {
                continue;
            }
            long overdueHours = row.getOverdueHours() == null ? 24L : Math.max(row.getOverdueHours(), 24L);
            String patientNameText = row.getPatientName() == null ? "未知" : row.getPatientName();
            String content = String.format(
                    "患者 %s（住院号 %s，科室 %s）已出院 %d 小时，该住院一份出院记录都没有建立，"
                            + "超出「出院后 24 小时内完成」的规范时限（病案质控 MER-TL-03 / F08）。"
                            + "请尽快在「出院记录」中书写并完成电子签名；本次已按病案时限缺陷登记质控单。",
                    patientNameText,
                    row.getAdmissionNo() == null ? "—" : row.getAdmissionNo(),
                    row.getDeptName() == null ? "—" : row.getDeptName(),
                    overdueHours);
            InpatDischargeMissingPayloadVO payload = new InpatDischargeMissingPayloadVO();
            payload.setPatientName(row.getPatientName());
            payload.setAdmissionNo(row.getAdmissionNo());
            payload.setDeptName(row.getDeptName());
            payload.setDischargeTime(row.getDischargeTime() == null ? null : row.getDischargeTime().toString());
            payload.setOverdueHours(overdueHours);
            sysMessageService.sendSystemMessage(receiverId, receiverName,
                    "出院记录超时未建：" + patientNameText, content,
                    BizTypeEnum.INPAT_DISCHARGE_MISSING.getType(), row.getAdmissionId(),
                    "urgent", JSONUtil.toJsonStr(payload), 0);
            reminded++;
        }
        log.info("[出院记录补录催办] 应建未建候选 {} 份，本轮催办 {} 份", candidates.size(), reminded);
        return reminded;
    }

    /**
     * 出院记录整份缺失 → 病案质控登记（幂等由质控域保证，同一份首页只开一张单）。
     */
    private void reportMissingDischargeQc(InpatMissingDischargeRecordVO row) {
        try {
            QcMissingDischargeRecordDTO dto = new QcMissingDischargeRecordDTO();
            dto.setAdmissionId(row.getAdmissionId());
            dto.setAdmissionNo(row.getAdmissionNo());
            dto.setSummaryId(row.getSummaryId());
            dto.setPatientId(row.getPatientId());
            dto.setPatientName(row.getPatientName());
            dto.setDeptId(row.getDeptId());
            dto.setDeptName(row.getDeptName());
            dto.setDoctorId(row.getDoctorId());
            dto.setDoctorName(row.getDoctorName());
            dto.setDischargeTime(row.getDischargeTime());
            dto.setOverdueHours(row.getOverdueHours());
            qcMissingDischargeRecordFacadeService.reportMissingDischargeRecord(dto);
        } catch (Exception ex) {
            // 质控登记失败不阻断催办：催办是主链路，缺陷单下一轮扫描还会补
            log.warn("[出院记录补录催办] 病案质控登记失败 admissionId={}：{}", row.getAdmissionId(), ex.getMessage());
        }
    }

    /**
     * 科室接手人：科室上级医师（副高及以上）→ 科室在职临床医生，一个都没有返回 null。
     * 与 {@link #resolveFallbackReceiver} 共用同一份批内缓存，键都是科室ID，结果一致。
     */
    private EmployeeBriefVO resolveDeptClinician(Long deptId, Map<Long, Boolean> clinicianCache,
                                                 Map<Long, EmployeeBriefVO> deptReceiverCache) {
        if (deptId == null) {
            return null;
        }
        if (deptReceiverCache.containsKey(deptId)) {
            return deptReceiverCache.get(deptId);
        }
        EmployeeBriefVO receiver = null;
        for (EmployeeBriefVO senior : systemFacadeService.listActiveEmployeesByTitles(deptId, EmpTitleCode.SENIOR)) {
            if (isActiveClinician(senior.getId(), clinicianCache)) {
                receiver = senior;
                break;
            }
        }
        if (receiver == null) {
            for (EmployeeBriefVO employee : systemFacadeService.listActiveEmployeesByDept(deptId)) {
                if (isActiveClinician(employee.getId(), clinicianCache)) {
                    receiver = employee;
                    break;
                }
            }
        }
        deptReceiverCache.put(deptId, receiver);
        return receiver;
    }

    /**
     * 该员工此刻是否有生效中的临床医生岗位。
     *
     * <p>只能看岗位行（角色承载岗位类别），不能凭菜单权限或员工档案的 emp_type 判断：
     * 超管同样被授予医生工作站全部菜单，但它的岗位类别是「行政其他」，催办发过去没人写病历。
     * 日期按「生效日期 ≤ 今天 ≤ 失效日期」判定，与护理排班的口径一致。
     */
    private boolean isActiveClinician(Long employeeId, Map<Long, Boolean> cache) {
        if (employeeId == null) {
            return false;
        }
        Boolean cached = cache.get(employeeId);
        if (cached != null) {
            return cached;
        }
        LocalDate today = LocalDate.now();
        boolean result = false;
        for (EmployeePostBriefVO post : systemFacadeService.listEmployeePosts(employeeId)) {
            boolean expired = post.getExpireDate() != null && post.getExpireDate().isBefore(today);
            boolean notYet = post.getEffectiveDate() != null && post.getEffectiveDate().isAfter(today);
            if (expired || notYet) {
                continue;
            }
            RoleBriefVO role = systemFacadeService.findRole(post.getRoleId());
            if (role != null && StaffTypeEnum.isDoctor(role.getStaffType())) {
                result = true;
                break;
            }
        }
        cache.put(employeeId, result);
        return result;
    }

    /**
     * 书写人不是临床医生时的接手人：入院医生 → 科室上级医师（副高及以上）→ 科室在职医生。
     *
     * <p>只返回仍在临床医生岗位的人；一个都找不到返回 {@code null}，由调用方跳过本轮。
     * 科室级结果做批内缓存（入院医生是逐患者字段，不缓存）。
     */
    private EmployeeBriefVO resolveFallbackReceiver(InpatOverdueDraftVO draft,
                                                    Map<Long, Boolean> clinicianCache,
                                                    Map<Long, EmployeeBriefVO> deptReceiverCache) {
        BizAdmission admission = draft.getAdmissionId() == null
                ? null : bizAdmissionMapper.selectById(draft.getAdmissionId());
        if (admission != null && admission.getAdmitDoctorId() != null
                && isActiveClinician(admission.getAdmitDoctorId(), clinicianCache)) {
            EmployeeBriefVO admitDoctor = systemFacadeService.findEmployee(admission.getAdmitDoctorId());
            if (admitDoctor != null && Objects.equals(EnableStatusEnum.ENABLED.getCode(), admitDoctor.getStatus())) {
                return admitDoctor;
            }
        }
        Long deptId = draft.getDeptId() != null ? draft.getDeptId()
                : (admission == null ? null : admission.getDeptId());
        if (deptId == null) {
            return null;
        }
        if (deptReceiverCache.containsKey(deptId)) {
            return deptReceiverCache.get(deptId);
        }
        EmployeeBriefVO receiver = null;
        for (EmployeeBriefVO senior : systemFacadeService.listActiveEmployeesByTitles(deptId, EmpTitleCode.SENIOR)) {
            if (isActiveClinician(senior.getId(), clinicianCache)) {
                receiver = senior;
                break;
            }
        }
        if (receiver == null) {
            for (EmployeeBriefVO employee : systemFacadeService.listActiveEmployeesByDept(deptId)) {
                if (isActiveClinician(employee.getId(), clinicianCache)) {
                    receiver = employee;
                    break;
                }
            }
        }
        deptReceiverCache.put(deptId, receiver);
        return receiver;
    }

    private String nextRecordNo() {
        return redisSequenceService.generateInpatientRecordNo();
    }
}
