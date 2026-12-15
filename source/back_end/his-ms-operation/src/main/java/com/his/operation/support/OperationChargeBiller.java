package com.his.operation.support;

import com.his.spi.dto.FeeBookDTO;
import com.his.common.enums.FeeCatalogTypeEnum;
import com.his.spi.vo.FeeRecordVO;
import com.his.common.enums.EncounterTypeEnum;
import com.his.common.enums.FeeSourceTypeEnum;
import com.his.common.enums.PaymentItemTypeEnum;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.operation.entity.BizAnesthesiaPacu;
import com.his.operation.entity.BizAnesthesiaRecord;
import com.his.operation.entity.BizOperationApply;
import com.his.operation.entity.BizOperationChargeItem;
import com.his.common.enums.AirwayDeviceEnum;
import com.his.common.enums.AnesthesiaChargeStatusEnum;
import com.his.common.enums.ChargeSourceEnum;
import com.his.common.enums.OperationAnesthesiaMethodEnum;
import com.his.operation.mapper.BizOperationApplyMapper;
import com.his.operation.mapper.BizOperationChargeItemMapper;
import com.his.operation.vo.OperationChargeSummaryVO;
import com.his.operation.vo.TreatmentItemPriceVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * 手术麻醉计费：把"麻醉/复苏做了什么"翻译成"这几项该收多少钱"，并把每一项的落地结果留痕。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperationChargeBiller {

    private static final int AMOUNT_SCALE = 2;

    private static final String ITEM_MONITOR = "AN006";
    private static final String ITEM_INTUBATION = "AN007";
    private static final String ITEM_PACU = "AN008";

    /** 手术费按级别兜底的项目前缀：价表里 OP_L1~OP_L4，对应一级~四级手术。 */
    private static final String SURGERY_FEE_PREFIX = "OP_L";

    /** 记账行上的项目类型：麻醉类项目一直按 7-治疗落库（历史数据口径，不改）。 */
    private static final int PATIENT_ITEM_TYPE_TREATMENT = 7;

    private final BizOperationChargeItemMapper bizOperationChargeItemMapper;

    private final BizOperationApplyMapper bizOperationApplyMapper;

    private final OperationChargeInvoker operationChargeInvoker;

    /**
     * 按麻醉记录单计费（麻醉费 + 麻醉监护 + 气管插管）。
     */
    @Transactional(rollbackFor = Exception.class)
    public OperationChargeSummaryVO billRecord(BizAnesthesiaRecord record, String patientNo) {
        OperationChargeSummaryVO summary = new OperationChargeSummaryVO();
        if (record == null || record.getId() == null) {
            summary.getMessages().add("麻醉记录单不存在，无法计费");
            return summary;
        }

        String basis = "麻醉记录 " + record.getRecordNo();
        // 科室归属在记录单这一层解析一次：三条费用行同属一张申请单，不逐项回查
        BizOperationApply apply = loadApply(record.getApplyId());

        // ① 麻醉费：方式 → 项目。方式没登记就不能收费（不知道做的是什么麻醉）
        OperationAnesthesiaMethodEnum method = OperationAnesthesiaMethodEnum.fromCode(record.getAnesthesiaType());
        if (method == null) {
            fail(summary, record, null, "未登记麻醉方式，无法确定麻醉费项目", basis, record.getRecordNo());
        } else {
            billOne(summary, record.getAdmissionId(), record.getPatientId(), patientNo, record.getPatientName(),
                    apply, record.getApplyId(), record.getApplyNo(),
                    ChargeSourceEnum.RECORD.getCode(), record.getId(), record.getRecordNo(),
                    method.getChargeItemCode(), BigDecimal.ONE, basis + " 麻醉费");
        }

        // ② 麻醉监护（按小时）
        Long minutes = TimeUtil.elapsedMinutes(record.getAnesthesiaStartTime(), record.getAnesthesiaEndTime());
        if (minutes == null) {
            minutes = TimeUtil.elapsedMinutes(record.getOperationStartTime(), record.getOperationEndTime());
        }
        if (minutes == null) {
            fail(summary, record, ITEM_MONITOR, "无麻醉/手术起止时间，算不出监护时长", basis, record.getRecordNo());
        } else {
            billOne(summary, record.getAdmissionId(), record.getPatientId(), patientNo, record.getPatientName(),
                    apply, record.getApplyId(), record.getApplyNo(),
                    ChargeSourceEnum.RECORD.getCode(), record.getId(), record.getRecordNo(),
                    ITEM_MONITOR, AnesthesiaCalcs.billHours(minutes),
                    basis + " 麻醉监护 " + AnesthesiaCalcs.durationText(minutes));
        }

        // ③ 气管插管（只有 flag 明确是插管才收；不确定（null）不收也不报错）
        if (Integer.valueOf(AirwayDeviceEnum.ENDOTRACHEAL_TUBE.getCode()).equals(record.getAirwayDevice())) {
            billOne(summary, record.getAdmissionId(), record.getPatientId(), patientNo, record.getPatientName(),
                    apply, record.getApplyId(), record.getApplyNo(),
                    ChargeSourceEnum.RECORD.getCode(), record.getId(), record.getRecordNo(),
                    ITEM_INTUBATION, BigDecimal.ONE, basis + " 气管插管");
        }
        return summary;
    }

    /**
     * 按 PACU 停留计费（麻醉后监测治疗，按小时）。
     */
    @Transactional(rollbackFor = Exception.class)
    public OperationChargeSummaryVO billPacu(BizAnesthesiaPacu pacu) {
        OperationChargeSummaryVO summary = new OperationChargeSummaryVO();
        if (pacu == null || pacu.getId() == null) {
            summary.getMessages().add("PACU 记录不存在，无法计费");
            return summary;
        }
        Long minutes = TimeUtil.elapsedMinutes(pacu.getEnterTime(), pacu.getLeaveTime());
        if (minutes == null) {
            failPacu(summary, pacu, "PACU 尚未登记入室/出室时间，算不出复苏时长");
            return summary;
        }
        billOne(summary, pacu.getAdmissionId(), pacu.getPatientId(), null, pacu.getPatientName(),
                loadApply(pacu.getApplyId()), pacu.getApplyId(), null,
                ChargeSourceEnum.PACU.getCode(), pacu.getId(), pacu.getPacuNo(),
                ITEM_PACU, AnesthesiaCalcs.billHours(minutes),
                "PACU 复苏 " + pacu.getPacuNo() + " " + AnesthesiaCalcs.durationText(minutes));
        return summary;
    }

    /**
     * 按手术单计费（手术费本身，不含麻醉）。
     *
     * <p>取价顺序：实际术式编码 → 计划术式编码 → 按手术级别兜底（OP_L1~OP_L4）。
     * 前两级是「术式 ↔ 收费项目」对照建好后自动生效的路径，价表里 item_code 直接就是术式码；
     * 对照还没建（本系统现状）时退到级别价，保证手术费不落空，也保证将来换口径不用改这段代码。
     *
     * <p>幂等锚点 = 手术申请单：同一张单只收一次手术费，术式后期改动（补录实际术式）不会重复记账。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public OperationChargeSummaryVO billSurgery(BizOperationApply apply) {
        OperationChargeSummaryVO summary = new OperationChargeSummaryVO();
        if (apply == null || apply.getId() == null) {
            summary.getMessages().add("手术申请单不存在，无法计费");
            return summary;
        }
        if (apply.getAdmissionId() == null || apply.getPatientId() == null) {
            summary.getMessages().add("手术单 " + apply.getApplyNo() + " 缺入院/患者快照，本次不计费");
            return summary;
        }
        summary.setTotalItems(summary.getTotalItems() + 1);

        // ① 术式对照优先：能命中价表就按项目收，命不中说明对照表没建
        String itemCode = null;
        TreatmentItemPriceVO price = null;
        for (String candidate : new String[]{apply.getActualOperationCode(), apply.getPlannedOperationCode()}) {
            if (!TextUtil.hasText(candidate)) {
                continue;
            }
            price = bizOperationChargeItemMapper.selectTreatmentItem(candidate);
            if (price != null) {
                itemCode = candidate;
                break;
            }
        }
        // ② 级别兜底
        if (price == null) {
            Integer level = apply.getOperationLevel();
            if (level == null || level < 1 || level > 4) {
                failSurgery(summary, apply, "未登记手术级别，且术式未对照价目，取不到手术费单价（本次不计费）");
                return summary;
            }
            itemCode = SURGERY_FEE_PREFIX + level;
            price = bizOperationChargeItemMapper.selectTreatmentItem(itemCode);
        }
        if (price == null) {
            failSurgery(summary, apply, "价目表缺少手术费项目 " + itemCode + "（未取到单价，本次不计费）");
            return summary;
        }
        BigDecimal unitPrice = NumUtil.orZero(price.getPrice());
        if (unitPrice.signum() <= 0) {
            failSurgery(summary, apply, "手术费项目 " + itemCode + " 单价为 " + unitPrice + "，按'金额不明即不计费'不落账");
            return summary;
        }

        // 台账与费用行是两套码值，别混：台账的 source_type 是「这张单从哪来」（1 麻醉记录 / 2 PACU / 3 手术），
        // 费用行的 source_type 是「这笔钱打哪来」（FeeSourceTypeEnum，9 = 手术）。
        BizOperationChargeItem row = upsert(apply.getAdmissionId(), apply.getPatientId(), null, apply.getPatientName(),
                apply.getId(), apply.getApplyNo(), ChargeSourceEnum.OPERATION.getCode(),
                apply.getId(), apply.getApplyNo(), itemCode, PaymentItemTypeEnum.SURGERY.getCode());
        if (row == null) {
            // 同一张手术单只收一次：重复点完成 / 事后补录都走这条幂等
            summary.getMessages().add("手术费（" + itemCode + "）此前已计费，本次跳过");
            return summary;
        }

        BigDecimal amount = unitPrice.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        row.setItemName(price.getItemName());
        row.setSpec(null);
        row.setUnit("次");
        row.setQuantity(BigDecimal.ONE);
        row.setPrice(unitPrice);
        row.setAmount(amount);
        row.setRemark("手术费（术式 " + TextUtil.nullToEmpty(apply.getPlannedOperationName())
                + "，级别 " + apply.getOperationLevel() + "，项目 " + itemCode + "）");

        FeeBookDTO fee = new FeeBookDTO();
        fee.setPatientId(apply.getPatientId());
        fee.setPatientNo(null);
        fee.setPatientName(apply.getPatientName());
        fee.setEncounterType(EncounterTypeEnum.INPATIENT.getCode());
        fee.setEncounterId(apply.getAdmissionId());
        fee.setEncounterNo(apply.getAdmissionNo());
        // 手术费记开单（申请）科室：收入算给做手术的外科，麻醉费另记麻醉科，两条线不混
        fee.setDeptId(apply.getApplyDeptId());
        fee.setDeptName(apply.getApplyDeptName());
        fee.setDoctorId(apply.getSurgeonId());
        fee.setDoctorName(apply.getSurgeonName());
        fee.setItemType(PaymentItemTypeEnum.SURGERY.getCode());
        fee.setItemCode(itemCode);
        fee.setItemName(price.getItemName());
        fee.setUnit("次");
        fee.setPrice(unitPrice);
        fee.setQuantity(BigDecimal.ONE);
        fee.setSourceType(FeeSourceTypeEnum.OPERATION.getCode());
        fee.setSourceId(apply.getId());
        fee.setSourceNo(apply.getApplyNo());
        fee.setCatalogType(FeeCatalogTypeEnum.byItemType(fee.getItemType()));
        fee.setRemark(row.getRemark());

        if (!bookRow(summary, row, fee)) {
            return summary;
        }
        summary.getMessages().add(String.format("手术费「%s」= %s 元 → %s",
                price.getItemName(), amount.stripTrailingZeros().toPlainString(), summary.getFeeNo()));
        return summary;
    }

    private void billOne(OperationChargeSummaryVO summary, Long admissionId, Long patientId, String patientNo,
                         String patientName, BizOperationApply apply, Long applyId, String applyNo,
                         int sourceType, Long sourceId, String sourceNo,
                         String itemCode, BigDecimal quantity, String remark) {
        summary.setTotalItems(summary.getTotalItems() + 1);

        BizOperationChargeItem row = upsert(admissionId, patientId, patientNo, patientName,
                applyId, applyNo, sourceType, sourceId, sourceNo, itemCode, PATIENT_ITEM_TYPE_TREATMENT);
        if (row == null) {
            // 已经成功计过费的同一项 → 幂等跳过，不再向收费明细里钉第二笔
            summary.getMessages().add(itemCode + " 此前已计费，本次跳过（同一来源同一项目只收一次）");
            return;
        }

        TreatmentItemPriceVO price = bizOperationChargeItemMapper.selectTreatmentItem(itemCode);
        if (price == null) {
            markFail(summary, row, "价目表中不存在可用项目 " + itemCode + "（未取到单价，不计费）", itemCode);
            return;
        }
        BigDecimal unitPrice = price.getPrice() == null ? BigDecimal.ZERO : price.getPrice();
        if (unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            markFail(summary, row, "项目 " + itemCode + " 单价为 " + unitPrice + "，按'金额不明即不计费'不落账", itemCode);
            return;
        }

        BigDecimal amount = unitPrice.multiply(quantity).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        row.setItemName(price.getItemName());
        row.setSpec(null);
        row.setUnit("次");
        row.setQuantity(quantity);
        row.setPrice(unitPrice);
        row.setAmount(amount);
        row.setRemark(remark);

        if (admissionId == null) {
            markFail(summary, row, "缺少入院ID，这笔费用无法归属这次住院，本次不计费", itemCode);
            return;
        }
        // 没有手术锚点的麻醉费用 = 一笔说不清来源的账，宁可先不记
        if (!TextUtil.hasText(applyNo) && applyId == null) {
            markFail(summary, row, "缺少手术申请单，本次不计费", itemCode);
            return;
        }
        if (patientId == null || !TextUtil.hasText(patientName)) {
            markFail(summary, row, "缺少患者快照，这笔费用落不到人，本次不计费", itemCode);
            return;
        }

        // 一个计费项目 = 一条记账行，落库即「1-待结算」，等出院结算时被锁进账单
        FeeBookDTO fee = new FeeBookDTO();
        fee.setPatientId(patientId);
        fee.setPatientNo(patientNo);
        fee.setPatientName(patientName);
        fee.setEncounterType(EncounterTypeEnum.INPATIENT.getCode());
        fee.setEncounterId(admissionId);
        // 科室取手术申请单的开单科室快照 —— 与住院医嘱费用同口径（费用行上的科室 = 这笔钱算谁的）。
        // 漏了这一句，麻醉类费用全部落成无科室，驾驶舱「近 30 日收入 TOP 科室」里就会被一个
        // 金额最大的「未分配科室」顶到第一名，把真实外科科室全挤下去。
        fee.setDeptId(apply == null ? null : apply.getApplyDeptId());
        fee.setDeptName(apply == null ? null : apply.getApplyDeptName());
        fee.setItemType(PaymentItemTypeEnum.TREATMENT.getCode());
        fee.setItemCode(itemCode);
        fee.setItemName(row.getItemName());
        fee.setSpecification(row.getSpec());
        fee.setUnit(row.getUnit());
        fee.setPrice(row.getPrice());
        fee.setQuantity(quantity);
        fee.setSourceType(FeeSourceTypeEnum.OPERATION.getCode());
        fee.setSourceId(row.getId());
        fee.setSourceNo(TextUtil.hasText(applyNo) ? applyNo : ("APPLY-" + applyId));
        fee.setCatalogType(FeeCatalogTypeEnum.byItemType(fee.getItemType()));
        fee.setRemark(TextUtil.hasText(remark) ? remark
                : ("手术麻醉记账（项目 " + itemCode + "，手术申请 " + fee.getSourceNo() + "）"));

        if (!bookRow(summary, row, fee)) {
            return;
        }
        summary.getMessages().add(String.format("%s「%s」× %s = %s 元 → %s",
                itemCode, row.getItemName(), quantity.stripTrailingZeros().toPlainString(),
                amount.stripTrailingZeros().toPlainString(), summary.getFeeNo()));
    }

    /**
     * 记账落库 + 回写记账行（幂等状态、费用行指针、汇总）。
     *
     * <p>失败不抛异常：一条费用记不上，不能把同一次操作里已记成功的其他费用一起回滚，
     * 更不能让"手术完成/麻醉提交"这种临床动作因为钱算不清而失败。
     *
     * @return {@code true} 表示记账成功
     */
    private boolean bookRow(OperationChargeSummaryVO summary, BizOperationChargeItem row, FeeBookDTO fee) {
        FeeRecordVO booked;
        try {
            booked = operationChargeInvoker.book(fee);
        } catch (Exception e) {
            markFail(summary, row, "记账异常：" + e.getMessage(), fee.getItemCode());
            return false;
        }

        row.setChargeStatus(AnesthesiaChargeStatusEnum.DONE.getCode());
        // fee_record_id / fee_no：L1 记账行的指针（sql/141 之前是 charge_id + charge_detail_id 两列同值）；
        // 补计/红冲要按它找回那一行，不留旧行号的悬空值。
        row.setFeeRecordId(booked.getId());
        row.setFeeNo(booked.getFeeNo());
        row.setFailReason(null);
        bizOperationChargeItemMapper.updateById(row);

        summary.setSuccessItems(summary.getSuccessItems() + 1);
        summary.setAmount(summary.getAmount().add(NumUtil.orZero(booked.getAmount())));
        summary.setFeeNo(booked.getFeeNo());
        return true;
    }

    /**
     * 取/建幂等记账行。
     *
     * <p>已标记为"已计费"的行<b>直接不再处理</b>（返回 null 让调用方跳过）——
     * 这就是"点两次收费只收一次"的实现处，比在 Controller 上加一个开关可靠。
     *
     * @return 可继续处理的记账行；返回 {@code null} 表示该项此前已计费成功，本次跳过
     */
    private BizOperationChargeItem upsert(Long admissionId, Long patientId, String patientNo, String patientName,
                                          Long applyId, String applyNo, int sourceType, Long sourceId,
                                          String sourceNo, String itemCode, int itemType) {
        List<BizOperationChargeItem> existing = bizOperationChargeItemMapper.selectBySource(sourceType, sourceId).stream()
                .filter(r -> itemCode.equals(r.getItemCode()))
                .toList();
        if (!existing.isEmpty()) {
            BizOperationChargeItem row = existing.get(0);
            if (Integer.valueOf(AnesthesiaChargeStatusEnum.DONE.getCode()).equals(row.getChargeStatus())) {
                return null;
            }
            return row;
        }
        BizOperationChargeItem row = new BizOperationChargeItem();
        row.setApplyId(applyId);
        row.setApplyNo(applyNo);
        row.setAdmissionId(admissionId);
        row.setPatientId(patientId);
        row.setPatientNo(patientNo);
        row.setPatientName(patientName);
        row.setSourceType(sourceType);
        row.setSourceId(sourceId);
        row.setSourceNo(sourceNo);
        row.setItemCode(itemCode);
        row.setItemType(itemType);
        row.setChargeStatus(AnesthesiaChargeStatusEnum.PENDING.getCode());
        bizOperationChargeItemMapper.insert(row);
        return row;
    }

    // 工具

    /**
     * 手术申请单快照：只为拿开单科室（apply_dept_id / apply_dept_name）。
     *
     * <p>查不到就返回 {@code null}，费用行保持空科室、由驾驶舱归入「未分配科室」——
     * 宁可显示成无归属，也不要拿病区或手术间猜一个科室出来，那是错的比缺的更糟。
     */
    private BizOperationApply loadApply(Long applyId) {
        return applyId == null ? null : bizOperationApplyMapper.selectById(applyId);
    }

    private void markFail(OperationChargeSummaryVO summary, BizOperationChargeItem row, String reason, String itemCode) {
        summary.setFailedItems(summary.getFailedItems() + 1);
        summary.getMessages().add(itemCode + " 计费失败：" + reason);
        if (row != null) {
            row.setChargeStatus(AnesthesiaChargeStatusEnum.FAILED.getCode());
            // ★ 截到列宽：失败原因里带着原始 SQL 异常文本，超长会把这次 update 打成
            //   Data too long → "记账失败"升级成 500，反而看不到失败原因了
            row.setFailReason(AnesthesiaCalcs.clipReason(reason));
            bizOperationChargeItemMapper.updateById(row);
        }
        log.warn("手术麻醉计费失败：{}", reason);
    }

    /**
     * 连"该收哪个项目"都定不下来的失败：这种项目<b>没有记账行可落</b>
     * （没有 item_code 就没法命中幂等唯一键），所以只在汇总里留一条失败说明。
     */
    private void fail(OperationChargeSummaryVO summary, BizAnesthesiaRecord record, String itemCode,
                      String reason, String basis, String recordNo) {
        summary.setTotalItems(summary.getTotalItems() + 1);
        summary.setFailedItems(summary.getFailedItems() + 1);
        summary.getMessages().add((itemCode == null ? "麻醉费" : itemCode) + " 计费失败：" + reason);
        log.warn("{}：{}", basis, reason);
    }

    private void failPacu(OperationChargeSummaryVO summary, BizAnesthesiaPacu pacu, String reason) {
        summary.setTotalItems(summary.getTotalItems() + 1);
        summary.setFailedItems(summary.getFailedItems() + 1);
        summary.getMessages().add("AN008 计费失败：" + reason);
        log.warn("PACU {}：{}", pacu.getPacuNo(), reason);
    }

    /**
     * 手术费计费失败：没有可落的记账行（取不到项目就不该占幂等键），所以只在汇总里留说明。
     */
    private void failSurgery(OperationChargeSummaryVO summary, BizOperationApply apply, String reason) {
        summary.setFailedItems(summary.getFailedItems() + 1);
        summary.getMessages().add("手术费计费失败：" + reason);
        log.warn("手术单 {}：{}", apply.getApplyNo(), reason);
    }
}
