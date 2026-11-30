package com.his.spi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 补存证书链入参：CA 先只给了叶子证书、后来才拿到签发者证书时用。
 */
@Data
public class SignCertChainDTO {

    /**
     * 待补链的证书ID
     */
    @NotNull(message = "证书ID不能为空")
    private Long certId;

    /**
     * 签发者证书 PEM（可含多段，-----BEGIN CERTIFICATE----- 开头）
     */
    @NotBlank(message = "证书链内容不能为空")
    private String chainPem;
}
