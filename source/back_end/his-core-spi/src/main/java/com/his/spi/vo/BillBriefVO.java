package com.his.spi.vo;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 账单简要信息。
 */
@Data
@NoArgsConstructor
public class BillBriefVO {
    private Long billId;
    private String billNo;
    /**
     * 账单状态，字典 {@code his_bill_status}：1-待支付 2-部分支付 3-已支付 4-已作废 5-已退费
     */
    private Integer billStatus;
    /**
     * 个人应缴（统筹与个账已扣掉）
     */
    private BigDecimal payableAmount;
    /**
     * 净已收（收款合计 - 退款合计）
     */
    private BigDecimal paidAmount;
    /**
     * 医保自动结算失败降级自费时给前端的提示（空=医保已成功或本来就是自费）
     */
    private String insuranceWarning;
    /**
     * 医保就医登记号 mdtrt_id（门诊 2201 挂号下发、住院 2401 入院下发）；自费单为空。
     * 挂号侧要把它落到挂号单上，后续明细上传与结算都按它关联医保端就诊记录。
     */
    private String mdtrtId;
}