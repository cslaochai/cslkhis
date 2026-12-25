package com.his.charge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.his.charge.entity.*;
import com.his.spi.service.RegistFacadeService;
import com.his.spi.service.EmrFacadeService;
import com.his.spi.service.PatientFacadeService;
import com.his.spi.service.InpatientFacadeService;
import com.his.common.enums.InsuranceReportStatusEnum;
import com.his.common.enums.InsuranceReportTypeEnum;
import com.his.charge.dto.InsuranceReconcileDiffHandleDTO;
import com.his.charge.dto.InsuranceReconcileDiffPageQueryDTO;
import com.his.charge.mapper.*;
import com.his.charge.service.ComplianceAuditService;
import com.his.charge.service.InsuranceChannelService;
import com.his.charge.service.InsuranceSettlementService;
import com.his.charge.service.YbMappingService;
import com.his.charge.settle.dto.MedpaySettleDTO;
import com.his.charge.settle.service.MedpaySettleService;
import com.his.charge.support.IcdStdCodeResolver;
import com.his.charge.support.DrgSchemeCache;
import com.his.charge.vo.*;
import com.his.spi.vo.AdmissionBriefVO;
import com.his.spi.vo.IcdStdResolveVO;
import com.his.spi.vo.MedicalRecordBriefVO;
import com.his.spi.vo.PatientBriefVO;
import com.his.spi.vo.RegistBriefVO;
import com.his.common.base.PageResult;
import com.his.common.entity.CurrentUser;
import com.his.common.utils.UserUtils;
import com.his.common.enums.*;
import com.his.common.exception.BusinessException;
import com.his.spi.service.RedisSequenceService;
import com.his.common.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 医保结算清单实现（L2 账单的报盘出口）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InsuranceSettlementServiceImpl
        extends ServiceImpl<BizInsuranceSettlementMapper, BizInsuranceSettlement>
        implements InsuranceSettlementService {

    private static final int AMOUNT_SCALE = 2;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final PatientFacadeService patientFacadeService;
    private final InpatientFacadeService inpatientFacadeService;
    private final RegistFacadeService registFacadeService;
    private final BizSettlementBillMapper bizSettlementBillMapper;
    private final BizSettlementBillItemMapper bizSettlementBillItemMapper;
    private final BizPaymentTxnMapper bizPaymentTxnMapper;
    private final BizInvoiceMapper bizInvoiceMapper;
    private final BizInsuranceReportMapper bizInsuranceReportMapper;
    private final BizInsuranceReconcileDiffMapper bizInsuranceReconcileDiffMapper;
    private final InsuranceChannelService insuranceChannelService;
    private final RedisSequenceService redisSequenceService;
    private final ObjectMapper objectMapper;
    private final EmrFacadeService emrFacadeService;
    private final DrgSimMapper drgSimMapper;
    private final MedpaySettleService medpaySettleService;
    private final YbMappingService ybMappingService;
    private final BizComplianceAuditMapper bizComplianceAuditMapper;
    private final BizComplianceAuditItemMapper bizComplianceAuditItemMapper;
    private final BizSettlementDiagnosisMapper bizSettlementDiagnosisMapper;
    private final BizSettlementOperationMapper bizSettlementOperationMapper;
    private final ComplianceAuditService complianceAuditService;
    private final IcdStdCodeResolver icdStdCodeResolver;
    private final DrgSchemeCache drgSchemeCache;

    // 查询

    @Override
    public PageResult<BizInsuranceSettlementVO> selectSettlementPage(Long patientId, String patientName,
                                                                     Integer settlementStatus,
                                                                     int pageNum, int pageSize) {
        LambdaQueryWrapper<BizInsuranceSettlement> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(patientId != null, BizInsuranceSettlement::getPatientId, patientId)
                .like(TextUtil.hasText(patientName), BizInsuranceSettlement::getPatientName, patientName)
                .eq(settlementStatus != null, BizInsuranceSettlement::getSettlementStatus, settlementStatus)
                .orderByDesc(BizInsuranceSettlement::getCreateTime);

        Page<BizInsuranceSettlement> page = this.page(new Page<>(pageNum, pageSize), wrapper);
        List<BizInsuranceSettlementVO> records = new ArrayList<>(page.getRecords().size());
        for (BizInsuranceSettlement row : page.getRecords()) {
            records.add(toListVO(row));
        }
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public BizInsuranceSettlement getSettlementDetail(Long settlementId) {
        return this.getById(settlementId);
    }

    @Override
    public BizInsuranceSettlementVO getSettlementVO(Long settlementId) {
        return toListVO(getSettlementDetail(settlementId));
    }

    // 出账与账单联动

    @Override
    public InsuranceSettlementDetailVO getSettlementDetailVO(Long settlementId) {
        BizInsuranceSettlement settlement = requireSettlement(settlementId);
        InsuranceSettlementDetailVO vo = new InsuranceSettlementDetailVO();
        BeanUtils.copyProperties(settlement, vo);

        // 1. 患者档案补齐性别/年龄/证号/医保号（清单只是快照，允许有空）
        PatientBriefVO patient = settlement.getPatientId() == null ? null
                : patientFacadeService.findPatient(settlement.getPatientId());
        if (patient != null) {
            if (!TextUtil.hasText(vo.getPatientName())) {
                vo.setPatientName(patient.getPatientName());
            }
            if (vo.getGender() == null) {
                vo.setGender(patient.getGender());
            }
            if (vo.getAge() == null) {
                vo.setAge(patient.getAge());
            }
            if (!TextUtil.hasText(vo.getIdCard())) {
                vo.setIdCard(patient.getIdCard());
            }
            if (!TextUtil.hasText(vo.getMedicalInsuranceNo())) {
                vo.setMedicalInsuranceNo(patient.getMedicalInsuranceNo());
            }
            vo.setPhone(patient.getPhone());
            if (!TextUtil.hasText(vo.getInsuranceType())) {
                vo.setInsuranceType(patient.getMedicalInsuranceType());
            }
        }

        // 2. 挂号（门诊）/入院（住院）：科室、医生、就诊日期
        RegistBriefVO regist = settlement.getRegistId() == null ? null
                : findRegist(settlement.getRegistId());
        if (regist != null) {
            vo.setRegistNo(regist.getRegistNo());
            if (vo.getVisitDate() == null) {
                vo.setVisitDate(regist.getVisitDate());
            }
            if (!TextUtil.hasText(vo.getDeptName())) {
                vo.setDeptName(regist.getDeptName());
            }
            if (!TextUtil.hasText(vo.getDoctorName())) {
                vo.setDoctorName(regist.getDoctorName());
            }
            if (!TextUtil.hasText(vo.getMedicalInsuranceNo())) {
                vo.setMedicalInsuranceNo(regist.getMedicalInsuranceNo());
            }
            if (!TextUtil.hasText(vo.getInsuranceType())) {
                vo.setInsuranceType(regist.getMedicalInsuranceType());
            }
            if (!TextUtil.hasText(vo.getVisitType())) {
                vo.setVisitType(visitTypeText(regist.getVisitType()));
            }
        } else if (EncounterTypeEnum.INPATIENT.getCode().equals(settlement.getEncounterType())
                && settlement.getEncounterId() != null) {
            AdmissionBriefVO admission = inpatientFacadeService.findAdmission(settlement.getEncounterId());
            if (admission != null) {
                vo.setAdmissionNo(admission.getAdmissionNo());
                vo.setVisitDate(admission.getAdmitTime() == null ? null : admission.getAdmitTime().toLocalDate());
                if (!TextUtil.hasText(vo.getDoctorName())) {
                    vo.setDoctorName(admission.getAdmitDoctorName());
                }
                if (!TextUtil.hasText(vo.getDiagnosis())) {
                    vo.setDiagnosis(admission.getDiagnosis());
                }
            }
        }

        // 3. 诊断：清单上没有就取该患者最近一次病历（合规审核找的是同一份诊断依据）
        if (!TextUtil.hasText(vo.getDiagnosisName()) || !TextUtil.hasText(vo.getDiagnosis())) {
            MedicalRecordBriefVO record = settlement.getPatientId() == null ? null
                    : latestMedicalRecord(settlement.getPatientId());
            if (record != null) {
                if (!TextUtil.hasText(vo.getDiagnosis())) {
                    vo.setDiagnosis(record.getDiagnosis());
                }
                if (!TextUtil.hasText(vo.getDiagnosisCode())) {
                    vo.setDiagnosisCode(record.getDiagnosisCode());
                }
                if (!TextUtil.hasText(vo.getDiagnosisName())) {
                    vo.setDiagnosisName(record.getDiagnosisName());
                }
            }
        }

        // 4. 关联账单与账单行：应收/优惠/统筹/应缴/已收各来自哪一列，页面上要能一句话对上
        BizSettlementBill bill = settlement.getBillId() == null ? null
                : bizSettlementBillMapper.selectById(settlement.getBillId());
        if (bill != null) {
            vo.setBillId(bill.getId());
            vo.setBillNo(bill.getBillNo());
            vo.setBillStatus(bill.getBillStatus());
            vo.setBillTotalAmount(NumUtil.orZero(bill.getTotalAmount()));
            vo.setDiscountAmount(NumUtil.orZero(bill.getDiscountAmount()));
            vo.setPayableAmount(NumUtil.orZero(bill.getPayableAmount()));
            vo.setPaidAmount(NumUtil.orZero(bill.getPaidAmount()));
            vo.setRefundAmount(NumUtil.orZero(bill.getRefundAmount()));
            vo.setBillDate(bill.getBillDate());
            vo.setPayTime(bill.getPayTime());
            vo.setBillByName(bill.getBillByName());
            vo.setInvoiceNo(latestInvoiceNo(bill.getId()));
            List<BizSettlementBillItem> items = bizSettlementBillItemMapper.selectByBill(bill.getId());
            vo.setItems(items);
        }

        // 5. 清单编码明细 + 最近一次 4101 报文：详情页要能回答「报给医保的到底是哪几条诊断/手术」。
        //    未报盘的清单，编码明细就是待上报内容；已报盘的，报文段才是医保端真正收到的那一份。
        SettlementCodingVO coding = complianceAuditService.getCoding(settlementId);
        vo.setDiagnoses(coding.getDiagnoses());
        vo.setOperations(coding.getOperations());
        fillReportedSnapshot(vo, settlementId);

        // 5.1 清单明细与病案首页合并：清单已有行原样保留，病案首页的其他诊断/手术补在后面。
        //     只回读清单会把 CC/MCC 与手术全丢掉（编码员常常只落了主诊断），只回读报文段又会把临床码列留空。
        if (bill != null && bill.getEncounterId() != null) {
            fillFromCaseRecord(vo, bill.getEncounterId());
        }

        // 6. 脱敏：清单详情只用于看，没有编辑回显，所以明文一律不出响应体
        //    （4101 报文另有取材路径：buildUploadPayload 直接读实体，不受这里影响）
        vo.setIdCardMasked(SensitiveMaskUtil.maskIdCard(vo.getIdCard()));
        vo.setIdCard(null);
        vo.setMedicalInsuranceNoMasked(SensitiveMaskUtil.maskCardNo(vo.getMedicalInsuranceNo()));
        vo.setMedicalInsuranceNo(null);
        vo.setPhoneMasked(SensitiveMaskUtil.maskPhone(vo.getPhone()));
        vo.setPhone(null);
        return vo;
    }

    /**
     * 回填最近一次 4101 报文：流水号 / 回执号 / 状态，以及报文里的诊断段与手术段。
     *
     * <p>为什么回读报文而不是按当前数据重算一遍：报文是医保端已经收到的既成事实，
     * 清单之后改了码也不会改它。详情页要回答「到底报了什么」，只能拿报文原文说话。
     */
    private void fillReportedSnapshot(InsuranceSettlementDetailVO vo, Long settlementId) {
        BizInsuranceReport last = bizInsuranceReportMapper.selectOne(new LambdaQueryWrapper<BizInsuranceReport>()
                .eq(BizInsuranceReport::getSettlementId, settlementId)
                .eq(BizInsuranceReport::getReportType, InsuranceReportTypeEnum.UPLOAD.getCode())
                .orderByDesc(BizInsuranceReport::getId)
                .last("limit 1"));
        if (last == null) {
            return;
        }
        vo.setUploadTradeNo(last.getTradeNo());
        vo.setUploadReportStatus(last.getStatus());
        vo.setUploadReceiptNo(last.getReceiptNo());
        if (!TextUtil.hasText(last.getPayload())) {
            return;
        }
        InsuranceUploadPayloadVO payload;
        try {
            payload = objectMapper.readValue(last.getPayload(), InsuranceUploadPayloadVO.class);
        } catch (Exception e) {
            // 报文解析失败不能连整张详情一起挂掉：诊断段留空，前端按清单编码明细展示
            log.warn("[清单详情] 报文 {} 解析失败：{}", last.getTradeNo(), e.getMessage());
            return;
        }
        List<SettlementDiagnosisVO> diags = new ArrayList<>();
        if (payload.getDiags() != null) {
            for (InsuranceUploadPayloadVO.Diag d : payload.getDiags()) {
                SettlementDiagnosisVO row = new SettlementDiagnosisVO();
                row.setDiagType(d.getDiagType());
                // 报文里这一位就是发给医保的编码，落到「上报码」列
                row.setYbCode(d.getDiagCode());
                row.setIcdName(d.getDiagName());
                row.setAdmitCondition(d.getAdmitCondition());
                diags.add(row);
            }
        }
        List<SettlementOperationVO> opers = new ArrayList<>();
        if (payload.getOpers() != null) {
            for (InsuranceUploadPayloadVO.Oper o : payload.getOpers()) {
                SettlementOperationVO row = new SettlementOperationVO();
                row.setOperCode(o.getOperCode());
                row.setOperName(o.getOperName());
                row.setIsMain(Integer.valueOf(1).equals(o.getOperSeq()) ? 1 : 0);
                opers.add(row);
            }
        }
        vo.setReportedDiagnoses(diags);
        vo.setReportedOperations(opers);
    }

    /**
     * 清单编码明细为空时，用病案首页的诊断/手术兜底展示。
     *
     * <p>为什么不直接拿报文段当页面数据：报文只有编码与名称，临床码、CC/MCC 全不在里面，
     * 单看报文行等于把「这单靠什么分 DRG 组」的凭据丢光。临床码只能从病案取；
     * 医保码仍走对照表解析，已报盘的以报文里的码为准（那是医保端已经收到的那一份）。
     */
    private void fillFromCaseRecord(InsuranceSettlementDetailVO vo, Long admissionId) {
        List<SettlementDiagnosisVO> caseDiags = drgSimMapper.selectCaseDiagnoses(admissionId);
        if (!CollectionUtils.isEmpty(caseDiags)) {
            List<SettlementDiagnosisVO> reported = vo.getReportedDiagnoses();
            for (int i = 0; i < caseDiags.size(); i++) {
                SettlementDiagnosisVO row = caseDiags.get(i);
                row.setDiagTypeText(Objects.equals(1, row.getDiagType()) ? "主要诊断" : "其他诊断");
                // 病案首页混着两套码：code_std=0 的院内缩写码（I50.9）与 code_std=1 的标准码（I50.900）。
                // 对照表与 CC/MCC 目录都按 6 位码收录，拿缩写码去查必然「未对照」，这里先归一再解析。
                String stdCode = row.getIcdCode();
                IcdStdResolveVO std = icdStdCodeResolver.resolve(
                        IcdCodeKindEnum.DIAGNOSIS.getCode(), stdCode, row.getYbCode());
                if (!Integer.valueOf(1).equals(std.getState())) {
                    String unified = standardDiagCode(stdCode);
                    if (unified != null) {
                        stdCode = unified;
                        std = icdStdCodeResolver.resolve(IcdCodeKindEnum.DIAGNOSIS.getCode(), unified, null);
                    }
                }
                row.setYbCode(std.getYbCode());
                row.setYbName(std.getYbName());
                row.setStdState(std.getState());
                row.setStdStateText(std.getStateText());
                // CC/MCC 按目录判定：首页那一列常年空着，但分组事实是目录给的，不看它就等于把 MCC 丢了
                if (!TextUtil.hasText(row.getCcLevel()) && TextUtil.hasText(stdCode)) {
                    row.setCcLevel(drgSimMapper.ccLevelOf(drgSchemeCache.getDefaultVersion(), stdCode));
                }
                String reportedCode = reportedDiagnosisCode(reported, i, row.getDiagType());
                if (TextUtil.hasText(reportedCode)) {
                    row.setYbCode(reportedCode);
                    row.setStdState(1);
                    row.setStdStateText("已报盘");
                }
            }
            vo.setDiagnoses(mergeDiagnoses(vo.getDiagnoses(), caseDiags));
        }
        List<SettlementOperationVO> caseOpers = drgSimMapper.selectCaseOperations(admissionId);
        if (!CollectionUtils.isEmpty(caseOpers)) {
            List<SettlementOperationVO> reported = vo.getReportedOperations();
            for (int i = 0; i < caseOpers.size(); i++) {
                SettlementOperationVO row = caseOpers.get(i);
                IcdStdResolveVO std = icdStdCodeResolver.resolve(
                        IcdCodeKindEnum.OPERATION.getCode(), row.getOperCode(), row.getYbCode());
                row.setYbCode(std.getYbCode());
                row.setYbName(std.getYbName());
                row.setStdState(std.getState());
                row.setStdStateText(std.getStateText());
                if (!CollectionUtils.isEmpty(reported) && i < reported.size() && TextUtil.hasText(reported.get(i).getOperCode())) {
                    row.setYbCode(reported.get(i).getOperCode());
                    row.setStdState(1);
                    row.setStdStateText("已报盘");
                }
            }
            vo.setOperations(mergeOperations(vo.getOperations(), caseOpers));
        }
    }

    /**
     * 清单明细打头、病案首页补在后面（只补不覆盖）。
     *
     * <p>清单明细是编码员维护的结果，已经有行就原样保留；病案首页里清单没有的其他诊断按编码去重追加。
     * 只有主诊断的清单在页面上看不出 CC/MCC —— DRG 分组与 4101 报盘靠的都是其他诊断。
     * 同码行缺入院病情、CC/MCC 时从首页那一条补上，正是编码员要对的两列。
     */
    private List<SettlementDiagnosisVO> mergeDiagnoses(List<SettlementDiagnosisVO> coding,
                                                       List<SettlementDiagnosisVO> caseRows) {
        Map<String, SettlementDiagnosisVO> caseByCode = new java.util.LinkedHashMap<>();
        for (SettlementDiagnosisVO row : caseRows) {
            String key = diagKey(row.getIcdCode());
            if (!key.isEmpty()) {
                caseByCode.putIfAbsent(key, row);
            }
        }
        List<SettlementDiagnosisVO> merged = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (SettlementDiagnosisVO row : coding == null ? List.<SettlementDiagnosisVO>of() : coding) {
            String key = diagKey(row.getIcdCode());
            SettlementDiagnosisVO fromCase = caseByCode.get(key);
            if (fromCase != null) {
                if (row.getAdmitCondition() == null) {
                    row.setAdmitCondition(fromCase.getAdmitCondition());
                }
                if (!TextUtil.hasText(row.getCcLevel())) {
                    row.setCcLevel(fromCase.getCcLevel());
                }
            }
            if (!TextUtil.hasText(row.getCcLevel()) && TextUtil.hasText(row.getIcdCode())) {
                // 目录判定兜住：首页那一列常年空着，但 CC/MCC 本来就是目录给的
                row.setCcLevel(drgSimMapper.ccLevelOf(drgSchemeCache.getDefaultVersion(), row.getIcdCode()));
            }
            merged.add(row);
            seen.add(key);
        }
        for (Map.Entry<String, SettlementDiagnosisVO> entry : caseByCode.entrySet()) {
            if (seen.add(entry.getKey())) {
                merged.add(entry.getValue());
            }
        }
        // 主诊断恒排第一：合并顺序按「清单行打头」，清单没维护主诊断时首页那条会落到末尾，
        // 页面上第一条变成 CC 其他诊断，看着就像报盘的主诊断错了
        merged.sort((a, b) -> Integer.compare(
                Objects.equals(1, a.getDiagType()) ? 0 : 1,
                Objects.equals(1, b.getDiagType()) ? 0 : 1));
        return merged;
    }

    /** 手术同理：清单已有行保留，病案首页里多出来的按编码追加。 */
    private List<SettlementOperationVO> mergeOperations(List<SettlementOperationVO> coding,
                                                       List<SettlementOperationVO> caseRows) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        List<SettlementOperationVO> merged = new ArrayList<>();
        for (SettlementOperationVO row : coding == null ? List.<SettlementOperationVO>of() : coding) {
            merged.add(row);
            seen.add(diagKey(row.getOperCode()));
        }
        for (SettlementOperationVO row : caseRows) {
            String key = diagKey(row.getOperCode());
            if (!key.isEmpty() && seen.add(key)) {
                merged.add(row);
            }
        }
        return merged;
    }

    /** 编码归一比较键：去点、去空格、大写（I50.9 与 I50.900 不是同一串，别硬判等）。 */
    private String diagKey(String code) {
        return TextUtil.hasText(code) ? code.toUpperCase().replace(".", "").replace(" ", "").trim() : "";
    }

    /**
     * 报盘前把病案首页的其他诊断/手术补进清单编码明细（落库，只补不覆盖）。
     *
     * <p>清单明细是编码员的工作对象，已有行一律不动（主诊断尤其不能拿首页覆盖）；病案首页里
     * 清单还没有的其他诊断、手术操作按编码去重后插入，贯标码按对照表现解析。
     * 不补的后果：4101 只报一条主诊断，医保端拿不到 CC/MCC，DRG 恒落基础组、医院少收钱还查不出原因。
     */
    private void ensureCodingFromCase(Long settlementId, Long admissionId) {
        if (settlementId == null || admissionId == null) {
            return;
        }
        List<SettlementDiagnosisVO> caseDiags = drgSimMapper.selectCaseDiagnoses(admissionId);
        List<SettlementOperationVO> caseOpers = drgSimMapper.selectCaseOperations(admissionId);
        if (CollectionUtils.isEmpty(caseDiags) && CollectionUtils.isEmpty(caseOpers)) {
            return;
        }
        List<BizSettlementDiagnosis> existDiags = bizSettlementDiagnosisMapper.selectList(
                new LambdaQueryWrapper<BizSettlementDiagnosis>()
                        .eq(BizSettlementDiagnosis::getSettlementId, settlementId));
        java.util.Set<String> diagCodes = new java.util.HashSet<>();
        int seq = 0;
        for (BizSettlementDiagnosis row : existDiags) {
            diagCodes.add(diagKey(row.getIcdCode()));
            seq = Math.max(seq, row.getSeqNo() == null ? 0 : row.getSeqNo());
        }
        // 清单主诊断与病案首页主诊断不一致时以首页为准：首页是编码的源头，清单只是它的报盘投影，
        // 首页改了（临床改诊断 / 编码员重编）而清单不同步，报出去的主诊断就是过期的。
        SettlementDiagnosisVO caseMainRow = caseDiags.stream()
                .filter(d -> Objects.equals(1, d.getDiagType()) && TextUtil.hasText(d.getIcdCode()))
                .findFirst().orElse(null);
        if (caseMainRow != null) {
            BizSettlementDiagnosis mainRow = existDiags.stream()
                    .filter(d -> Objects.equals(1, d.getDiagType()))
                    .findFirst().orElse(null);
            if (mainRow != null && !diagKey(mainRow.getIcdCode()).equals(diagKey(caseMainRow.getIcdCode()))) {
                log.warn("[医保结算] 清单 {} 主诊断 {} {} 与病案首页 {} {} 不一致，按首页同步",
                        settlementId, mainRow.getIcdCode(), mainRow.getIcdName(),
                        caseMainRow.getIcdCode(), caseMainRow.getIcdName());
                String ybCode = icdStdCodeResolver.resolveCode(IcdCodeKindEnum.DIAGNOSIS.getCode(),
                        caseMainRow.getIcdCode(), caseMainRow.getYbCode());
                String ccLevel = TextUtil.hasText(caseMainRow.getCcLevel()) ? caseMainRow.getCcLevel()
                        : drgSimMapper.ccLevelOf(drgSchemeCache.getDefaultVersion(), caseMainRow.getIcdCode());
                bizSettlementDiagnosisMapper.update(null, new LambdaUpdateWrapper<BizSettlementDiagnosis>()
                        .eq(BizSettlementDiagnosis::getId, mainRow.getId())
                        .set(BizSettlementDiagnosis::getIcdCode, caseMainRow.getIcdCode())
                        .set(BizSettlementDiagnosis::getIcdName, caseMainRow.getIcdName())
                        .set(BizSettlementDiagnosis::getYbCode, ybCode)
                        .set(BizSettlementDiagnosis::getCcLevel, ccLevel));
                String oldKey = diagKey(mainRow.getIcdCode());
                mainRow.setIcdCode(caseMainRow.getIcdCode());
                mainRow.setIcdName(caseMainRow.getIcdName());
                mainRow.setYbCode(ybCode);
                // 去重集合跟着换码：旧码要放出来，否则首页里同名同码的其他诊断会被当成重复行跳过
                diagCodes.remove(oldKey);
                diagCodes.add(diagKey(caseMainRow.getIcdCode()));
            }
        }
        int added = 0;
        // 清单里已有的行不覆盖编码和名称（那是编码员的地盘），但「贯标码/CC 级别」空着要就地补齐：
        // 这两列是报盘的必填口径，空着整单会被 A02/A09 拦在门口，而它们本来就该由对照表推导，不是人填的。
        java.util.Map<String, SettlementDiagnosisVO> caseByCode = caseDiags.stream()
                .filter(d -> TextUtil.hasText(d.getIcdCode()))
                .collect(Collectors.toMap(d -> diagKey(d.getIcdCode()), d -> d, (a1, b1) -> a1));
        int backfilled = 0;
        for (BizSettlementDiagnosis row : existDiags) {
            if (!TextUtil.hasText(row.getIcdCode()) || TextUtil.hasText(row.getYbCode())) {
                continue;
            }
            SettlementDiagnosisVO src = caseByCode.get(diagKey(row.getIcdCode()));
            String ybCode = icdStdCodeResolver.resolveCode(IcdCodeKindEnum.DIAGNOSIS.getCode(),
                    row.getIcdCode(), src == null ? null : src.getYbCode());
            if (!TextUtil.hasText(ybCode)) {
                continue;
            }
            String ccLevel = TextUtil.hasText(row.getCcLevel()) ? row.getCcLevel()
                    : (src != null && TextUtil.hasText(src.getCcLevel()) ? src.getCcLevel()
                    : drgSimMapper.ccLevelOf(drgSchemeCache.getDefaultVersion(), row.getIcdCode()));
            bizSettlementDiagnosisMapper.update(null, new LambdaUpdateWrapper<BizSettlementDiagnosis>()
                    .eq(BizSettlementDiagnosis::getId, row.getId())
                    .set(BizSettlementDiagnosis::getYbCode, ybCode)
                    .set(BizSettlementDiagnosis::getCcLevel, ccLevel));
            row.setYbCode(ybCode);
            backfilled++;
        }
        // 清单主诊断一条都没有时，先把首页的主诊断补进来占第 1 条：
        // 4101 的 diag_type=1 是医保端分组的入口，缺了整单被退，其他诊断报得再全也没用。
        boolean hasMainRow = existDiags.stream().anyMatch(d -> Objects.equals(1, d.getDiagType()));
        if (!hasMainRow) {
            SettlementDiagnosisVO caseMain = caseDiags.stream()
                    .filter(d -> Objects.equals(1, d.getDiagType()))
                    .findFirst().orElse(null);
            if (caseMain != null && TextUtil.hasText(caseMain.getIcdCode())) {
                // 其他诊断的序号整体后移一位，主诊断恒为 1
                bizSettlementDiagnosisMapper.update(null, new LambdaUpdateWrapper<BizSettlementDiagnosis>()
                        .eq(BizSettlementDiagnosis::getSettlementId, settlementId)
                        .setSql("seq_no = seq_no + 1"));
                BizSettlementDiagnosis entity = new BizSettlementDiagnosis();
                entity.setSettlementId(settlementId);
                entity.setSeqNo(1);
                entity.setDiagType(1);
                entity.setIcdCode(caseMain.getIcdCode());
                entity.setIcdName(caseMain.getIcdName());
                entity.setAdmitCondition(caseMain.getAdmitCondition() == null ? 1 : caseMain.getAdmitCondition());
                entity.setCcLevel(TextUtil.hasText(caseMain.getCcLevel()) ? caseMain.getCcLevel()
                        : drgSimMapper.ccLevelOf(drgSchemeCache.getDefaultVersion(), caseMain.getIcdCode()));
                entity.setYbCode(icdStdCodeResolver.resolveCode(
                        IcdCodeKindEnum.DIAGNOSIS.getCode(), caseMain.getIcdCode(), caseMain.getYbCode()));
                bizSettlementDiagnosisMapper.insert(entity);
                diagCodes.add(diagKey(caseMain.getIcdCode()));
                seq = Math.max(seq + 1, 1);
                added++;
            }
        }
        for (SettlementDiagnosisVO row : caseDiags) {
            String code = TextUtil.trimToNull(row.getIcdCode());
            // 主诊断以清单为准：编码员改过的主诊断不能被首页那条覆盖
            if (code == null || Objects.equals(1, row.getDiagType()) || !diagCodes.add(diagKey(code))) {
                continue;
            }
            BizSettlementDiagnosis entity = new BizSettlementDiagnosis();
            entity.setSettlementId(settlementId);
            entity.setSeqNo(++seq);
            entity.setDiagType(row.getDiagType() == null ? 2 : row.getDiagType());
            entity.setIcdCode(code);
            entity.setIcdName(row.getIcdName());
            entity.setAdmitCondition(row.getAdmitCondition());
            entity.setCcLevel(TextUtil.hasText(row.getCcLevel()) ? row.getCcLevel()
                    : drgSimMapper.ccLevelOf(drgSchemeCache.getDefaultVersion(), code));
            entity.setYbCode(icdStdCodeResolver.resolveCode(IcdCodeKindEnum.DIAGNOSIS.getCode(), code, row.getYbCode()));
            bizSettlementDiagnosisMapper.insert(entity);
            added++;
        }

        List<BizSettlementOperation> existOpers = bizSettlementOperationMapper.selectList(
                new LambdaQueryWrapper<BizSettlementOperation>()
                        .eq(BizSettlementOperation::getSettlementId, settlementId));
        java.util.Set<String> operCodes = new java.util.HashSet<>();
        int operSeq = 0;
        for (BizSettlementOperation row : existOpers) {
            operCodes.add(diagKey(row.getOperCode()));
            operSeq = Math.max(operSeq, row.getSeqNo() == null ? 0 : row.getSeqNo());
        }
        for (SettlementOperationVO row : caseOpers) {
            String code = TextUtil.trimToNull(row.getOperCode());
            if (code == null || !operCodes.add(diagKey(code))) {
                continue;
            }
            BizSettlementOperation entity = new BizSettlementOperation();
            entity.setSettlementId(settlementId);
            entity.setSeqNo(++operSeq);
            entity.setOperCode(code);
            entity.setOperName(row.getOperName());
            entity.setOperLevel(row.getOperLevel());
            entity.setIsMain(row.getIsMain() == null ? 0 : row.getIsMain());
            entity.setOperDate(row.getOperDate());
            entity.setYbCode(icdStdCodeResolver.resolveCode(IcdCodeKindEnum.OPERATION.getCode(), code, row.getYbCode()));
            bizSettlementOperationMapper.insert(entity);
            added++;
        }
        if (added > 0 || backfilled > 0) {
            log.info("医保结算清单 {} 从病案首页补齐编码明细：新增 {} 条、回填贯标码 {} 条", settlementId, added, backfilled);
        }
    }

    /** 院内缩写码 → 6 位标准码：只在同名唯一命中时归一，多个候选交给编码员补录，不替临床猜 */
    private String standardDiagCode(String code) {
        if (!TextUtil.hasText(code)) {
            return null;
        }
        List<String> candidates = drgSimMapper.standardCodesOfShortCode(code);
        return candidates != null && candidates.size() == 1 ? candidates.get(0) : null;
    }

    /** 报文段里同一诊断类型（同序优先）的编码：已报盘的码是既成事实，压过现场解析结果 */
    private String reportedDiagnosisCode(List<SettlementDiagnosisVO> reported, int index, Integer diagType) {
        if (CollectionUtils.isEmpty(reported)) {
            return null;
        }
        if (index < reported.size() && Objects.equals(reported.get(index).getDiagType(), diagType)) {
            return reported.get(index).getYbCode();
        }
        return reported.stream()
                .filter(r -> Objects.equals(r.getDiagType(), diagType))
                .map(SettlementDiagnosisVO::getYbCode)
                .filter(TextUtil::hasText)
                .findFirst()
                .orElse(null);
    }

    @Override
    public BizInsuranceSettlementVO toListVO(BizInsuranceSettlement entity) {
        if (entity == null) {
            return null;
        }
        BizInsuranceSettlementVO vo = new BizInsuranceSettlementVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setIdCardMasked(SensitiveMaskUtil.maskIdCard(entity.getIdCard()));
        vo.setIdCard(null);
        vo.setMedicalInsuranceNoMasked(SensitiveMaskUtil.maskCardNo(entity.getMedicalInsuranceNo()));
        vo.setMedicalInsuranceNo(null);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BizInsuranceSettlement generateFromBill(BizSettlementBill bill, List<BizSettlementBillItem> items,
                                                   BigDecimal coverageRatio) {
        if (bill == null || bill.getId() == null) {
            throw new BusinessException("缺少结算账单，无法生成医保清单");
        }
        BigDecimal pool = NumUtil.scale(NumUtil.orZero(bill.getPoolAmount()), AMOUNT_SCALE);
        if (pool.signum() <= 0) {
            // 没有统筹记账就没有要报给医保局的钱：出一张 0 元清单等于让医保替你归档自费单据
            return null;
        }
        BizInsuranceSettlement existing = findByBill(bill.getId());
        BizInsuranceSettlement settlement = existing == null ? new BizInsuranceSettlement() : existing;

        settlement.setBillId(bill.getId());
        settlement.setBillNo(bill.getBillNo());
        settlement.setEncounterType(bill.getEncounterType());
        settlement.setEncounterId(bill.getEncounterId());
        settlement.setPatientId(bill.getPatientId());
        settlement.setPatientNo(bill.getPatientNo());
        settlement.setPatientName(bill.getPatientName());
        // 门诊的就诊标识就是挂号ID：科室/医生/费别从挂号抄；住院医生从入院单快照，科室留给账单行上的归属科室
        Long registId = EncounterTypeEnum.OUTPATIENT.getCode().equals(bill.getEncounterType())
                ? bill.getEncounterId() : null;
        settlement.setRegistId(registId);
        RegistBriefVO regist = registId == null ? null : findRegist(registId);
        AdmissionBriefVO admission = regist == null
                && EncounterTypeEnum.INPATIENT.getCode().equals(bill.getEncounterType())
                ? inpatientFacadeService.findAdmission(bill.getEncounterId()) : null;
        settlement.setDeptId(regist != null ? regist.getDeptId() : firstDeptId(items));
        settlement.setDeptName(regist != null ? regist.getDeptName() : firstDeptName(items));
        settlement.setDoctorId(regist != null ? regist.getDoctorId()
                : admission != null ? admission.getAdmitDoctorId() : null);
        settlement.setDoctorName(regist != null ? regist.getDoctorName()
                : admission != null ? admission.getAdmitDoctorName() : null);
        settlement.setVisitType(regist == null ? null : visitTypeText(regist.getVisitType()));
        settlement.setSettlementType(bill.getSettlementMode());
        settlement.setInsuranceType(bill.getInsuranceType());
        settlement.setCoverageRatio(coverageRatio);
        fillPatientIdentity(settlement, bill.getPatientId() == null ? null : patientFacadeService.findPatient(bill.getPatientId()));
        fillDiagnosis(settlement);

        BigDecimal net = NumUtil.scale(NumUtil.orZero(bill.getTotalAmount()).subtract(NumUtil.orZero(bill.getDiscountAmount())), AMOUNT_SCALE);
        settlement.setTotalAmount(net);
        fillCategoryAmounts(settlement, items);
        // 三个数里只有统筹此刻已成事实（L2 逐行 split 的结果）；个账与自付是「钱怎么进来的」，
        // 要等 L3 收齐后由 settle() 回读，这里一律置 0，避免把预估数当成结算数报上去。
        settlement.setInsurancePay(pool);
        settlement.setPersonalPay(BigDecimal.ZERO);
        settlement.setSelfPay(BigDecimal.ZERO);

        if (existing == null) {
            settlement.setSettlementNo(redisSequenceService.generateInsuranceSettlementNo());
            settlement.setSettlementStatus(InsuranceSettlementStatusEnum.PENDING.getCode());
            settlement.setAuditStatus(0);
            this.save(settlement);
            log.info("[医保清单] 账单 {} 出清单 {}：费用 ¥{} 统筹 ¥{}", bill.getBillNo(),
                    settlement.getSettlementNo(), net.toPlainString(), pool.toPlainString());
        } else {
            this.updateById(settlement);
            log.info("[医保清单] 账单 {} 的清单 {} 按最新账单刷新", bill.getBillNo(), settlement.getSettlementNo());
        }
        return settlement;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ensureSettlementAfterFormalSettle(BizSettlementBill bill, List<BizSettlementBillItem> items) {
        if (bill == null || bill.getId() == null) {
            return;
        }
        // 门诊出账时 pool 已知、清单已经生成；住院是出账后才拿到 2207 回执，才需要补
        if (findByBill(bill.getId()) != null) {
            return;
        }
        BigDecimal pool = NumUtil.scale(NumUtil.orZero(bill.getPoolAmount()), AMOUNT_SCALE);
        // 判据是「医保到底付没付钱」：统筹 + 个账。只统筹为 0 就跳过会漏掉
        // 全个账的诊查费、门诊小额、居民门诊这类单——它们照样有医保结算单号、照样要报盘。
        BigDecimal insurancePay = pool.add(NumUtil.scale(NumUtil.orZero(bill.getAccountAmount()), AMOUNT_SCALE));
        if (insurancePay.signum() <= 0) {
            return;
        }
        BigDecimal net = NumUtil.scale(NumUtil.orZero(bill.getTotalAmount())
                .subtract(NumUtil.orZero(bill.getDiscountAmount())), AMOUNT_SCALE);
        BigDecimal ratio = net.signum() > 0
                ? pool.multiply(BigDecimal.valueOf(100)).divide(net, AMOUNT_SCALE, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        generateFromBill(bill, items, ratio);
    }

    @Override
    public BizInsuranceSettlement findReportedOfBill(Long billId) {
        if (billId == null) {
            return null;
        }
        List<BizInsuranceSettlement> hits = this.list(new LambdaQueryWrapper<BizInsuranceSettlement>()
                .eq(BizInsuranceSettlement::getBillId, billId)
                .eq(BizInsuranceSettlement::getDelFlag, 0)
                .in(BizInsuranceSettlement::getSettlementStatus, reportedStatuses())
                .orderByDesc(BizInsuranceSettlement::getId));
        return CollectionUtils.isEmpty(hits) ? null : hits.get(0);
    }

    @Override
    public void assertBillRefundable(Long billId, boolean wholeBill) {
        if (wholeBill) {
            return;
        }
        BizInsuranceSettlement reported = findReportedOfBill(billId);
        if (reported != null) {
            throw new BusinessException("该账单的医保结算清单「" + reported.getSettlementNo()
                    + "」已报盘上传，医保侧只有整单冲正（4102）、不能部分退费；"
                    + "请整单退费，或先在「医保结算」页撤销报盘后重新发起");
        }
    }

    // 结算与报盘

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void voidByBill(Long billId, String reason) {
        BizInsuranceSettlement settlement = findByBill(billId);
        if (settlement == null || InsuranceSettlementStatusEnum.VOIDED.getCode()
                .equals(settlement.getSettlementStatus())) {
            return;
        }
        if (isReported(settlement)) {
            // 撤销是外发：医保拒了就让调用方整笔回滚，绝不留下「账单没了、医保还记着这笔费用」
            sendCancel(settlement, "账单 " + settlement.getBillNo() + " 作废联动撤销：" + reason);
        }
        settlement.setSettlementStatus(InsuranceSettlementStatusEnum.VOIDED.getCode());
        this.updateById(settlement);
        log.info("[医保清单] 清单 {} 随账单 {} 作废，原因：{}", settlement.getSettlementNo(),
                settlement.getBillNo(), reason);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetByBill(Long billId, String reason) {
        BizInsuranceSettlement settlement = findByBill(billId);
        if (settlement == null
                || InsuranceSettlementStatusEnum.VOIDED.getCode().equals(settlement.getSettlementStatus())
                || isReported(settlement)) {
            // 已报盘的走不到这里（assertBillRefundable 已经把部分退回绝了）；
            // 万一状态在两步之间被人改动了，也只是不重置，不会把已报盘的清单悄悄抹掉
            return;
        }
        if (InsuranceSettlementStatusEnum.PENDING.getCode().equals(settlement.getSettlementStatus())) {
            return;
        }
        settlement.setSettlementStatus(InsuranceSettlementStatusEnum.PENDING.getCode());
        settlement.setPersonalPay(BigDecimal.ZERO);
        settlement.setSelfPay(BigDecimal.ZERO);
        settlement.setAuditStatus(0);
        settlement.setAuditRemark(TextUtil.cut("账单发生部分退费，医保结算作废重做：" + reason, 500));
        this.updateById(settlement);
        // updateById 跳过 null 字段：审核时间要显式清空，否则待结算的清单上还挂着一次审核记录
        this.update(new LambdaUpdateWrapper<BizInsuranceSettlement>()
                .eq(BizInsuranceSettlement::getId, settlement.getId())
                .set(BizInsuranceSettlement::getAuditTime, null));
        log.info("[医保清单] 清单 {} 因账单 {} 部分退费退回待结算", settlement.getSettlementNo(), settlement.getBillNo());
    }

    @Override
    public PreSettlementVO preSettlement(Long settlementId) {
        BizInsuranceSettlement settlement = requireSettlement(settlementId);
        FundSplit fund = computeFund(settlement);

        PreSettlementVO result = new PreSettlementVO();
        result.setSettlementId(settlementId);
        result.setTotalAmount(fund.total());
        result.setInsurancePay(fund.pool());
        // 预结算口径的「自付」= 个人应缴合计（个账 + 现金类），与医保局 4101 试算的字段含义一致
        result.setSelfPay(NumUtil.scale(fund.account().add(fund.cash()), AMOUNT_SCALE));
        result.setCoverageRatio(settlement.getCoverageRatio());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SettlementResultVO settle(Long settlementId) {
        BizInsuranceSettlement settlement = requireSettlement(settlementId);
        if (!InsuranceSettlementStatusEnum.PENDING.getCode().equals(settlement.getSettlementStatus())) {
            throw new BusinessException("当前状态是「"
                    + InsuranceSettlementStatusEnum.getLabel(settlement.getSettlementStatus()) + "」，不允许重复结算");
        }
        FundSplit fund = computeFund(settlement);
        // 费用分类每次结算重算：账单行才是分类的事实来源，清单上的数只是快照
        List<BizSettlementBillItem> items = bizSettlementBillItemMapper.selectByBill(settlement.getBillId());
        fillCategoryAmounts(settlement, items);

        settlement.setTotalAmount(fund.total());
        settlement.setInsurancePay(fund.pool());
        settlement.setPersonalPay(fund.account());
        settlement.setSelfPay(fund.cash());
        settlement.setSettlementStatus(InsuranceSettlementStatusEnum.SETTLED.getCode());
        // 守卫下沉到 WHERE：读-判-写之间并发状态变更会使 Java 侧「待结算」判断失效
        int rows = baseMapper.update(settlement, new LambdaUpdateWrapper<BizInsuranceSettlement>()
                .eq(BizInsuranceSettlement::getId, settlement.getId())
                .eq(BizInsuranceSettlement::getSettlementStatus, InsuranceSettlementStatusEnum.PENDING.getCode()));
        if (rows == 0) {
            throw new BusinessException("当前状态是「"
                    + InsuranceSettlementStatusEnum.getLabel(settlement.getSettlementStatus()) + "」，不允许重复结算"
                    + "（状态已被并发变更，请刷新后重试）");
        }

        SettlementResultVO result = new SettlementResultVO();
        result.setSettlementId(settlementId);
        result.setTotalAmount(fund.total());
        result.setInsurancePay(fund.pool());
        result.setPersonalPay(fund.account());
        result.setSelfPay(fund.cash());
        log.info("[医保结算] 清单 {} 结算完成：费用 ¥{} = 统筹 ¥{} + 个账 ¥{} + 自付 ¥{}",
                settlement.getSettlementNo(), fund.total().toPlainString(), fund.pool().toPlainString(),
                fund.account().toPlainString(), fund.cash().toPlainString());
        return result;
    }

    /**
     * G7 报盘上传：清单 2-已结算 → 组 4101 报文 → 台账落一条待发记录 →
     * {@link InsuranceChannelService#send} → 回执写回台账 → 回执成功才推到 3-已上传。
     *
     * <p>刻意不加 {@code @Transactional}：失败的报文记录必须留痕（对账与追溯依据），
     * 不能被业务异常回滚掉。
     */
    @Override
    public boolean uploadSettlement(Long settlementId) {
        BizInsuranceSettlement settlement = requireSettlement(settlementId);
        if (!InsuranceSettlementStatusEnum.SETTLED.getCode().equals(settlement.getSettlementStatus())) {
            throw new BusinessException("当前状态是「"
                    + InsuranceSettlementStatusEnum.getLabel(settlement.getSettlementStatus()) + "」，只有已结算的清单才能报盘");
        }
        BizSettlementBill bill = bizSettlementBillMapper.selectById(settlement.getBillId());
        if (bill == null) {
            throw new BusinessException("清单关联的结算账单不存在，无法报盘");
        }
        List<BizSettlementBillItem> items = bizSettlementBillItemMapper.selectByBill(bill.getId());

        // 报盘前把病案首页的其他诊断/手术补进清单明细：4101 的诊断段只从清单明细取，
        // 编码员只落了主诊断时整单会退化成不带 CC/MCC 的基础组，医保端也就分不出 MCC。
        // 必须先于合规审核：审核读的就是清单编码，补晚了这一轮审的还是缺手术/缺主诊断的旧数据，
        // A07（有手术性费用但无手术编码）之类会当场误拦，而补进来的行反倒赶不上当轮审核。
        ensureCodingFromCase(settlementId, bill.getEncounterId());

        // 上传前闸门：医保端在 4101 受理后即做清单质控、违规在结算时扣减，
        // 院内不先自查等于把可整改的错直接送进扣款环节。
        assertUploadableByCompliance(settlement);

        String tradeNo = nextTradeNo();
        BizInsuranceReport report = newReport(settlement, InsuranceReportTypeEnum.UPLOAD.getCode(), "4101", tradeNo);
        report.setPayload(buildUploadPayload(settlement, bill, items, tradeNo));
        report.setTotalAmount(settlement.getTotalAmount());
        report.setInsurancePay(settlement.getInsurancePay());
        report.setPersonalPay(settlement.getPersonalPay());
        report.setSelfPay(settlement.getSelfPay());
        bizInsuranceReportMapper.insert(report);

        InsuranceChannelService.Receipt receipt = insuranceChannelService.send(
                new InsuranceChannelService.OutboundMessage("4101", tradeNo, report.getPayload()));
        applyReceipt(report, receipt);
        if (!receipt.isSuccess()) {
            throw new BusinessException("医保报盘被拒：" + TextUtil.cut(receipt.getErrMsg(), 200));
        }
        settlement.setSettlementStatus(InsuranceSettlementStatusEnum.UPLOADED.getCode());
        settlement.setUploadTime(LocalDateTime.now());
        // 守卫下沉到 WHERE：读-判-写之间并发状态变更会使 Java 侧「已结算」判断失效
        int rows = baseMapper.update(settlement, new LambdaUpdateWrapper<BizInsuranceSettlement>()
                .eq(BizInsuranceSettlement::getId, settlement.getId())
                .eq(BizInsuranceSettlement::getSettlementStatus, InsuranceSettlementStatusEnum.SETTLED.getCode()));
        if (rows == 0) {
            throw new BusinessException("只有已结算的清单才能报盘（清单状态已被并发变更，请刷新后重试）");
        }
        return rows > 0;
    }

    /**
     * 上传前闸门（事中审核第一道）：必须有合规审核，且无高危未整改命中、审核后编码未再改动。
     *
     * <p>三条判据都对应医保端的真实前置条件：
     * ① 没审就传 —— 违规在结算时直接扣减，医院失去整改机会；
     * ② 高危命中未整改 —— 上传后必被清单质控拦下；
     * ③ 审核后改了码 —— 原审核结论已失效，必须重跑，否则改码即可绕过质控。
     * ①②③ 的「需要一次审核」都就地补跑，{@link BusinessException} 只在补审失败或补审后仍命中高危时抛。
     */
    private void assertUploadableByCompliance(BizInsuranceSettlement settlement) {
        BizComplianceAudit audit = latestComplianceAudit(settlement.getId());
        // 「没审过」和「审完又改了码」是同一件事：现有结论对不上现在的编码，都得当场补跑一次自查。
        // 真实业务里这一步发生在出院预分组/编码提交环节，报盘只做最后兜底，所以卡住的是真问题、
        // 不是流程顺序；上游 ensureCodingFromCase 刚补的主诊断/其他诊断/手术本身就属「改了码」，
        // 让操作员为系统自己的补码动作再手点一次审核，是把系统动作摊到人头上。
        // 补审失败（如无登录态触发）才退回提示人工审核，不掩盖原因。
        if (audit == null || codingChangedAfterAudit(settlement.getId(), audit)) {
            String why = audit == null ? "尚无合规审核" : "编码明细在审核之后有改动";
            try {
                complianceAuditService.audit(settlement.getId(), ComplianceAuditTypeEnum.SELF_CHECK.getCode());
            } catch (RuntimeException e) {
                log.warn("[报盘闸门] 清单 {} 自动补跑合规审核失败（{}）：{}", settlement.getId(), why, e.getMessage());
            }
            audit = latestComplianceAudit(settlement.getId());
            if (audit == null) {
                throw new BusinessException("该清单尚未执行合规审核且自动补审未成功，请先在「医保结算清单 → 合规审核」完成自查后再报盘");
            }
            if (codingChangedAfterAudit(settlement.getId(), audit)) {
                throw new BusinessException("编码明细在审核之后有改动，请重新执行合规审核后再报盘");
            }
        }
        List<BizComplianceAuditItem> serious = bizComplianceAuditItemMapper.selectList(
                new LambdaQueryWrapper<BizComplianceAuditItem>()
                        .eq(BizComplianceAuditItem::getAuditId, audit.getId())
                        .eq(BizComplianceAuditItem::getResult, 1)
                        .eq(BizComplianceAuditItem::getRiskLevel, 3)
                        .orderByAsc(BizComplianceAuditItem::getRuleCode));
        if (serious.isEmpty()) {
            return;
        }
        String rules = serious.stream()
                .limit(5)
                .map(i -> i.getRuleCode() + " " + i.getRuleName())
                .collect(Collectors.joining("；"));
        throw new BusinessException("合规审核存在 " + serious.size()
                + " 条高危命中，整改后重新审核再报盘：" + rules
                + (serious.size() > 5 ? " 等" : ""));
    }

    /** 审核之后编码明细又被改过（改码即可绕过质控，原结论已失效） */
    private boolean codingChangedAfterAudit(Long settlementId, BizComplianceAudit audit) {
        LocalDateTime codingTouched = latestCodingTime(settlementId);
        return codingTouched != null && audit.getAuditTime() != null
                && audit.getAuditTime().isBefore(codingTouched);
    }

    /** 该清单最近一次合规审核记录 */
    private BizComplianceAudit latestComplianceAudit(Long settlementId) {
        return bizComplianceAuditMapper.selectOne(
                new LambdaQueryWrapper<BizComplianceAudit>()
                        .eq(BizComplianceAudit::getSettlementId, settlementId)
                        .orderByDesc(BizComplianceAudit::getId)
                        .last("limit 1"));
    }

    /**
     * 编码明细最后改动时间（诊断、手术取较晚者）；无编码明细返回 null。
     */
    private LocalDateTime latestCodingTime(Long settlementId) {
        BizSettlementDiagnosis diag = bizSettlementDiagnosisMapper.selectOne(
                new LambdaQueryWrapper<BizSettlementDiagnosis>()
                        .eq(BizSettlementDiagnosis::getSettlementId, settlementId)
                        .orderByDesc(BizSettlementDiagnosis::getUpdateTime)
                        .last("limit 1"));
        BizSettlementOperation oper = bizSettlementOperationMapper.selectOne(
                new LambdaQueryWrapper<BizSettlementOperation>()
                        .eq(BizSettlementOperation::getSettlementId, settlementId)
                        .orderByDesc(BizSettlementOperation::getUpdateTime)
                        .last("limit 1"));
        LocalDateTime diagTime = diag == null ? null : diag.getUpdateTime();
        LocalDateTime operTime = oper == null ? null : oper.getUpdateTime();
        if (diagTime == null) {
            return operTime;
        }
        if (operTime == null) {
            return diagTime;
        }
        return diagTime.isAfter(operTime) ? diagTime : operTime;
    }

    // 报文台账与日对账

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelUpload(Long settlementId, String reason) {
        BizInsuranceSettlement settlement = requireSettlement(settlementId);
        if (!isReported(settlement)) {
            throw new BusinessException("只有已上传/已审核的清单才能撤销");
        }
        sendCancel(settlement, reason);
        settlement.setSettlementStatus(InsuranceSettlementStatusEnum.SETTLED.getCode());
        // 守卫下沉到 WHERE：读-判-写之间并发状态变更会使 Java 侧「已上传/已审核」判断失效
        int rows = baseMapper.update(settlement, new LambdaUpdateWrapper<BizInsuranceSettlement>()
                .eq(BizInsuranceSettlement::getId, settlement.getId())
                .in(BizInsuranceSettlement::getSettlementStatus,
                        InsuranceSettlementStatusEnum.UPLOADED.getCode(), InsuranceSettlementStatusEnum.AUDITED.getCode()));
        if (rows == 0) {
            throw new BusinessException("只有已上传/已审核的清单才能撤销（清单状态已被并发变更，请刷新后重试）");
        }
        // updateById 跳过 null 字段：上传时间必须显式清空，否则清单上永远挂着一次已经不成立的上传
        return this.update(new LambdaUpdateWrapper<BizInsuranceSettlement>()
                .eq(BizInsuranceSettlement::getId, settlement.getId())
                .set(BizInsuranceSettlement::getUploadTime, null));
    }

    /**
     * 发 4102 撤销：找本次清单最近一张回执成功的上传报文，撤销它、并把它标成「已被撤销」。
     *
     * <p>供收费员点「撤销报盘」与账单作废联动两处共用 —— 后者没有第二个入口可点。
     */
    private void sendCancel(BizInsuranceSettlement settlement, String reason) {
        List<BizInsuranceReport> uploads = bizInsuranceReportMapper.selectList(new LambdaQueryWrapper<BizInsuranceReport>()
                .eq(BizInsuranceReport::getSettlementId, settlement.getId())
                .eq(BizInsuranceReport::getReportType, InsuranceReportTypeEnum.UPLOAD.getCode())
                .eq(BizInsuranceReport::getStatus, InsuranceReportStatusEnum.SUCCESS.getCode())
                .orderByDesc(BizInsuranceReport::getId));
        if (CollectionUtils.isEmpty(uploads)) {
            throw new BusinessException("未找到回执成功的上传报文，无法撤销");
        }
        BizInsuranceReport original = uploads.get(0);
        String cutReason = TextUtil.hasText(reason) ? reason : "收费员冲正";

        String tradeNo = nextTradeNo();
        InsuranceCancelPayloadVO payload = new InsuranceCancelPayloadVO();
        payload.setMsgType("4102");
        payload.setTradeNo(tradeNo);
        payload.setOrigTradeNo(original.getTradeNo());
        payload.setSettlementNo(settlement.getSettlementNo());
        payload.setBillNo(settlement.getBillNo());
        payload.setPatientName(settlement.getPatientName());
        payload.setCancelReason(cutReason);
        payload.setSendTime(LocalDateTime.now().format(DateFormats.DATETIME));

        BizInsuranceReport cancel = newReport(settlement, InsuranceReportTypeEnum.CANCEL.getCode(), "4102", tradeNo);
        cancel.setOrigTradeNo(original.getTradeNo());
        cancel.setPayload(toPrettyJson(payload));
        cancel.setRemark(TextUtil.cut(cutReason, 490));
        cancel.setTotalAmount(settlement.getTotalAmount());
        cancel.setInsurancePay(settlement.getInsurancePay());
        cancel.setPersonalPay(settlement.getPersonalPay());
        cancel.setSelfPay(settlement.getSelfPay());
        bizInsuranceReportMapper.insert(cancel);

        InsuranceChannelService.Receipt receipt = insuranceChannelService.send(
                new InsuranceChannelService.OutboundMessage("4102", tradeNo, cancel.getPayload()));
        applyReceipt(cancel, receipt);
        if (!receipt.isSuccess()) {
            throw new BusinessException("医保撤销被拒：" + TextUtil.cut(receipt.getErrMsg(), 200));
        }
        original.setStatus(InsuranceReportStatusEnum.CANCELLED.getCode());
        bizInsuranceReportMapper.updateById(original);
    }

    @Override
    public PageResult<BizInsuranceReportVO> selectReportPage(Long settlementId, Integer reportType, Integer status,
                                                             int pageNum, int pageSize) {
        LambdaQueryWrapper<BizInsuranceReport> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(settlementId != null, BizInsuranceReport::getSettlementId, settlementId)
                .eq(reportType != null, BizInsuranceReport::getReportType, reportType)
                .eq(status != null, BizInsuranceReport::getStatus, status)
                .select(BizInsuranceReport.class, fi ->
                        !"payload".equals(fi.getProperty()) && !"replyPayload".equals(fi.getProperty()))
                .orderByDesc(BizInsuranceReport::getId);
        Page<BizInsuranceReport> page = bizInsuranceReportMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        List<BizInsuranceReportVO> records = new ArrayList<>(page.getRecords().size());
        for (BizInsuranceReport row : page.getRecords()) {
            BizInsuranceReportVO vo = new BizInsuranceReportVO();
            BeanUtils.copyProperties(row, vo);
            records.add(vo);
        }
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public BizInsuranceReportVO getReportDetail(Long reportId) {
        BizInsuranceReport report = bizInsuranceReportMapper.selectById(reportId);
        if (report == null) {
            throw new BusinessException("报文记录不存在");
        }
        BizInsuranceReportVO vo = new BizInsuranceReportVO();
        BeanUtils.copyProperties(report, vo);
        return vo;
    }

    // 内部：账单与流水口径

    @Override
    public ReconcileResultVO reconcile(LocalDate billDate) {
        return computeReconcile(billDate, true);
    }

    @Override
    public ReconcileResultVO previewReconcile(LocalDate billDate) {
        return computeReconcile(billDate, false);
    }

    /**
     * 账期对账主体：本地 vs 医保侧，<b>门诊与住院分开勾对</b>。
     *
     * <p>为什么必须分类别：3202 明细同时回 2207 门诊结算与 2304 住院结算（本机一日门诊挂号上千笔、
     * 全是 9 元诊查费），本地账单头也有门诊/住院两种。混在一张表里比，门诊未上送的那批会整批变成
     * 「医保侧多出」，结算员面对几百条 9 元差异无法收口 —— 金额不大、笔数爆炸，真正的大额住院差异
     * 反而被埋掉。分开之后：住院逐笔核，门诊只看日结总账。
     *
     * @param persist true 落账期台账（按钮/定时任务用）；false 只算不落库（门诊日结只读预览用）
     */
    private ReconcileResultVO computeReconcile(LocalDate billDate, boolean persist) {
        // 本地口径：当日「医保联网结算」的收费账单（已支付 / 已作废 / 已退费都算，
        // 作废与退费同样在医保侧留痕，得跟 3202 的撤销结果对上）。
        // 不拿「已上传清单」当口径：上传只是报盘动作，报盘延后或失败不代表这笔医保结算没发生，
        // 用清单对账会把真账漏成「医保侧多差」。
        List<BizSettlementBill> localBills = bizSettlementBillMapper.selectList(
                new LambdaQueryWrapper<BizSettlementBill>()
                        .eq(BizSettlementBill::getBillDate, billDate)
                        .eq(BizSettlementBill::getSettlementMode, 2)
                        .in(BizSettlementBill::getBillStatus, BillStatusEnum.PAID.getCode(),
                                BillStatusEnum.VOIDED.getCode(), BillStatusEnum.REFUNDED.getCode())
                        .orderByAsc(BizSettlementBill::getId));
        // 本地已开单、医保也回了盘，但账单状态没推进（待支付/部分支付）：挂号医保结算回写漏掉时就这样。
        // 这类不能算「医保侧多出」——本地单在，只是没销账，标成「本地未销账」让人去补。
        List<BizSettlementBill> unsettledBills = bizSettlementBillMapper.selectList(
                new LambdaQueryWrapper<BizSettlementBill>()
                        .eq(BizSettlementBill::getBillDate, billDate)
                        .eq(BizSettlementBill::getSettlementMode, 2)
                        .in(BizSettlementBill::getBillStatus, BillStatusEnum.UNPAID.getCode(),
                                BillStatusEnum.PARTIAL_PAID.getCode())
                        .orderByAsc(BizSettlementBill::getId));
        // 医保侧口径：走网关拉当日账单（Mock 实现取报文台账中回执成功且未被撤销的上传记录）
        List<InsuranceChannelService.RemoteSettlement> remotes = insuranceChannelService.queryDayBill(billDate);
        // 总账（3201）与明细（3202）互校：医保端总账笔数/金额应与明细合计一致，
        // 不一致说明医保端整批数据有问题（补传未入账、批量撤销），先记差异再逐笔勾对。
        InsuranceChannelService.RemoteDaySum sum = insuranceChannelService.dayBillSum(billDate);
        List<ReconcileResultVO.Diff> sumDiffs = new ArrayList<>();
        java.math.BigDecimal detailTotal = remotes.stream()
                .map(InsuranceChannelService.RemoteSettlement::getTotalAmount)
                .filter(java.util.Objects::nonNull)
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        if (sum.getCount() != remotes.size()
                || (sum.getTotalAmount() != null && sum.getTotalAmount().compareTo(detailTotal) != 0)) {
            sumDiffs.add(new ReconcileResultVO.Diff("总账(3201)", null,
                    "医保端总账与明细不符：总账 " + sum.getCount() + " 笔 / ¥" + NumUtil.plain(sum.getTotalAmount()),
                    detailTotal, sum.getTotalAmount(), InsuranceReconcileDiffTypeEnum.SUM_MISMATCH.getCode()));
        }

        ReconcileResultVO vo = new ReconcileResultVO();
        vo.setBillDate(billDate.toString());
        vo.setLocalCount(localBills.size() + unsettledBills.size());
        vo.setLocalTotal(sum(localBills, BizSettlementBill::getTotalAmount)
                .add(sum(unsettledBills, BizSettlementBill::getTotalAmount)));
        vo.setLocalInsurancePay(localBills.stream()
                .map(b -> NumUtil.orZero(b.getPoolAmount()).add(NumUtil.orZero(b.getAccountAmount())))
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        vo.setRemoteCount(remotes.size());
        vo.setRemoteTotal(sum(remotes, InsuranceChannelService.RemoteSettlement::getTotalAmount));
        vo.setRemoteInsurancePay(sum(remotes, InsuranceChannelService.RemoteSettlement::getInsurancePay));

        List<BizInsuranceReport> dayReports = bizInsuranceReportMapper.selectList(new LambdaQueryWrapper<BizInsuranceReport>()
                .eq(BizInsuranceReport::getBillDate, billDate)
                .select(BizInsuranceReport.class, fi ->
                        !"payload".equals(fi.getProperty()) && !"replyPayload".equals(fi.getProperty())));
        vo.setUploadSuccess((int) dayReports.stream().filter(r -> InsuranceReportTypeEnum.UPLOAD.getCode().equals(r.getReportType()) && InsuranceReportStatusEnum.SUCCESS.getCode().equals(r.getStatus())).count());
        vo.setUploadFail((int) dayReports.stream().filter(r -> InsuranceReportTypeEnum.UPLOAD.getCode().equals(r.getReportType()) && InsuranceReportStatusEnum.FAIL.getCode().equals(r.getStatus())).count());
        vo.setUploadCancelled((int) dayReports.stream().filter(r -> InsuranceReportTypeEnum.UPLOAD.getCode().equals(r.getReportType()) && InsuranceReportStatusEnum.CANCELLED.getCode().equals(r.getStatus())).count());
        vo.setCancelSent((int) dayReports.stream().filter(r -> InsuranceReportTypeEnum.CANCEL.getCode().equals(r.getReportType()) && InsuranceReportStatusEnum.SUCCESS.getCode().equals(r.getStatus())).count());

        // 按就诊类型分组：门诊对门诊、住院对住院、类别不明的单独一组（不硬塞进住院）
        List<ReconcileResultVO.Diff> diffs = new ArrayList<>(sumDiffs);
        List<ReconcileResultVO.TypeSum> typeSums = new ArrayList<>();
        for (Integer encounterType : new Integer[]{
                EncounterTypeEnum.OUTPATIENT.getCode(), EncounterTypeEnum.INPATIENT.getCode(), null}) {
            List<BizSettlementBill> typeLocals = localBills.stream()
                    .filter(b -> java.util.Objects.equals(b.getEncounterType(), encounterType))
                    .toList();
            List<InsuranceChannelService.RemoteSettlement> typeRemotes = remotes.stream()
                    .filter(r -> java.util.Objects.equals(r.getEncounterType(), encounterType))
                    .toList();
            if (encounterType == null && typeLocals.isEmpty() && typeRemotes.isEmpty()) {
                continue;
            }
            List<BizSettlementBill> typeUnsettled = unsettledBills.stream()
                    .filter(b -> java.util.Objects.equals(b.getEncounterType(), encounterType))
                    .toList();
            List<ReconcileResultVO.Diff> typeDiffs = matchByEncounterType(encounterType, typeLocals, typeRemotes, typeUnsettled);
            diffs.addAll(typeDiffs);
            typeSums.add(typeSum(encounterType, typeLocals, typeUnsettled, typeRemotes, typeDiffs));
        }
        vo.setDiffs(diffs);
        vo.setTypeSums(typeSums);
        vo.setMatched(diffs.stream()
                .noneMatch(d -> !InsuranceReconcileDiffTypeEnum.LOCAL_UNSETTLED.getCode().equals(d.getDiffType()))
                && vo.getLocalCount().equals(vo.getRemoteCount()));
        // 差异落账期台账：待办只是提醒，台账才是底账（人工结论不被重跑覆盖）
        if (persist) {
            persistReconcileDiffs(billDate, diffs);
        }
        return vo;
    }

    /**
     * 同一就诊类型内逐笔勾对：3202 明细带 bill_no，本地账单头也有 bill_no，
     * 这是两边唯一的共同键（医保结算单号由局端生成，HIS 未必都落下来了）。
     */
    private List<ReconcileResultVO.Diff> matchByEncounterType(Integer encounterType,
                                                             List<BizSettlementBill> localBills,
                                                             List<InsuranceChannelService.RemoteSettlement> remotes,
                                                             List<BizSettlementBill> unsettledBills) {
        Map<String, InsuranceChannelService.RemoteSettlement> remoteByBillNo = remotes.stream()
                .filter(r -> TextUtil.hasText(r.getBillNo()))
                .collect(Collectors.toMap(InsuranceChannelService.RemoteSettlement::getBillNo,
                        Function.identity(), (a, b) -> a));
        Map<String, BizSettlementBill> unsettledByNo = unsettledBills.stream()
                .filter(b -> TextUtil.hasText(b.getBillNo()))
                .collect(Collectors.toMap(BizSettlementBill::getBillNo, Function.identity(), (a, b) -> a));
        List<ReconcileResultVO.Diff> diffs = new ArrayList<>();
        for (BizSettlementBill local : localBills) {
            InsuranceChannelService.RemoteSettlement remote = remoteByBillNo.remove(local.getBillNo());
            unsettledByNo.remove(local.getBillNo());
            if (remote == null) {
                diffs.add(newDiff(local.getBillNo(), null,
                        "本地已结算但医保侧无对应结算（可能已撤销或丢单）", local.getTotalAmount(), null,
                        InsuranceReconcileDiffTypeEnum.LOCAL_ONLY.getCode(), encounterType, null));
            } else if (remote.getTotalAmount() == null || local.getTotalAmount() == null
                    || remote.getTotalAmount().compareTo(local.getTotalAmount()) != 0) {
                diffs.add(newDiff(local.getBillNo(), remote.getTradeNo(),
                        "金额不符", local.getTotalAmount(), remote.getTotalAmount(),
                        InsuranceReconcileDiffTypeEnum.AMOUNT_MISMATCH.getCode(), encounterType, remote.getMedType()));
            }
        }
        remoteByBillNo.values().forEach(remote -> {
            BizSettlementBill unsettled = unsettledByNo.remove(remote.getBillNo());
            if (unsettled != null) {
                diffs.add(newDiff(remote.getBillNo(), remote.getTradeNo(),
                        "本地已开单未销账（医保已回盘 ¥" + NumUtil.plain(remote.getTotalAmount()) + "）",
                        unsettled.getTotalAmount(), remote.getTotalAmount(),
                        InsuranceReconcileDiffTypeEnum.LOCAL_UNSETTLED.getCode(), encounterType, remote.getMedType()));
                return;
            }
            diffs.add(newDiff(remote.getBillNo(), remote.getTradeNo(),
                    "医保侧多出差笔（本地无对应结算或已回滚）", null, remote.getTotalAmount(),
                    InsuranceReconcileDiffTypeEnum.REMOTE_ONLY.getCode(), encounterType, remote.getMedType()));
        });
        return diffs;
    }

    private ReconcileResultVO.Diff newDiff(String settlementNo, String tradeNo, String issue,
                                           BigDecimal localAmount, BigDecimal remoteAmount,
                                           Integer diffType, Integer encounterType, String medType) {
        ReconcileResultVO.Diff diff = new ReconcileResultVO.Diff(settlementNo, tradeNo, issue,
                localAmount, remoteAmount, diffType);
        diff.setEncounterType(encounterType);
        diff.setMedType(medType);
        return diff;
    }

    /**
     * 一个就诊类型的核对汇总：门诊看笔数金额与总账是否相符，住院逐笔核。
     */
    private ReconcileResultVO.TypeSum typeSum(Integer encounterType,
                                             List<BizSettlementBill> locals,
                                             List<BizSettlementBill> unsettled,
                                             List<InsuranceChannelService.RemoteSettlement> remotes,
                                             List<ReconcileResultVO.Diff> diffs) {
        ReconcileResultVO.TypeSum typeSum = new ReconcileResultVO.TypeSum();
        typeSum.setEncounterType(encounterType);
        typeSum.setEncounterTypeText(EncounterTypeEnum.getLabel(encounterType, "类别不明"));
        // 未销账的单本地是有的：漏销账不等于本地少一笔，笔数与金额都得算进本地侧
        List<BizSettlementBill> localAll = new ArrayList<>(locals);
        localAll.addAll(unsettled);
        typeSum.setLocalCount(localAll.size());
        typeSum.setLocalTotal(sum(localAll, BizSettlementBill::getTotalAmount));
        typeSum.setRemoteCount(remotes.size());
        typeSum.setRemoteTotal(sum(remotes, InsuranceChannelService.RemoteSettlement::getTotalAmount));
        // 「本地未销账」两边金额一致，只是状态没销，不能算进金额差异，否则账平了还显示差几百块
        List<ReconcileResultVO.Diff> realDiffs = diffs.stream()
                .filter(d -> !InsuranceReconcileDiffTypeEnum.LOCAL_UNSETTLED.getCode().equals(d.getDiffType()))
                .toList();
        typeSum.setUnsettledCount(diffs.size() - realDiffs.size());
        typeSum.setDiffCount(realDiffs.size());
        typeSum.setDiffAmount(realDiffs.stream()
                .map(d -> NumUtil.orZero(d.getLocalAmount()).subtract(NumUtil.orZero(d.getRemoteAmount())).abs())
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        typeSum.setMatched(realDiffs.isEmpty() && localAll.size() == remotes.size());
        return typeSum;
    }


    /**
     * 把一轮对账的差异写进账期台账。
     * 幂等键（账期 + 结算单号 + 差异类型）：本轮仍复现的刷新金额与批次，人工结论不动；
     * 上轮有、本轮没了的，若还挂「待处理」就置「已消除」—— 下一轮勾对已平，不该继续占人工。
     */
    private void persistReconcileDiffs(LocalDate billDate, List<ReconcileResultVO.Diff> diffs) {
        String batchNo = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        if (!CollectionUtils.isEmpty(diffs)) {
            // 对账既可能由前端按钮触发（有登录态），也可能由定时任务触发（无线程用户），
            // create_by 是 NOT NULL 列，这里按来源给操作人
            CurrentUser currentUser = UserUtils.getCurrentUser();
            String operator = currentUser == null ? "系统对账" : currentUser.getEmployeeName();
            List<BizInsuranceReconcileDiff> rows = new ArrayList<>(diffs.size());
            for (ReconcileResultVO.Diff diff : diffs) {
                BizInsuranceReconcileDiff row = new BizInsuranceReconcileDiff();
                row.setBillDate(billDate);
                row.setSettleNo(TextUtil.hasText(diff.getSettlementNo()) ? diff.getSettlementNo() : "");
                row.setTradeNo(diff.getTradeNo());
                row.setEncounterType(diff.getEncounterType());
                row.setMedType(TextUtil.cut(diff.getMedType(), 8));
                row.setDiffType(diff.getDiffType() == null
                        ? InsuranceReconcileDiffTypeEnum.LOCAL_ONLY.getCode() : diff.getDiffType());
                row.setDiffDesc(TextUtil.cut(diff.getIssue(), 500));
                row.setLocalAmount(diff.getLocalAmount());
                row.setRemoteAmount(diff.getRemoteAmount());
                row.setHandleStatus(InsuranceReconcileHandleStatusEnum.PENDING.getCode());
                row.setBatchNo(batchNo);
                row.setCreateBy(operator);
                row.setUpdateBy(operator);
                rows.add(row);
            }
            bizInsuranceReconcileDiffMapper.upsertBatch(rows);
        }
        int resolved = bizInsuranceReconcileDiffMapper.resolveMissing(billDate, batchNo);
        if (resolved > 0) {
            log.info("医保对账台账：账期 {} 有 {} 条上期差异本轮未复现，已置为已消除", billDate, resolved);
        }
    }

    @Override
    public PageResult<InsuranceReconcileDiffVO> pageReconcileDiff(InsuranceReconcileDiffPageQueryDTO query) {
        LambdaQueryWrapper<BizInsuranceReconcileDiff> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(query.getBillDate() != null, BizInsuranceReconcileDiff::getBillDate, query.getBillDate())
                .eq(query.getHandleStatus() != null, BizInsuranceReconcileDiff::getHandleStatus, query.getHandleStatus())
                .eq(query.getDiffType() != null, BizInsuranceReconcileDiff::getDiffType, query.getDiffType())
                .eq(query.getEncounterType() != null, BizInsuranceReconcileDiff::getEncounterType, query.getEncounterType())
                .like(TextUtil.hasText(query.getSettleNo()), BizInsuranceReconcileDiff::getSettleNo, query.getSettleNo())
                .orderByDesc(BizInsuranceReconcileDiff::getBillDate)
                .orderByAsc(BizInsuranceReconcileDiff::getHandleStatus)
                .orderByAsc(BizInsuranceReconcileDiff::getSettleNo);
        Page<BizInsuranceReconcileDiff> page = bizInsuranceReconcileDiffMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        List<InsuranceReconcileDiffVO> records = new ArrayList<>(page.getRecords().size());
        for (BizInsuranceReconcileDiff row : page.getRecords()) {
            InsuranceReconcileDiffVO vo = new InsuranceReconcileDiffVO();
            BeanUtils.copyProperties(row, vo);
            vo.setBillDate(row.getBillDate() == null ? null : row.getBillDate().toString());
            vo.setDiffTypeText(InsuranceReconcileDiffTypeEnum.getLabel(row.getDiffType()));
            vo.setHandleStatusText(InsuranceReconcileHandleStatusEnum.getLabel(row.getHandleStatus()));
            vo.setEncounterTypeText(EncounterTypeEnum.getLabel(row.getEncounterType()));
            records.add(vo);
        }
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleReconcileDiff(InsuranceReconcileDiffHandleDTO dto) {
        BizInsuranceReconcileDiff row = bizInsuranceReconcileDiffMapper.selectById(dto.getId());
        if (row == null) {
            throw new BusinessException("差异记录不存在");
        }
        // 系统态（待处理 0 / 已消除 4）只能由对账流程推进，不接受人工改写
        if (!InsuranceReconcileHandleStatusEnum.isManualCode(dto.getHandleStatus())) {
            throw new BusinessException("处理结论取值不合法");
        }
        // 业务规则：判「无需处理」必须写清理由，否则台账上这条等于没交代
        if (InsuranceReconcileHandleStatusEnum.IGNORED.getCode().equals(dto.getHandleStatus())
                && !TextUtil.hasText(dto.getHandleRemark())) {
            throw new BusinessException("选「无需处理」必须填写处理说明");
        }
        row.setHandleStatus(dto.getHandleStatus());
        row.setHandleRemark(TextUtil.cut(dto.getHandleRemark(), 500));
        CurrentUser operator = UserUtils.getCurrentUser();
        row.setHandleBy(operator == null ? null : operator.getEmployeeName());
        row.setHandleById(operator == null ? null : operator.getEmployeeId());
        row.setHandleTime(LocalDateTime.now());
        bizInsuranceReconcileDiffMapper.updateById(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean auditSettlement(Long settlementId, boolean approved, String remark) {
        BizInsuranceSettlement settlement = requireSettlement(settlementId);
        if (!InsuranceSettlementStatusEnum.UPLOADED.getCode().equals(settlement.getSettlementStatus())) {
            throw new BusinessException("当前状态是「"
                    + InsuranceSettlementStatusEnum.getLabel(settlement.getSettlementStatus()) + "」，只有已上传的清单才能审核");
        }
        settlement.setAuditStatus(approved ? 1 : 2);
        settlement.setAuditTime(LocalDateTime.now());
        settlement.setAuditRemark(TextUtil.cut(remark, 500));
        if (approved) {
            settlement.setSettlementStatus(InsuranceSettlementStatusEnum.AUDITED.getCode());
        }
        // 守卫下沉到 WHERE：读-判-写之间并发状态变更会使 Java 侧「已上传」判断失效
        int rows = baseMapper.update(settlement, new LambdaUpdateWrapper<BizInsuranceSettlement>()
                .eq(BizInsuranceSettlement::getId, settlement.getId())
                .eq(BizInsuranceSettlement::getSettlementStatus, InsuranceSettlementStatusEnum.UPLOADED.getCode()));
        if (rows == 0) {
            throw new BusinessException("当前状态是「"
                    + InsuranceSettlementStatusEnum.getLabel(settlement.getSettlementStatus()) + "」，只有已上传的清单才能审核"
                    + "（状态已被并发变更，请刷新后重试）");
        }
        return rows > 0;
    }

    /**
     * 清单的三个数现算：统筹来自账单，个账与自付来自账单名下的成功收款流水。
     *
     * <p>门禁是「账单已付清」：只有收齐时费用 = 统筹 + 个账 + 自付才成立，
     * 没收清就来结算，报给医保的自付会比患者实际掏的钱少，日结必然差一块。
     */
    private FundSplit computeFund(BizInsuranceSettlement settlement) {
        BizSettlementBill bill = bizSettlementBillMapper.selectById(settlement.getBillId());
        if (bill == null) {
            throw new BusinessException("清单关联的结算账单不存在");
        }
        BillStatusEnum billStatus = BillStatusEnum.fromCode(bill.getBillStatus());
        if (billStatus == BillStatusEnum.VOIDED) {
            throw new BusinessException("结算账单 " + bill.getBillNo() + " 已作废，清单不能结算");
        }
        BigDecimal payable = NumUtil.scale(NumUtil.orZero(bill.getPayableAmount()), AMOUNT_SCALE);
        BigDecimal account = BigDecimal.ZERO;
        BigDecimal cash = BigDecimal.ZERO;
        for (BizPaymentTxn txn : bizPaymentTxnMapper.selectByBill(bill.getId())) {
            if (!PayTxnStatusEnum.SUCCESS.getCode().equals(txn.getTxnStatus())) {
                continue;
            }
            // 流水带符号（收款正、退款负），直接累加即为净实付
            if (PaymentMethodEnum.INSURANCE_ACCOUNT.getCode().equals(txn.getPayMethod())) {
                account = account.add(NumUtil.orZero(txn.getAmount()));
            } else {
                cash = cash.add(NumUtil.orZero(txn.getAmount()));
            }
        }
        account = NumUtil.scale(account, AMOUNT_SCALE);
        cash = NumUtil.scale(cash, AMOUNT_SCALE);
        BigDecimal paid = NumUtil.scale(account.add(cash), AMOUNT_SCALE);
        if (paid.compareTo(payable) < 0) {
            throw new BusinessException("结算账单 " + bill.getBillNo() + " 尚未收清（已收 ¥"
                    + paid.toPlainString() + " / 应缴 ¥" + payable.toPlainString() + "），医保结算要等钱收齐后再做");
        }
        return new FundSplit(NumUtil.scale(NumUtil.orZero(bill.getTotalAmount()).subtract(NumUtil.orZero(bill.getDiscountAmount())), AMOUNT_SCALE),
                NumUtil.scale(NumUtil.orZero(bill.getPoolAmount()), AMOUNT_SCALE), account, cash);
    }

    /**
     * 按账单行汇总费用分类。
     *
     * <p>取「行金额 - 行优惠」而不是行金额：分类合计必须等于清单总费用，
     * 否则医保前置机的 4101 校验第一步就过不去（总费用与明细对不上）。
     */
    private void fillCategoryAmounts(BizInsuranceSettlement settlement, List<BizSettlementBillItem> items) {
        Map<PaymentItemTypeEnum, BigDecimal> buckets = new EnumMap<>(PaymentItemTypeEnum.class);
        for (BizSettlementBillItem item : items == null ? List.<BizSettlementBillItem>of() : items) {
            PaymentItemTypeEnum type = PaymentItemTypeEnum.fromCode(item.getItemType());
            if (type == null) {
                type = PaymentItemTypeEnum.TREATMENT;
            }
            BigDecimal net = NumUtil.scale(NumUtil.orZero(item.getAmount()).subtract(NumUtil.orZero(item.getDiscountAmount())), AMOUNT_SCALE);
            buckets.merge(type, net, BigDecimal::add);
        }
        settlement.setDrugAmount(NumUtil.scale(bucket(buckets, PaymentItemTypeEnum.WESTERN_MEDICINE,
                PaymentItemTypeEnum.CHINESE_PATENT_MEDICINE, PaymentItemTypeEnum.CHINESE_HERBAL_MEDICINE), AMOUNT_SCALE));
        settlement.setInspectionAmount(NumUtil.scale(bucket(buckets, PaymentItemTypeEnum.EXAMINATION), AMOUNT_SCALE));
        settlement.setLaboratoryAmount(NumUtil.scale(bucket(buckets, PaymentItemTypeEnum.LABORATORY_TEST), AMOUNT_SCALE));
        settlement.setTreatmentAmount(NumUtil.scale(bucket(buckets, PaymentItemTypeEnum.TREATMENT), AMOUNT_SCALE));
        settlement.setMaterialAmount(NumUtil.scale(bucket(buckets, PaymentItemTypeEnum.CONSUMABLE), AMOUNT_SCALE));
        settlement.setOtherAmount(NumUtil.scale(bucket(buckets, PaymentItemTypeEnum.REGISTRATION_FEE), AMOUNT_SCALE));
    }

    private BigDecimal bucket(Map<PaymentItemTypeEnum, BigDecimal> buckets, PaymentItemTypeEnum... types) {
        BigDecimal total = BigDecimal.ZERO;
        for (PaymentItemTypeEnum type : types) {
            total = total.add(buckets.getOrDefault(type, BigDecimal.ZERO));
        }
        return total;
    }

    /**
     * 参保人身份在出账时快照进清单。
     *
     * <p>4101 报文直接读实体（{@code buildUploadPayload}），医保局靠身份证号匹配参保人 ——
     * 只在详情接口里从档案回补，报出去的报文就是一张没有人的清单。
     */
    private void fillPatientIdentity(BizInsuranceSettlement settlement, PatientBriefVO patient) {
        if (patient == null) {
            return;
        }
        settlement.setIdCard(patient.getIdCard());
        settlement.setMedicalInsuranceNo(patient.getMedicalInsuranceNo());
        if (settlement.getGender() == null) {
            settlement.setGender(patient.getGender());
        }
        if (settlement.getAge() == null) {
            settlement.setAge(patient.getAge());
        }
        if (!TextUtil.hasText(settlement.getInsuranceType())) {
            settlement.setInsuranceType(patient.getMedicalInsuranceType());
        }
    }

    private void fillDiagnosis(BizInsuranceSettlement settlement) {
        if (settlement.getRegistId() == null) {
            return;
        }
        MedicalRecordBriefVO record = emrFacadeService.findLatestMedicalRecordByRegist(settlement.getRegistId());
        if (record == null) {
            return;
        }
        settlement.setGender(record.getGender());
        settlement.setAge(record.getAge());
        settlement.setDiagnosis(record.getDiagnosis());
        settlement.setDiagnosisCode(record.getDiagnosisCode());
        settlement.setDiagnosisName(record.getDiagnosisName());
    }

    /**
     * 组装 4101 上传报文：账单头 + 逐行 split（医保要按项目核费用，整单一个数报不出去）
     */
    private String buildUploadPayload(BizInsuranceSettlement s, BizSettlementBill bill,
                                      List<BizSettlementBillItem> items, String tradeNo) {
        InsuranceUploadPayloadVO.Patient patient = new InsuranceUploadPayloadVO.Patient();
        patient.setPatientNo(s.getPatientNo());
        patient.setPatientName(s.getPatientName());
        patient.setGender(s.getGender());
        patient.setAge(s.getAge());
        patient.setIdCard(s.getIdCard());
        patient.setInsuranceNo(s.getMedicalInsuranceNo());
        patient.setInsuranceType(s.getInsuranceType());

        InsuranceUploadPayloadVO.Visit visit = new InsuranceUploadPayloadVO.Visit();
        visit.setBillNo(bill.getBillNo());
        visit.setEncounterType(EncounterTypeEnum.getLabel(bill.getEncounterType()));
        visit.setVisitType(s.getVisitType());
        visit.setDeptName(s.getDeptName());
        visit.setDoctorName(s.getDoctorName());
        visit.setDiagnosisCode(s.getDiagnosisCode());
        visit.setDiagnosisName(TextUtil.hasText(s.getDiagnosisName()) ? s.getDiagnosisName() : s.getDiagnosis());

        InsuranceUploadPayloadVO.Fees fees = new InsuranceUploadPayloadVO.Fees();
        fees.setTotal(s.getTotalAmount());
        fees.setDrug(s.getDrugAmount());
        fees.setInspection(s.getInspectionAmount());
        fees.setLaboratory(s.getLaboratoryAmount());
        fees.setTreatment(s.getTreatmentAmount());
        fees.setMaterial(s.getMaterialAmount());
        fees.setOther(s.getOtherAmount());

        InsuranceUploadPayloadVO.Fund fund = new InsuranceUploadPayloadVO.Fund();
        fund.setCoverageRatio(s.getCoverageRatio());
        fund.setInsurancePay(s.getInsurancePay());
        fund.setPersonalPay(s.getPersonalPay());
        fund.setSelfPay(s.getSelfPay());

        // 国家医保编码翻译：清单明细必须报 14 位国家目录码，医保端按院内编码入不了目录（整行按自费核）。
        // 口径与实时结算 2303 完全一致（同一 matchKey + 6-账单项目兜底），两条出口不许各写一套。
        Map<String, YbMappingMatchVO> mappings = ybMappingService.matchByItemCodes(
                items.stream().map(BizSettlementBillItem::getItemCode)
                        .filter(TextUtil::hasText).distinct().collect(Collectors.toList()));
        List<String> unmapped = new ArrayList<>();

        List<InsuranceUploadPayloadVO.Item> lines = new ArrayList<>(items.size());
        for (BizSettlementBillItem item : items) {
            InsuranceUploadPayloadVO.Item line = new InsuranceUploadPayloadVO.Item();
            line.setItemType(item.getItemType());
            line.setItemTypeName(itemTypeText(item.getItemType()));
            line.setItemCode(item.getItemCode());
            YbMappingMatchVO mapping = mappings.get(YbMappingService.matchKey(
                    YbMappingService.mappingItemTypeOf(item.getItemType()), item.getItemCode()));
            if (mapping == null) {
                // 兜底：字典外编码（JZCF 急诊诊查费、BED-STD-3 住院床位费等历史上绕过院内五张字典
                // 直接记账的）在对照页按 6-账单项目 挂国家码，这里补一次反查。
                mapping = mappings.get(YbMappingService.matchKey(
                        YbMappingItemTypeEnum.LEDGER.getCode(), item.getItemCode()));
            }
            if (mapping == null || !TextUtil.hasText(mapping.getYbCode())) {
                line.setYbCode("");
                unmapped.add(item.getItemCode() + " " + item.getItemName());
            } else {
                line.setYbCode(mapping.getYbCode());
                line.setYbName(mapping.getYbName());
            }
            line.setItemName(item.getItemName());
            line.setSpecification(item.getSpecification());
            line.setUnit(item.getUnit());
            line.setQuantity(item.getQuantity());
            line.setPrice(item.getPrice());
            line.setAmount(item.getAmount());
            line.setDiscount(item.getDiscountAmount());
            line.setCatalogType(item.getCatalogType());
            line.setPool(item.getPoolAmount());
            line.setSelf(item.getSelfAmount());
            lines.add(line);
        }
        if (!unmapped.isEmpty()) {
            // 不阻断上传：未对照行照样报（带空码 + 院内编码），但必须留痕，
            // 否则「这单为什么全按自费」在清单里查不出原因。
            log.warn("医保结算清单 {} 有 {}/{} 行未对照国家医保编码，将按自费上报：{}",
                    s.getSettlementNo(), unmapped.size(), items.size(), String.join("; ", unmapped));
        }

        InsuranceUploadPayloadVO payload = new InsuranceUploadPayloadVO();
        payload.setMsgType("4101");
        payload.setTradeNo(tradeNo);
        payload.setFixMedinsCode("H4301000001");
        payload.setFixMedinsName("长沙市麓康医院");
        payload.setSettlementNo(s.getSettlementNo());
        payload.setSendTime(LocalDateTime.now().format(DateFormats.DATETIME));
        payload.setPatient(patient);
        payload.setVisit(visit);
        payload.setFees(fees);
        payload.setFund(fund);
        payload.setItems(lines);
        // 诊断/手术明细：医保端靠它分 DRG 组，清单本身又是上报载体，所以**清单编码明细优先**。
        // 以前这里直接取病案首页明细，导致编码员在「合规审核」维护的其他诊断进不了报文——
        // 页面上写一套、报出去另一套。病案明细只在清单还没维护编码时兜底。
        Long admissionId = bill.getEncounterId();
        SettlementCodingVO coding = complianceAuditService.getCoding(s.getId());
        List<SettlementDiagnosisVO> codingDiags = coding.getDiagnoses();
        List<SettlementOperationVO> codingOpers = coding.getOperations();
        List<InsuranceUploadPayloadVO.Diag> diags = new ArrayList<>();
        if (!CollectionUtils.isEmpty(codingDiags)) {
            for (SettlementDiagnosisVO d : codingDiags) {
                InsuranceUploadPayloadVO.Diag row = new InsuranceUploadPayloadVO.Diag();
                row.setDiagType(d.getDiagType());
                row.setDiagCode(d.getYbCode());
                // 名称必须用医保目录名称：临床名称配医保码，医保端直接判「编码与名称不符」
                row.setDiagName(TextUtil.hasText(d.getYbName()) ? d.getYbName() : d.getIcdName());
                row.setAdmitCondition(d.getAdmitCondition());
                diags.add(row);
            }
        } else if (admissionId != null) {
            diags.addAll(drgSimMapper.selectDiagRows(admissionId));
        }
        if (!CollectionUtils.isEmpty(codingOpers)) {
            List<InsuranceUploadPayloadVO.Oper> opers = new ArrayList<>();
            for (SettlementOperationVO o : codingOpers) {
                InsuranceUploadPayloadVO.Oper row = new InsuranceUploadPayloadVO.Oper();
                row.setOperCode(o.getYbCode());
                row.setOperName(TextUtil.hasText(o.getYbName()) ? o.getYbName() : o.getOperName());
                row.setOperSeq(Objects.equals(1, o.getIsMain()) ? 1 : o.getSeqNo());
                row.setOperDate(o.getOperDate() == null ? null : o.getOperDate().toString());
                opers.add(row);
            }
            payload.setOpers(opers);
        } else if (admissionId != null) {
            payload.setOpers(drgSimMapper.selectOperRows(admissionId));
        }
        // 清单主诊断的贯标码：编码明细里的主诊断优先（已落库就用落库值，没落库按对照表现解析）
        String mainYbCode = loadMainDiagYbCode(s.getId());
        // 主诊断是医保端分组的入口（diag_type=1），缺了整单退：这里按「清单 → 病案首页 → 结算单」三级兜，
        // 三级都取不到就拦下，绝不报一份只有其他诊断的 4101。
        InsuranceUploadPayloadVO.Diag mainRow = diags.stream()
                .filter(d -> Objects.equals(1, d.getDiagType()))
                .findFirst().orElse(null);
        if (mainRow == null && admissionId != null) {
            SettlementDiagnosisVO caseMain = drgSimMapper.selectCaseDiagnoses(admissionId).stream()
                    .filter(d -> Objects.equals(1, d.getDiagType()))
                    .findFirst().orElse(null);
            if (caseMain != null && TextUtil.hasText(caseMain.getIcdCode())) {
                mainRow = new InsuranceUploadPayloadVO.Diag();
                mainRow.setDiagType(1);
                mainRow.setDiagCode(icdStdCodeResolver.resolveCode(
                        IcdCodeKindEnum.DIAGNOSIS.getCode(), caseMain.getIcdCode(), caseMain.getYbCode()));
                mainRow.setDiagName(TextUtil.hasText(caseMain.getYbName()) ? caseMain.getYbName() : caseMain.getIcdName());
                mainRow.setAdmitCondition(caseMain.getAdmitCondition() == null ? 1 : caseMain.getAdmitCondition());
            }
        }
        if (mainRow == null && TextUtil.hasText(s.getDiagnosisCode())) {
            mainRow = new InsuranceUploadPayloadVO.Diag();
            mainRow.setDiagType(1);
            mainRow.setDiagCode(mainYbCode);
            mainRow.setDiagName(TextUtil.hasText(s.getDiagnosisName()) ? s.getDiagnosisName() : s.getDiagnosis());
        }
        if (mainRow == null) {
            throw new BusinessException("该清单没有主要诊断，报盘会被医保端退回：请先在病案首页或清单编码里补主诊断");
        }
        diags.remove(mainRow);
        diags.add(0, mainRow);
        payload.setDiags(diags);
        // 报文头的主诊断码同步成贯标码：医保端校验头与明细一致，头是临床码会被判「主诊断不符」
        visit.setDiagnosisCode(mainRow.getDiagCode());
        // 上传前的口径闸门：4101 的编码位只认医保版贯标码
        assertAllCodesStd(diags, payload.getOpers());
        return toPrettyJson(payload);
    }

    /** 清单主诊断的医保贯标码（已落库就用落库值，没落库按对照表现解析，绝不回退成临床码） */
    private String loadMainDiagYbCode(Long settlementId) {
        List<BizSettlementDiagnosis> rows = bizSettlementDiagnosisMapper.selectList(
                new LambdaQueryWrapper<BizSettlementDiagnosis>()
                        .eq(BizSettlementDiagnosis::getSettlementId, settlementId));
        // 只认 diag_type=1：清单里只有其他诊断时，拿第一条冒充主诊断会让上报头挂着一条 CC，
        // 医保端按「主诊断与明细不符」退单，而且分组跟着错
        BizSettlementDiagnosis main = rows.stream()
                .filter(d -> Objects.equals(1, d.getDiagType()))
                .findFirst()
                .orElse(null);
        if (main == null) {
            return null;
        }
        return icdStdCodeResolver.resolveCode(
                IcdCodeKindEnum.DIAGNOSIS.getCode(), main.getIcdCode(), main.getYbCode());
    }

    /**
     * 上传前口径闸门：任一条诊断/手术没有贯标码就整单拦下
     *
     * <p>不拦的后果是报盘「成功」、医保端回「编码不存在」或分到低权重组，医院少收钱且查不出原因。
     */
    private void assertAllCodesStd(List<InsuranceUploadPayloadVO.Diag> diags,
                                   List<InsuranceUploadPayloadVO.Oper> opers) {
        List<String> unmapped = new ArrayList<>();
        for (InsuranceUploadPayloadVO.Diag d : diags) {
            if (!TextUtil.hasText(d.getDiagCode())) {
                unmapped.add("诊断「" + TextUtil.nullToEmpty(d.getDiagName()) + "」");
            }
        }
        if (opers != null) {
            for (InsuranceUploadPayloadVO.Oper o : opers) {
                if (!TextUtil.hasText(o.getOperCode())) {
                    unmapped.add("手术「" + TextUtil.nullToEmpty(o.getOperName()) + "」");
                }
            }
        }
        if (!unmapped.isEmpty()) {
            throw new BusinessException("医保上传被拦截：" + String.join("、", unmapped)
                    + " 未解析出医保版贯标码。请到「编码字典→医保对照」补一对多选定或改选贯标码后重试");
        }
    }

    // 内部：杂项

    private BizInsuranceReport newReport(BizInsuranceSettlement settlement, int reportType, String msgType,
                                         String tradeNo) {
        BizInsuranceReport report = new BizInsuranceReport();
        report.setSettlementId(settlement.getId());
        report.setSettlementNo(settlement.getSettlementNo());
        report.setReportType(reportType);
        report.setMsgType(msgType);
        report.setTradeNo(tradeNo);
        report.setStatus(InsuranceReportStatusEnum.INIT.getCode());
        report.setSendTime(LocalDateTime.now());
        report.setBillDate(LocalDate.now());
        return report;
    }

    private void applyReceipt(BizInsuranceReport report, InsuranceChannelService.Receipt receipt) {
        report.setStatus(receipt.isSuccess() ? InsuranceReportStatusEnum.SUCCESS.getCode() : InsuranceReportStatusEnum.FAIL.getCode());
        report.setReceiptNo(receipt.getReceiptNo());
        report.setReplyPayload(prettyReplyJson(receipt.getReplyPayload()));
        report.setErrMsg(TextUtil.cut(receipt.getErrMsg(), 500));
        report.setReplyTime(LocalDateTime.now());
        bizInsuranceReportMapper.updateById(report);
        if (receipt.isSuccess()) {
            applyInsurerDrgResult(report, receipt.getReplyPayload());
        }
    }

    /**
     * 回执里的 DRG 核定结果落库（source=2 医保端核定）。
     *
     * <p>这是「钱到底多少」的唯一权威口径：组码、权重、费率、系数、病组标准、基金应付都由医保端算，
     * 院内那套模拟只是预判。回执没带 DRG 段（如 2304 实时结算、或医保端未接分组）时静默跳过，不编造。
     */
    private void applyInsurerDrgResult(BizInsuranceReport report, String replyPayload) {
        if (!TextUtil.hasText(replyPayload) || report.getSettlementId() == null) {
            return;
        }
        com.fasterxml.jackson.databind.JsonNode node;
        try {
            node = objectMapper.readTree(replyPayload);
        } catch (Exception e) {
            log.warn("[医保回执] 解析失败，跳过 DRG 核定回写：{}", e.getMessage());
            return;
        }
        if (node == null || !TextUtil.hasText(node.path("drgCode").asText(""))) {
            return;
        }
        BizInsuranceSettlement settlement = this.getById(report.getSettlementId());
        if (settlement == null || settlement.getBillId() == null) {
            return;
        }
        MedpaySettleDTO.InsurerResult dto = new MedpaySettleDTO.InsurerResult();
        dto.setSettleBillId(settlement.getBillId());
        dto.setVersion(node.path("grouperVersion").asText(""));
        dto.setGroupCode(node.path("drgCode").asText(""));
        dto.setGroupName(node.path("drgName").asText(""));
        dto.setWeight(decimal(node, "weight"));
        dto.setRate(decimal(node, "rate"));
        dto.setCoefficient(decimal(node, "coefficient"));
        dto.setStandardAmount(decimal(node, "standardAmount"));
        dto.setPayAmount(decimal(node, "payAmount"));
        dto.setProfitAmount(decimal(node, "profitLoss"));
        dto.setGroupNote(node.path("groupNote").asText(""));
        dto.setSettleNote(node.path("settleNote").asText(""));
        try {
            medpaySettleService.saveInsurerResult(dto);
        } catch (Exception e) {
            // 回执已落库，核定结果回写失败不能把整笔上传判失败（否则重传会把清单链路搅乱）
            log.error("[医保回执] DRG 核定结果回写失败，清单号={}：{}", settlement.getSettlementNo(), e.getMessage(), e);
        }
    }

    private static BigDecimal decimal(com.fasterxml.jackson.databind.JsonNode node, String field) {
        com.fasterxml.jackson.databind.JsonNode v = node.get(field);
        return v == null || v.isNull() || !v.isNumber() ? null : v.decimalValue();
    }

    private BizInsuranceSettlement requireSettlement(Long settlementId) {
        BizInsuranceSettlement settlement = settlementId == null ? null : this.getById(settlementId);
        if (settlement == null) {
            throw new BusinessException("结算清单不存在");
        }
        return settlement;
    }

    private BizInsuranceSettlement findByBill(Long billId) {
        if (billId == null) {
            return null;
        }
        return this.getOne(new LambdaQueryWrapper<BizInsuranceSettlement>()
                .eq(BizInsuranceSettlement::getBillId, billId)
                .eq(BizInsuranceSettlement::getDelFlag, 0)
                .orderByDesc(BizInsuranceSettlement::getId), false);
    }

    private boolean isReported(BizInsuranceSettlement settlement) {
        InsuranceSettlementStatusEnum status = InsuranceSettlementStatusEnum.fromCode(settlement.getSettlementStatus());
        return status != null && status.uploaded();
    }

    private List<Integer> reportedStatuses() {
        return List.of(InsuranceSettlementStatusEnum.UPLOADED.getCode(), InsuranceSettlementStatusEnum.AUDITED.getCode());
    }

    private String latestInvoiceNo(Long billId) {
        List<BizInvoice> invoices = bizInvoiceMapper.selectList(new LambdaQueryWrapper<BizInvoice>()
                .eq(BizInvoice::getBillId, billId)
                .orderByDesc(BizInvoice::getId));
        return CollectionUtils.isEmpty(invoices) ? null : invoices.get(0).getInvoiceNo();
    }

    private MedicalRecordBriefVO latestMedicalRecord(Long patientId) {
        return emrFacadeService.findLatestMedicalRecordByPatient(patientId);
    }

    private Long firstDeptId(List<BizSettlementBillItem> items) {
        return CollectionUtils.isEmpty(items) ? null : items.get(0).getDeptId();
    }

    private String firstDeptName(List<BizSettlementBillItem> items) {
        return CollectionUtils.isEmpty(items) ? null : items.get(0).getDeptName();
    }

    private String visitTypeText(Integer visitType) {
        if (visitType == null) {
            return null;
        }
        return visitType == 1 ? "初诊" : visitType == 2 ? "复诊" : null;
    }

    private String itemTypeText(Integer itemType) {
        PaymentItemTypeEnum type = PaymentItemTypeEnum.fromCode(itemType);
        return type == null ? null : type.getDesc();
    }

    /**
     * 商户流水号（发给医保 channel 的对账流水）：HIS + 日期 + 4 位 Redis 自增序号。
     * <p><b>用 Redis 原子自增替代时间戳 + 随机数</b>：随机段必撞号，且对账流水要求全局唯一有序。
     */
    private String nextTradeNo() {
        String prefix = "HIS" + LocalDate.now().format(DateFormats.COMPACT_DATE);
        long seq = redisSequenceService.next("HIS");
        return prefix + String.format("%04d", seq);
    }

    private String toPrettyJson(Object value) {
        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(value);
        } catch (Exception e) {
            throw new BusinessException("报文序列化失败：" + e.getMessage());
        }
    }

    /**
     * 回执报文落库前美化：能解析成 JSON 就按缩进重排，解析失败（平台非 JSON 报文）原样保留。
     */
    private String prettyReplyJson(String raw) {
        if (!TextUtil.hasText(raw)) {
            return raw;
        }
        try {
            com.fasterxml.jackson.databind.JsonNode node = objectMapper.readTree(raw);
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(node);
        } catch (Exception e) {
            return raw;
        }
    }

    /**
     * 医保工作台统计（首屏四个数）。
     *
     * <p>「今日」按创建时间归集：清单是出账时生成的，报盘/审核是后续动作，
     * 按状态变更时间算会让同一张清单在两天的报表里各出现一次。
     */
    @Override
    public InsuranceStatsVO stats() {
        List<BizInsuranceSettlement> today = this.list(new LambdaQueryWrapper<BizInsuranceSettlement>()
                .ge(BizInsuranceSettlement::getCreateTime, TimeUtil.dayStart(LocalDate.now())));
        InsuranceStatsVO vo = new InsuranceStatsVO();
        vo.setTodayTotal(NumUtil.scale(sum(today, BizInsuranceSettlement::getTotalAmount), AMOUNT_SCALE));
        vo.setTodayInsurancePay(NumUtil.scale(sum(today, BizInsuranceSettlement::getInsurancePay), AMOUNT_SCALE));
        vo.setTodayCount(today.size());
        vo.setPendingCount(this.count(new LambdaQueryWrapper<BizInsuranceSettlement>()
                .eq(BizInsuranceSettlement::getSettlementStatus, InsuranceSettlementStatusEnum.PENDING.getCode())));
        vo.setSettledCount(this.count(new LambdaQueryWrapper<BizInsuranceSettlement>()
                .eq(BizInsuranceSettlement::getSettlementStatus, InsuranceSettlementStatusEnum.SETTLED.getCode())));
        return vo;
    }

    private <T> BigDecimal sum(List<T> list, Function<T, BigDecimal> getter) {
        return list.stream().map(getter).filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * 清单三个数 + 总费用的现算结果：total = pool + account + cash（仅在账单已付清时成立）
     */
    private record FundSplit(BigDecimal total, BigDecimal pool, BigDecimal account, BigDecimal cash) {
    }

    private RegistBriefVO findRegist(Long registId) {
        return registFacadeService.findRegist(registId);
    }

}
