package com.his.charge.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 调价入参（发起一张直接调价单，审批通过后才生效）
 */
@Data
public class PriceChangeDTO {

    /**
     * 项目类型：DRUG-药品 CONSUMABLE-耗材 INSPECTION-检查 LABORATORY-检验 TREATMENT-治疗
     */
    @NotBlank(message = "项目类型不能为空")
    @AllowedValues(values = {"DRUG", "CONSUMABLE", "INSPECTION", "LABORATORY", "TREATMENT"}, message = "项目类型取值不合法")
    private String itemType;

    /**
     * 项目ID
     */
    @NotNull(message = "项目ID不能为空")
    private Long itemId;

    /**
     * 新价格
     */
    @NotNull(message = "新价格不能为空")
    private BigDecimal newPrice;

    /**
     * 政策依据（集采批次/挂网价文件/医保目录文号，必填——没有依据的调价不予受理）
     */
    @NotBlank(message = "政策依据不能为空")
    private String basisDoc;

    /**
     * 调价原因（必填，进调价留痕）
     */
    @NotBlank(message = "调价原因不能为空")
    private String reason;
}
