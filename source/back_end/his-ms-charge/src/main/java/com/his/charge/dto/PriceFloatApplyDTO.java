package com.his.charge.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 调价申请入参。
 *
 * <p>只收「我想把哪个项目调到多少钱 + 依据 + 理由」，基准价、浮动区间、原价全部由服务端按价表现值取，
 * 不收前端传的基准价——否则前端改一个数字就能绕过区间校验。
 */
@Data
public class PriceFloatApplyDTO {

    /**
     * 单据类型：0-直接调价（凭政策文件，无区间） 1-区间浮动（政府指导价在省定区间内选价）
     */
    private Integer changeType;

    /**
     * 价表类型：DRUG / CONSUMABLE / INSPECTION / LABORATORY / TREATMENT
     */
    @NotBlank(message = "价表类型不能为空")
    private String itemType;

    /**
     * 价表行 ID
     */
    @NotNull(message = "项目不能为空")
    private Long itemId;

    /**
     * 申请执行价
     */
    @NotNull(message = "申请执行价不能为空")
    @DecimalMin(value = "0.00", message = "申请执行价不能为负")
    private BigDecimal applyPrice;

    /**
     * 定价依据文号
     */
    private String basisDoc;

    /**
     * 浮动理由
     */
    @NotBlank(message = "浮动理由不能为空")
    private String reason;

    /**
     * 备注
     */
    private String remark;
}