package com.his.charge.vo;

import com.his.charge.entity.BizPriceFloatApply;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 调价单展示对象。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PriceFloatApplyVO extends BizPriceFloatApply {

    /**
     * 单据类型名称：直接调价 / 区间浮动
     */
    private String changeTypeDesc;

    /**
     * 审批层级名称：物价科负责人复核 / 分管副院长审批 / 价格管理委员会审批
     */
    private String approvalLevelDesc;

    /**
     * 价格属性名称
     */
    private String priceTypeDesc;

    /**
     * 状态名称
     */
    private String statusDesc;

    /**
     * 浮动幅度文本，如「+8.33%」「-5.00%」「0」
     */
    private String floatText;

    /**
     * 申请价是否落在区间内（历史单据回看用，超出即为越权，需人工复核）
     */
    private Boolean inRange;

    /**
     * 区间下界金额（基准价 × 下限系数，页面直接显示「可报 540.00 ~ 690.00」）
     */
    private BigDecimal lowPrice;

    /**
     * 区间上界金额
     */
    private BigDecimal highPrice;
}