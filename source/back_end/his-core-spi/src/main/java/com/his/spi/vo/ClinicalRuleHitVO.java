package com.his.spi.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 一条临床规则命中结果（跨模块传递口径）。
 *
 * <p>只带"哪条规则、什么级别、给操作者看的那句话"——调用方决定是硬拦、二次确认还是只留痕，
 * 判定方不写死节点轻重。
 */
@Data
public class ClinicalRuleHitVO implements Serializable {

    /**
     * 规则编码（对应 biz_qc_rule.rule_code，可回后台查配置）
     */
    private String ruleCode;

    /**
     * 规则名称
     */
    private String ruleName;

    /**
     * 严重度（1-提示 2-重要 3-否决）
     */
    private Integer severity;

    /**
     * 命中的词/编码段（排查用，不给患者看）
     */
    private String term;

    /**
     * 给操作者看的问题描述（含被查的具体内容与整改方向）
     */
    private String message;
}
