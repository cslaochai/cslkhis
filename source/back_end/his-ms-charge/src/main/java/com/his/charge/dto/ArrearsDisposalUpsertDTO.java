package com.his.charge.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 欠费处置申请入参。
 *
 * <p>申请金额不接受前端随意填：服务端会用欠费口径重算当前欠费额，超过欠费额直接拒。
 * 前端传的 arrearsAmount 只作提示，不落库。
 */
@Data
public class ArrearsDisposalUpsertDTO {

    @NotNull(message = "入院ID不能为空")
    private Long admissionId;

    @NotNull(message = "申请处置金额不能为空")
    @DecimalMin(value = "0.01", message = "申请处置金额必须大于 0")
    private BigDecimal applyAmount;

    @NotNull(message = "处置方式不能为空")
    @AllowedValues(values = {"1", "2", "3"}, message = "处置方式取值不合法")
    private Integer disposalType;

    @NotBlank(message = "申请理由不能为空")
    private String reason;
}
