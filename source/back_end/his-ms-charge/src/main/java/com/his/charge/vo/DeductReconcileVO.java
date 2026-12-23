package com.his.charge.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 医保扣款 × 院内事前预警 对账结果（事后追规则用）。
 *
 * <p>口径：医保局事后扣款单带上局端规则编码（audit_rule_code）后，与院内 3101 事前审核明细
 * （biz_yb_precheck_result）按「规则编码 + 患者」配对。
 * 扣款发生了、事前同患者同规则提示过 → 预警有效但未整改（管理问题）；
 * 扣款发生了、事前从未提示过 → 漏检（规则缺口，要补院端规则）；
 * 扣款单没带规则编码 → 不可归因，单列「未标注」，不计入漏检率，否则分母被脏数据稀释。
 */
@Data
public class DeductReconcileVO implements Serializable {

    /** 窗口内扣款单数（排除已作废） */
    private Integer deductCount;

    /** 窗口内扣款金额合计 */
    private BigDecimal deductAmount;

    /** 款单带局端规则编码的笔数（可归因） */
    private Integer attributedCount;

    /** 事前提示过、仍被扣的笔数（预警未整改） */
    private Integer warnedCount;

    /** 事前提示过、仍被扣的金额 */
    private BigDecimal warnedAmount;

    /** 事前从未提示、被扣的笔数（漏检） */
    private Integer missedCount;

    /** 漏检金额 */
    private BigDecimal missedAmount;

    /** 漏检率（金额口径，%）：漏检金额 / 可归因扣款金额 */
    private BigDecimal missRate;

    /** 窗口内院内事前提示总条数 */
    private Integer precheckHitCount;

    /** 窗口内院内事前提示涉及金额合计 */
    private BigDecimal precheckHitAmount;

    /** 按规则分组的对账明细（按扣款金额倒序） */
    private List<RuleRow> rules;

    /** 口径说明（前端直接展示，不写死在前端） */
    private String note;

    /**
     * 单条规则的对账行
     */
    @Data
    public static class RuleRow implements Serializable {
        /** 局端规则编码；空串代表「扣款单未标注规则」 */
        private String ruleCode;
        /** 规则名称（取扣款单/事前明细里出现过的名称） */
        private String ruleName;
        /** 该规则扣款笔数 */
        private Integer deductCount;
        /** 该规则扣款金额 */
        private BigDecimal deductAmount;
        /** 其中事前已提示的笔数 */
        private Integer warnedCount;
        /** 其中事前已提示的金额 */
        private BigDecimal warnedAmount;
        /** 其中事前未提示（漏检）的笔数 */
        private Integer missedCount;
        /** 其中事前未提示的金额 */
        private BigDecimal missedAmount;
        /** 该规则院内事前提示条数 */
        private Integer precheckHitCount;
        /** 判定（1-预警有效未整改 2-漏检 3-未标注规则不可归因） */
        private Integer verdict;
    }
}
