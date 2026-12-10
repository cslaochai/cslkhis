package com.his.inpatient.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 打印出院证明入参。
 */
@Data
public class DischargeCertificatePrintDTO implements Serializable {

    /**
     * 证明ID
     */
    @NotNull(message = "证明ID不能为空")
    private Long id;

    /**
     * 补打原因（第 2 次及以后必填）
     */
    private String printReason;
}