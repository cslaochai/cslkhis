package com.his.inpatient.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 作废出院证明入参。
 */
@Data
public class DischargeCertificateVoidDTO implements Serializable {

    /**
     * 证明ID
     */
    @NotNull(message = "证明ID不能为空")
    private Long id;

    /**
     * 作废原因
     */
    @NotBlank(message = "作废原因不能为空")
    private String reason;
}