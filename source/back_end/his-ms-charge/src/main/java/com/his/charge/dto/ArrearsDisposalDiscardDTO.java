package com.his.charge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 欠费处置申请作废入参。
 */
@Data
public class ArrearsDisposalDiscardDTO {

    @NotNull(message = "申请ID不能为空")
    private Long id;

    @NotBlank(message = "作废原因不能为空")
    private String reason;
}
