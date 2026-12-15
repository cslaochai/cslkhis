package com.his.charge.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 价格项目出参（跨价表统一结构）
 */
@Data
public class PriceItemVO {

    /**
     * 项目类型：DRUG-药品 CONSUMABLE-耗材 INSPECTION-检查 LABORATORY-检验 TREATMENT-治疗
     */
    private String itemType;

    /**
     * 项目ID（雪花ID，序列化为字符串）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long itemId;

    /**
     * 项目编码
     */
    private String itemCode;

    /**
     * 项目名称
     */
    private String itemName;

    /**
     * 规格（仅药品、耗材有）
     */
    private String specification;

    /**
     * 单位（仅药品、耗材、检验有）
     */
    private String unit;

    /**
     * 生产厂家（仅药品、耗材有）
     */
    private String manufacturer;

    /**
     * 当前价格
     */
    private BigDecimal price;

    /**
     * 成本价（仅药品有）
     */
    private BigDecimal costPrice;

    /**
     * 是否医保（0-否 1-是，仅药品有）
     */
    private Integer medicalInsurance;

    /**
     * 状态（0-停用 1-启用）
     */
    private Integer status;

    /**
     * 价格属性：1-政府指导价 2-市场调节价 3-试行价（目前仅治疗/手术项目维护，见 PriceTypeEnum）
     */
    private Integer priceType;

    /**
     * 省级价格基准（政府指导价项目才有；浮动区间以它为分母）
     */
    private BigDecimal basePrice;

    /**
     * 浮动区间下限系数（0.9000 = 最多下浮 10%；1.0000~1.0000 表示该区间未配置、不允许浮动）
     */
    private BigDecimal floatLowRate;

    /**
     * 浮动区间上限系数（1.1500 = 最多上浮 15%）
     */
    private BigDecimal floatHighRate;
}
