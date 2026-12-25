package com.his.charge.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * 医保报盘日对账结果：本地清单口径 vs 医保侧（网关）口径 + 差异明细
 */
@Data
public class ReconcileResultVO {

    /**
     * 账期日 yyyy-MM-dd
     */
    private String billDate;

    /**
     * 本地口径：当日医保联网结算账单笔数（含已支付 / 已作废 / 已退费，
     * 与 3202 撤销结果逐笔对得上；不按报盘清单，上传延后或失败不代表这笔结算没发生）
     */
    private Integer localCount;
    private BigDecimal localTotal;
    private BigDecimal localInsurancePay;

    /**
     * 医保侧口径（网关 queryDayBill 返回）
     */
    private Integer remoteCount;
    private BigDecimal remoteTotal;
    private BigDecimal remoteInsurancePay;

    /**
     * 两边笔数金额是否一致
     */
    private Boolean matched;

    /**
     * 报文台账当日统计：上传成功/失败/已被撤销/撤销报文数
     */
    private Integer uploadSuccess;
    private Integer uploadFail;
    private Integer uploadCancelled;
    private Integer cancelSent;

    private List<Diff> diffs;

    /**
     * 按就诊类型分组的核对结果（门诊 / 住院各一行）：
     * 门诊看笔数金额是否与医保侧总账相符，住院逐笔核；两类不再混算。
     */
    private List<TypeSum> typeSums;

    @Data
    @NoArgsConstructor
    public static class TypeSum {
        /**
         * 就诊类型（1-门诊 2-住院）
         */
        private Integer encounterType;
        private String encounterTypeText;
        private Integer localCount;
        private BigDecimal localTotal;
        private Integer remoteCount;
        private BigDecimal remoteTotal;
        /**
         * 本类型差异笔数 / 差异金额（取两边差额绝对值合计）
         */
        private Integer diffCount;
        private BigDecimal diffAmount;
        /**
         * 本地已开单、医保已回盘但本地状态没销的笔数：账是平的，只是等人补销账，不算金额差异
         */
        private Integer unsettledCount;
        private Boolean matched;
    }

    @Data
    @NoArgsConstructor
    public static class Diff {
        private String settlementNo;
        private String tradeNo;
        /**
         * 差异说明：医保侧无回执 / 医保侧多出差笔 / 金额不符
         */
        private String issue;
        private BigDecimal localAmount;
        private BigDecimal remoteAmount;
        /**
         * 差异类型（见 InsuranceReconcileDiffTypeEnum；落台账用）
         */
        private Integer diffType;
        /**
         * 就诊类型（1-门诊 2-住院）：台账按类别留存，前端分类别展示
         */
        private Integer encounterType;
        /**
         * 医保医疗类别码
         */
        private String medType;

        public Diff(String settlementNo, String tradeNo, String issue,
                    BigDecimal localAmount, BigDecimal remoteAmount) {
            this(settlementNo, tradeNo, issue, localAmount, remoteAmount, null);
        }

        public Diff(String settlementNo, String tradeNo, String issue,
                    BigDecimal localAmount, BigDecimal remoteAmount, Integer diffType) {
            this.settlementNo = settlementNo;
            this.tradeNo = tradeNo;
            this.issue = issue;
            this.localAmount = localAmount;
            this.remoteAmount = remoteAmount;
            this.diffType = diffType;
        }
    }
}
