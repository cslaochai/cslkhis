package com.his.charge.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.charge.dto.BillSettleUpsertDTO;
import com.his.charge.dto.InpatientSettlementUpsertDTO;
import com.his.charge.entity.BizAlert;
import com.his.charge.entity.BizFeeRecord;
import com.his.charge.entity.BizSettlementBill;
import com.his.charge.mapper.BizAlertMapper;
import com.his.charge.mapper.BizArrearsDisposalMapper;
import com.his.charge.mapper.BizPaymentTxnMapper;
import com.his.charge.service.FeeRecordService;
import com.his.charge.service.InpatientAccountService;
import com.his.charge.service.SettlementBillService;
import com.his.charge.support.ArrearsPolicySettings;
import com.his.charge.vo.*;
import com.his.common.enums.*;
import com.his.common.exception.BusinessException;
import com.his.common.util.DateFormats;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.spi.service.GreenChannelFacadeService;
import com.his.spi.service.InpatientFacadeService;
import com.his.spi.service.PatientFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.SysMessageService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.AdmissionBriefVO;
import com.his.spi.vo.EmployeeBriefVO;
import com.his.spi.vo.InpatientSummaryBriefVO;
import com.his.spi.vo.PatientBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 住院账务服务实现（P3，四层口径）。
 *
 * <p>本系统不设住院预交金：住院费用在 L1 记账行上累计，出院结算由 L2 出账单，
 * 应缴金额在收费台/床旁结算直接收款（L3 账单收款流水），未收齐的差额即欠费。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InpatientAccountServiceImpl extends ServiceImpl<BizAlertMapper, BizAlert> implements InpatientAccountService {
    /**
     * 金额统一两位小数（元）
     */
    private static final int SCALE = 2;
    /**
     * 欠费告警类型标识：预警记录的分类标签（该标签由多个模块各自写入自由文本，
     * 全仓没有任何码值→文案映射读它，它只作为去重查询的匹配键，故不建枚举）
     */
    private static final String ALERT_ARREARS = "ARREARS";
    private final BizPaymentTxnMapper bizPaymentTxnMapper;
    private final BizAlertMapper bizAlertMapper;
    private final RedisSequenceService redisSequenceService;
    private final PatientFacadeService patientFacadeService;
    private final InpatientFacadeService inpatientFacadeService;
    private final SystemFacadeService systemFacadeService;
    private final FeeRecordService feeRecordService;
    private final SettlementBillService settlementBillService;
    private final SysMessageService sysMessageService;
    private final ArrearsPolicySettings arrearsPolicySettings;
    private final GreenChannelFacadeService greenChannelFacadeService;
    /**
     * 只读核销合计（不注入 ArrearsDisposalService，否则与它读本服务成 Bean 环）
     */
    private final BizArrearsDisposalMapper bizArrearsDisposalMapper;

    /**
     * 结算结论：把"应缴、欠费"两段话说清。前端不许自己拼（拼出来就是第三套口径）。
     */
    private static String conclusion(BigDecimal payable, BigDecimal arrears) {
        if (arrears.signum() > 0) {
            return "应缴 " + payable.toPlainString() + " 元，结算后在收费台或床旁结算直接缴费，结清前不能办理出院";
        }
        return "应缴 " + payable.toPlainString() + " 元，无需缴费，可直接办理出院";
    }

    private static boolean outOfRange(String day, String beginDate, String endDate) {
        if (TextUtil.hasText(beginDate) && day.compareTo(beginDate) < 0) {
            return true;
        }
        return TextUtil.hasText(endDate) && day.compareTo(endDate) > 0;
    }

    private static String dayOf(LocalDateTime time) {
        return time == null ? null : time.toLocalDate().format(DateFormats.DATE);
    }

    // 日清单（L1 记账行按天汇总）

    @Override
    public DailyBillVO dailyBill(Long admissionId, String beginDate, String endDate) {
        AdmissionBriefVO admission = requireAdmission(admissionId);
        PatientBriefVO patient = patientFacadeService.findPatient(admission.getPatientId());
        List<BizFeeRecord> rows = feeRecordService.listNetByEncounter(
                EncounterTypeEnum.INPATIENT.getCode(), admission.getAdmissionId());

        // TreeMap：清单按天正序排。日清单表达的是"这次住院花了什么钱"，
        // 结算只是把账结掉，不该让清单在结算后变空（结算完查不到费用是最典型的一线投诉），
        // 所以这里读全部净额行、不按结算状态筛
        Map<String, List<DailyBillItemVO>> byDay = new TreeMap<>();
        BigDecimal total = BigDecimal.ZERO;
        int itemCount = 0;
        for (BizFeeRecord row : rows) {
            String day = dayOf(row.getBookTime());
            if (day == null || outOfRange(day, beginDate, endDate)) {
                continue;
            }
            DailyBillItemVO item = toItemVO(row);
            byDay.computeIfAbsent(day, k -> new ArrayList<>()).add(item);
            total = total.add(item.getAmount());
            itemCount++;
        }

        List<DailyBillDayVO> days = new ArrayList<>();
        for (Map.Entry<String, List<DailyBillItemVO>> e : byDay.entrySet()) {
            DailyBillDayVO dayVO = new DailyBillDayVO();
            dayVO.setDate(e.getKey());
            dayVO.setItems(e.getValue());
            dayVO.setDayTotal(NumUtil.scale(e.getValue().stream()
                    .map(DailyBillItemVO::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add), SCALE));
            days.add(dayVO);
        }

        DailyBillVO vo = new DailyBillVO();
        vo.setAdmissionId(admission.getAdmissionId());
        vo.setAdmissionNo(admission.getAdmissionNo());
        vo.setPatientName(patient != null ? patient.getPatientName() : null);
        vo.setBeginDate(days.isEmpty() ? null : days.get(0).getDate());
        vo.setEndDate(days.isEmpty() ? null : days.get(days.size() - 1).getDate());
        vo.setTotalAmount(NumUtil.scale(total, SCALE));
        vo.setItemCount(itemCount);
        vo.setDays(days);
        return vo;
    }

    // 出院结算（L2 出账单；应缴由收费台/床旁结算直接收款）

    @Override
    public InpatientSettlementPreviewVO preview(Long admissionId, Integer settleMode) {
        AdmissionBriefVO admission = requireAdmission(admissionId);
        PatientBriefVO patient = patientFacadeService.findPatient(admission.getPatientId());
        assertNotSettled(admission.getAdmissionId());

        BillPreviewVO draft = settlementBillService.previewSettlement(settleDraft(admission, settleMode));
        BigDecimal payable = NumUtil.scale(draft.getPayableAmount(), SCALE);
        // 出院账单刚生成时还没有任何收款，应缴即欠费
        BigDecimal arrears = payable;

        InpatientSettlementPreviewVO vo = new InpatientSettlementPreviewVO();
        vo.setAdmissionId(admission.getAdmissionId());
        vo.setPatientName(patient != null ? patient.getPatientName() : null);
        vo.setFeeCount(draft.getFeeCount());
        // 展示行就是草稿挑中的那批待结算记账行；钱一律以试算结果为准，这里不再自己加总一遍
        vo.setFeeRows(toItems(feeRecordService.listPending(
                EncounterTypeEnum.INPATIENT.getCode(), admission.getAdmissionId())));
        vo.setTotalAmount(NumUtil.scale(draft.getTotalAmount(), SCALE));
        vo.setDiscountAmount(NumUtil.scale(draft.getDiscountAmount(), SCALE));
        vo.setPoolAmount(NumUtil.scale(draft.getPoolAmount(), SCALE));
        vo.setAccountAmount(NumUtil.scale(draft.getAccountAmount(), SCALE));
        vo.setSelfAmount(NumUtil.scale(draft.getSelfAmount(), SCALE));
        vo.setPayableAmount(payable);
        vo.setArrearsAmount(arrears);
        vo.setSettleMode(draft.getSettlementMode());
        vo.setSettleModeText(draft.getSettlementModeText());
        vo.setInsuranceType(draft.getInsuranceType());
        vo.setWillArrears(arrears.signum() > 0);
        vo.setConclusionText(conclusion(payable, arrears));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public InpatientSettlementVO settle(InpatientSettlementUpsertDTO dto) {
        // 试算里已经做了"已结算不能再结"与"没有待结算费用"的校验，这里复用，不复制一份规则
        preview(dto.getAdmissionId(), dto.getSettleMode());
        // 出院结算的真实前置：首页主诊断 ICD 编码。医保上传、DRG/DIP 分组、结算清单都拿它当主键口径，
        // 没有编码的病例结了账也传不上去（窗口只能退单重来），所以在出账这一步硬拦，不放行到事后补。
        assertSummaryDiagnosisCoded(dto.getAdmissionId());
        AdmissionBriefVO admission = requireAdmission(dto.getAdmissionId());
        PatientBriefVO patient = patientFacadeService.findPatient(admission.getPatientId());

        BizSettlementBill bill = settlementBillService.settle(settleDraft(admission, dto.getSettleMode()));
        BizSettlementBill settled = settlementBillService.getById(bill.getId());
        BigDecimal payable = NumUtil.scale(NumUtil.orZero(settled.getPayableAmount()), SCALE);
        BigDecimal paid = NumUtil.scale(NumUtil.orZero(settled.getPaidAmount()), SCALE);
        BigDecimal arrears = NumUtil.scale(payable.subtract(paid).max(BigDecimal.ZERO), SCALE);
        if (arrears.signum() > 0) {
            writeArrearsAlert(admission, patient, payable, arrears);
        }

        log.info("住院结算：入院ID={} 账单={} 应收={} 统筹={} 应缴={} 已收={} 欠费={}",
                admission.getAdmissionId(), settled.getBillNo(), settled.getTotalAmount(),
                settled.getPoolAmount(), payable, paid, arrears);
        return toSettlementVO(settled, arrears);
    }

    /**
     * 出院结算的前置校验：病案首页存在且有主诊断 ICD 编码。
     *
     * <p>为什么卡在这里而不是卡出院：患者离院是护士站的事，人不能因为医生没写完病历走不了；
     * 但<b>钱和医保</b>必须等诊断编码齐了才能结 —— 医保上传、DRG/DIP 分组、结算清单都以主诊断编码为准，
     * 先结了再补编码，窗口就得退单重结。这是三甲 HIS 里真正会拦人的那一道。
     */
    private void assertSummaryDiagnosisCoded(Long admissionId) {
        InpatientSummaryBriefVO summary = inpatientFacadeService.findSummaryBrief(admissionId);
        if (summary == null) {
            throw new BusinessException("该患者病案首页尚未生成，不能办理出院结算");
        }
        if (!TextUtil.hasText(summary.getMainDiagnosisCode())) {
            throw new BusinessException("该患者病案首页主诊断尚未录入 ICD 编码，不能办理出院结算"
                    + "（医保上传与 DRG/DIP 分组都以主诊断编码为准）；请先在病案首页补齐主要诊断后再结算");
        }
    }

    @Override
    public InpatientSettlementVO settlementDetail(Long admissionId) {        BizSettlementBill bill = settlementBillService.latestDischargeBill(admissionId);
        if (bill == null) {
            return null;
        }
        BigDecimal arrears = NumUtil.scale(NumUtil.orZero(bill.getPayableAmount())
                .subtract(NumUtil.orZero(bill.getPaidAmount())).max(BigDecimal.ZERO), SCALE);
        return toSettlementVO(bill, arrears);
    }

    // 账务概览（欠费提示）

    @Override
    public ArrearsView arrearsView(Long admissionId) {
        Integer inpatient = EncounterTypeEnum.INPATIENT.getCode();
        BigDecimal total = NumUtil.scale(feeRecordService.sumNetAmount(inpatient, admissionId), SCALE);
        // 已收 = 在账单上直接收的钱（收正退负净额）：本系统不设住院预交金，没有院前预存
        BigDecimal collected = NumUtil.scale(NumUtil.orZero(
                bizPaymentTxnMapper.sumDirectChargedByEncounter(inpatient, admissionId)), SCALE);
        // 599 起已核销（挂账/救助基金/院内减免审批通过并落账的钱）从欠费里扣：
        // 核销不是收款，所以不进 biz_payment_txn、不动日结班结，只在本算式里减一项
        BigDecimal writeOff = NumUtil.scale(NumUtil.orZero(
                bizArrearsDisposalMapper.sumWriteOffByAdmission(admissionId)), SCALE);
        BigDecimal arrears = total.subtract(collected).subtract(writeOff).max(BigDecimal.ZERO);
        return new ArrearsView(total, collected, writeOff, NumUtil.scale(arrears, SCALE));
    }

    @Override
    public InpatientAccountSummaryVO summary(Long admissionId) {
        AdmissionBriefVO admission = requireAdmission(admissionId);
        PatientBriefVO patient = patientFacadeService.findPatient(admission.getPatientId());

        ArrearsView state = arrearsView(admission.getAdmissionId());
        BigDecimal total = state.chargedNet();
        BigDecimal arrearsAmount = state.arrearsAmount();
        boolean arrears = arrearsAmount.signum() > 0;

        BizSettlementBill discharge = settlementBillService.latestDischargeBill(admission.getAdmissionId());
        Integer settleStatus = discharge == null ? null
                : (NumUtil.orZero(discharge.getPayableAmount()).subtract(NumUtil.orZero(discharge.getPaidAmount())).signum() > 0
                ? InpatientSettleStatusEnum.ARREARS.getCode() : InpatientSettleStatusEnum.CLEARED.getCode());

        InpatientAccountSummaryVO vo = new InpatientAccountSummaryVO();
        vo.setAdmissionId(admission.getAdmissionId());
        vo.setAdmissionNo(admission.getAdmissionNo());
        vo.setPatientName(patient != null ? patient.getPatientName() : null);
        vo.setTotalAmount(total);
        vo.setArrears(arrears);
        vo.setArrearsAmount(arrearsAmount);
        vo.setSettled(discharge != null);
        vo.setSettlementNo(discharge != null ? discharge.getBillNo() : null);
        vo.setSettleStatusText(InpatientSettleStatusEnum.getLabel(settleStatus));
        // 598 起绿色通道（胸痛/卒中/创伤）不停费也不催缴：时间窗内等家属缴费会耽误救治
        String greenChannel = arrearsPolicySettings.greenChannelExempt()
                ? greenChannelFacadeService.greenChannelOf(admission.getAdmissionId()) : null;
        boolean greenChannelPatient = TextUtil.hasText(greenChannel);
        // 585 起提醒按参数设置的预警线发：未达线这里只如实提示金额，不写告警、不催缴
        BigDecimal warnLine = arrearsPolicySettings.warnLine();
        String hint;
        if (!arrears) {
            hint = null;
        } else if (greenChannelPatient) {
            hint = "住院费用已发生 " + total.toPlainString() + " 元，欠费 " + arrearsAmount.toPlainString()
                    + " 元（" + greenChannel + "绿色通道患者，按院方规定不停费、不催缴，出院结算时一并结清）";
        } else if (arrearsAmount.compareTo(warnLine) < 0) {
            hint = "住院费用已发生 " + total.toPlainString() + " 元，已收 " + state.collected().toPlainString()
                    + " 元，欠费 " + arrearsAmount.toPlainString()
                    + " 元（未达预警线 " + warnLine.toPlainString() + " 元，仅提示不催缴）";
        } else {
            hint = "住院费用已发生 " + total.toPlainString() + " 元，已收 " + state.collected().toPlainString()
                    + " 元" + (state.writeOff().signum() > 0
                    ? "，已核销 " + state.writeOff().toPlainString() + " 元" : "")
                    + "，欠费 " + arrearsAmount.toPlainString() + " 元（仅提示，不阻断诊疗，急救优先）";
        }
        vo.setHintText(hint);

        // 欠费留痕：同一个入院一天只记一条，避免每次打开页面刷一串告警；绿色通道不发催缴
        vo.setAlertWritten(arrears && !greenChannelPatient
                && writeArrearsAlertDaily(admission, patient, total, arrearsAmount));
        return vo;
    }

    /**
     * 出院结算的 L2 入参：该就诊下全部待结算记账行、账单类型固定为出院结算。
     *
     * <p>试算与出账共用它，两边算出的应缴必然是同一个数（同一份草稿）。
     * 医保类型不在这里传：由 L2 按患者参保号推，两处各判一次就会漂。
     */
    private BillSettleUpsertDTO settleDraft(AdmissionBriefVO admission, Integer settleMode) {
        BillSettleUpsertDTO dto = new BillSettleUpsertDTO();
        dto.setEncounterType(EncounterTypeEnum.INPATIENT.getCode());
        dto.setEncounterId(admission.getAdmissionId());
        dto.setBillType(BillTypeEnum.DISCHARGE.getCode());
        dto.setSettlementMode(settleMode);
        dto.setRemark("出院结算");
        return dto;
    }

    /**
     * 已结算过的住院不许再结一次（要重结先作废原账单）：否则同一笔钱能结算两遍。
     */
    private void assertNotSettled(Long admissionId) {
        BizSettlementBill exist = settlementBillService.latestDischargeBill(admissionId);
        if (exist == null) {
            return;
        }
        // 上一步走完「退费重结」：原结算单已作废或已全额退回，这时重新结算不是重复结算，
        // 正是病区调整计费后要走的第二次出院结算；仍挂着的未作废结算单才拦
        Integer status = exist.getBillStatus();
        if (BillStatusEnum.VOIDED.getCode().equals(status) || BillStatusEnum.REFUNDED.getCode().equals(status)) {
            return;
        }
        throw new BusinessException("该住院已办理出院结算（账单号 " + exist.getBillNo()
                + "），如需重新结算请先作废原账单");
    }

    private AdmissionBriefVO requireAdmission(Long admissionId) {
        // C-非 web 入参：私有兜底被多个入口与内部流程共用（含 dto.getAdmissionId() 派生值），Bean Validation 不覆盖，保留
        if (admissionId == null) {
            throw new BusinessException("入院ID不能为空");
        }
        AdmissionBriefVO admission = inpatientFacadeService.findAdmission(admissionId);
        if (admission == null) {
            throw new BusinessException("入院记录不存在");
        }
        return admission;
    }

    /**
     * 欠费告警（结算产生欠费时写，每次结算最多一条）
     */
    private void writeArrearsAlert(AdmissionBriefVO admission, PatientBriefVO patient,
                                   BigDecimal payable, BigDecimal arrears) {
        BizAlert alert = new BizAlert();
        alert.setAlertNo(nextAlertNo());
        alert.setAlertType(ALERT_ARREARS);
        alert.setAlertContent("住院结算欠费：" + (patient != null ? patient.getPatientName() : "患者")
                + "（住院号 " + admission.getAdmissionNo() + "）应缴 " + payable.toPlainString()
                + " 元，欠费 " + arrears.toPlainString() + " 元");
        alert.setAlertStatus(0);
        alert.setNotifyUserId(admission.getAdmitDoctorId());
        alert.setNotifyTime(TimeUtil.nowSeconds());
        alert.setRemark("admissionId=" + admission.getAdmissionId());
        bizAlertMapper.insert(alert);
        notifyArrears(admission, patient, "出院结算", payable, arrears);
    }

    /**
     * 欠费告警（每日一条：医生站/护士站每次打开都会查概览，不去重会刷屏）
     *
     * <p>585 起按参数设置的预警线过滤：712 名在院患者里 710 人都有欠费（记账先于收款，住一天就欠一天），
     * 不分金额一律发站内信等于每天给全体主管医生刷一遍，真正的欠费大额反被淹没。
     * 未达预警线只在本页提示（summary 的 hintText），不发告警不催缴。
     */
    private boolean writeArrearsAlertDaily(AdmissionBriefVO admission, PatientBriefVO patient,
                                           BigDecimal total, BigDecimal arrears) {
        BigDecimal warnLine = arrearsPolicySettings.warnLine();
        if (arrears.compareTo(warnLine) < 0) {
            return false;
        }
        LocalDateTime since = LocalDateTime.of(LocalDate.now(), LocalTime.MIN);
        long exists = bizAlertMapper.countRecent(ALERT_ARREARS, "admissionId=" + admission.getAdmissionId(), since);
        if (exists > 0) {
            return false;
        }
        BizAlert alert = new BizAlert();
        alert.setAlertNo(nextAlertNo());
        alert.setAlertType(ALERT_ARREARS);
        alert.setAlertContent("住院欠费提醒：" + (patient != null ? patient.getPatientName() : "患者")
                + "（住院号 " + admission.getAdmissionNo() + "）已发生费用 " + total.toPlainString()
                + " 元，欠费 " + arrears.toPlainString() + " 元（仅提示，不阻断诊疗）");
        alert.setAlertStatus(0);
        alert.setNotifyUserId(admission.getAdmitDoctorId());
        alert.setNotifyTime(TimeUtil.nowSeconds());
        alert.setRemark("admissionId=" + admission.getAdmissionId());
        bizAlertMapper.insert(alert);
        notifyArrears(admission, patient, "在院欠费预警", total, arrears);
        return true;
    }

    /**
     * arrears 发送方：欠费告警落库后 → 站内信同步通知主管医生（admission.admit_doctor_id）。
     *
     * <p>跟着预警记录的去重节奏走：调用点保证「结算欠费每次结算最多一条、
     * 在院预警每日最多一条」，站内信不再单独去重，避免两套节奏对不齐。
     * 通知型（handle_status=null）：欠费不阻断诊疗（本类铁律），医生知晓即可。
     * 发送失败只记日志，不影响结算/预警主流程。
     */
    private void notifyArrears(AdmissionBriefVO admission, PatientBriefVO patient, String scene,
                               BigDecimal totalAmount, BigDecimal arrears) {
        Long doctorId = admission.getAdmitDoctorId();
        if (doctorId == null) {
            return;
        }
        try {
            EmployeeBriefVO doctor = systemFacadeService.findEmployee(doctorId);
            String doctorName = doctor != null && TextUtil.hasText(doctor.getEmpName())
                    ? doctor.getEmpName() : "站内用户";
            String patientName = patient != null && TextUtil.hasText(patient.getPatientName())
                    ? patient.getPatientName() : "患者";
            String content = String.format(
                    "患者 %s（住院号 %s）%s欠费 %s 元：应付 %s 元。欠费仅提示、不阻断诊疗，请关注催缴或在出院结算后办理缴费。",
                    patientName, admission.getAdmissionNo(), scene,
                    arrears.toPlainString(), totalAmount.toPlainString());
            ArrearsNoticePayloadVO payloadVO = new ArrearsNoticePayloadVO();
            payloadVO.setPatientName(patientName);
            payloadVO.setAdmissionNo(admission.getAdmissionNo());
            // 金额用字符串形态：站内信要落库留档，也可能被第三方推送转发，
            // 数字形态会在下游 JSON 解析里被重新解释成浮点，欠多少钱会变形
            payloadVO.setArrears(arrears.toPlainString());
            payloadVO.setScene(scene);
            String payload = cn.hutool.json.JSONUtil.toJsonStr(payloadVO);
            sysMessageService.sendSystemMessage(doctorId, doctorName,
                    "欠费提醒：" + patientName, content,
                    BizTypeEnum.ARREARS.getType(), admission.getAdmissionId(), "warning", payload, null);
        } catch (Exception ex) {
            log.warn("[欠费提醒] 站内信发送失败 admissionNo={} admitDoctorId={}",
                    admission.getAdmissionNo(), doctorId, ex);
        }
    }

    /**
     * 欠费告警号：BJ + 日期 + 4 位 Redis 自增序号。
     * <p><b>走 Redis 原子自增</b>：不依赖库里行数，删告警记录也不会撞唯一键。
     */
    private String nextAlertNo() {
        String prefix = "BJ" + LocalDate.now().format(DateFormats.COMPACT_DATE);
        long seq = redisSequenceService.next("ALERT");
        return prefix + String.format("%04d", seq);
    }

    private List<DailyBillItemVO> toItems(List<BizFeeRecord> rows) {
        List<DailyBillItemVO> items = new ArrayList<>();
        for (BizFeeRecord row : rows) {
            items.add(toItemVO(row));
        }
        return items;
    }

    private DailyBillItemVO toItemVO(BizFeeRecord row) {
        DailyBillItemVO item = new DailyBillItemVO();
        item.setFeeNo(row.getFeeNo());
        item.setItemType(row.getItemType());
        item.setItemTypeName(PaymentItemTypeEnum.getLabel(row.getItemType()));
        item.setItemCode(row.getItemCode());
        item.setItemName(row.getItemName());
        item.setSpecification(row.getSpecification());
        item.setUnit(row.getUnit());
        item.setQuantity(row.getQuantity());
        item.setPrice(row.getPrice());
        // 记账行金额本身就是净额：红冲另写一行负数、不改原行，所以这里不做任何减法
        item.setAmount(NumUtil.scale(row.getAmount(), SCALE));
        item.setOccurTime(row.getBookTime() == null ? null : row.getBookTime().format(DateFormats.DATETIME));
        item.setSourceNo(row.getSourceNo());
        return item;
    }

    /**
     * L2 出院账单 → 结算单出参：没有"结算单表"，每个数都能指回账单列或收款流水。
     */
    private InpatientSettlementVO toSettlementVO(BizSettlementBill bill, BigDecimal arrears) {
        InpatientSettlementVO vo = new InpatientSettlementVO();
        vo.setId(bill.getId());
        vo.setSettlementNo(bill.getBillNo());
        vo.setAdmissionId(bill.getEncounterId());
        vo.setPatientId(bill.getPatientId());
        vo.setPatientNo(bill.getPatientNo());
        vo.setPatientName(bill.getPatientName());
        vo.setFeeCount(bill.getFeeCount());
        vo.setTotalAmount(NumUtil.scale(NumUtil.orZero(bill.getTotalAmount()), SCALE));
        vo.setDiscountAmount(NumUtil.scale(NumUtil.orZero(bill.getDiscountAmount()), SCALE));
        vo.setPoolAmount(NumUtil.scale(NumUtil.orZero(bill.getPoolAmount()), SCALE));
        vo.setAccountAmount(NumUtil.scale(NumUtil.orZero(bill.getAccountAmount()), SCALE));
        vo.setSelfAmount(NumUtil.scale(NumUtil.orZero(bill.getSelfAmount()), SCALE));
        vo.setPayableAmount(NumUtil.scale(NumUtil.orZero(bill.getPayableAmount()), SCALE));
        vo.setPaidAmount(NumUtil.scale(NumUtil.orZero(bill.getPaidAmount()), SCALE));
        vo.setArrearsAmount(NumUtil.scale(arrears, SCALE));
        vo.setSettleStatus(arrears.signum() > 0 ? InpatientSettleStatusEnum.ARREARS.getCode() : InpatientSettleStatusEnum.CLEARED.getCode());
        vo.setSettleStatusText(InpatientSettleStatusEnum.getLabel(vo.getSettleStatus()));
        vo.setSettleMode(bill.getSettlementMode());
        vo.setSettleModeText(SettlementModeEnum.getLabel(bill.getSettlementMode()));
        vo.setInsuranceType(bill.getInsuranceType());
        vo.setSettleTime(bill.getBillTime());
        vo.setSettleBy(bill.getBillById());
        vo.setSettleByName(bill.getBillByName());
        vo.setRemark(bill.getRemark());
        return vo;
    }
}