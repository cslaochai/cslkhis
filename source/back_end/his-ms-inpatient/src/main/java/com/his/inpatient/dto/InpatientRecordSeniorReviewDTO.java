package com.his.inpatient.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 出院记录 / 死亡记录上级审签入参。
 */
@Data
public class InpatientRecordSeniorReviewDTO implements Serializable {

    /**
     * 文书ID
     */
    @Schema(description = "文书ID")
    @NotNull(message = "文书ID不能为空")
    private Long id;

    /**
     * 签名人本次输入的 PIN（明文只在本层流过，不落库、不进日志）
     */
    @Schema(description = "签名 PIN（软签二次确认）")
    private String pin;

    /**
     * 客户端 IP（签名证据留痕）
     */
    @Schema(description = "客户端IP")
    private String clientIp;

    /**
     * 审签意见（可选，如"同意出院诊断"）
     */
    @Schema(description = "审签意见")
    private String remark;
}
