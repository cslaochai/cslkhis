package com.his.charge.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 价格属性与浮动区间维护入参（物价员按省级价格文件录入）。
 */
@Data
public class PriceFloatRangeDTO {

    /**
     * 治疗/手术项目 ID
     */
    @NotNull(message = "项目不能为空")
    private Long itemId;

    /**
     * 价格属性：1-政府指导价 2-市场调节价 3-试行价
     */
    @NotNull(message = "价格属性不能为空")
    private Integer priceType;

    /**
     * 省级基准价。政府指导价项目必填；市场调节价可不填（此时区间无意义）
     */
    @DecimalMin(value = "0.00", message = "基准价不能为负")
    private BigDecimal basePrice;

    /**
     * 浮动区间下限系数，如 0.9000；与上限同时为 1.0000 表示不允许浮动
     */
    @NotNull(message = "区间下限不能为空")
    private BigDecimal lowRate;

    /**
     * 浮动区间上限系数，如 1.1500
     */
    @NotNull(message = "区间上限不能为空")
    private BigDecimal highRate;
}