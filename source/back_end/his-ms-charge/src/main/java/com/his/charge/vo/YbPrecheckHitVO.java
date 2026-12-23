package com.his.charge.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 医保事前审核命中项（3101 volainfo 的单条投影）
 *
 * <p>窗口/开单界面按条展示：哪个项目、犯了哪条规则、涉及多少钱。
 * 只放界面要渲染的字段，不复用局端实体。
 */
@Data
public class YbPrecheckHitVO implements Serializable {

    /** 局端规则编码（PRECHK_NOT_IN_CATALOG / PRECHK_OVER_LIMIT / 后续规则库编码） */
    private String ruleCode;

    /** 规则名称 */
    private String ruleName;

    /** 项目医保编码 */
    private String itemCode;

    /** 项目名称 */
    private String itemName;

    /** 局端提示原文 */
    private String promptText;

    /** 涉及金额（元） */
    private BigDecimal involveAmount;
}
