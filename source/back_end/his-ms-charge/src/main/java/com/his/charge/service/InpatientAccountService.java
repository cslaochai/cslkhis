package com.his.charge.service;

import com.his.charge.dto.InpatientSettlementUpsertDTO;
import com.his.charge.vo.*;

import java.math.BigDecimal;

/**
 * 住院账务服务（P3）：日清单 / 出院结算 / 欠费提示。
 * 本系统不设住院预交金：住院费用在记账行上累计，出院结算出账单后直接缴费。
 */
public interface InpatientAccountService {

    /**
     * 住院日清单（按天汇总）
     */
    DailyBillVO dailyBill(Long admissionId, String beginDate, String endDate);

    /**
     * 出院结算试算：L2 草稿的应缴与欠费。
     *
     * <p>医保类型不作为入参：由 L2 按患者参保号推（两处各判一次就会漂）。
     */
    InpatientSettlementPreviewVO preview(Long admissionId, Integer settleMode);

    /**
     * 办理出院结算（一次住院一张有效账单；欠费也出账单，只是账单留在未付清）
     */
    InpatientSettlementVO settle(InpatientSettlementUpsertDTO dto);

    /**
     * 当前有效的出院结算账单（没有返回 {@code null}；已作废的不算）
     */
    InpatientSettlementVO settlementDetail(Long admissionId);

    /**
     * 住院账务概览（医生站 / 护士站的欠费提示；欠费时留一条预警记录，所以别把它当只读查询用）
     */
    InpatientAccountSummaryVO summary(Long admissionId);

    /**
     * 在院欠费算式的三个数（纯只读，不写告警）。
     *
     * <p>欠费管控 gate 与 {@link #summary} 必须走这里，而不是各抄一份公式 ——
     * 同一个患者在前台显示欠 800、在医嘱开立处显示不欠，就等于没有口径。
     * 高频只读查询（出院前查状态、开医嘱前查管控）不该有写告警的副作用。
     */
    ArrearsView arrearsView(Long admissionId);

    /**
     * @param chargedNet    已发生费用净额（L1 记账行）
     * @param collected     已收（账单上直接收的钱）
     * @param writeOff      已核销（欠费处置审批 + 核销落账的金额，apply_status=3）
     * @param arrearsAmount chargedNet - collected - writeOff，负数归零
     */
    record ArrearsView(BigDecimal chargedNet, BigDecimal collected, BigDecimal writeOff, BigDecimal arrearsAmount) {
    }
}
