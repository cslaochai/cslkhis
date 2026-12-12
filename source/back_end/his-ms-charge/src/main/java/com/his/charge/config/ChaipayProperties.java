package com.his.charge.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * chaipay 支付配置（对应 yml: chaipay，与 alipay / wxpay / unionpay 平级）。
 *
 * <p>与 alipay 那套配置的差别在于：支付宝是直连官方网关，chaipay 在本项目里是自建的
 * 开放平台（chaipay 项目的 chaipay-ms-open 模块），所以既要配商户侧私钥，也要配平台公钥用于验签。
 */
@Data
@Component
@ConfigurationProperties(prefix = "chaipay")
public class ChaipayProperties {

    /** 总开关：关掉后发起入口直接拒绝，已发生交易的查单/关单/验签不受影响 */
    private boolean enabled = false;

    /**
     * 收费台出码是否走 chaipay。true 时收费台出的是 chaipay 码（只能被 chaipay 扫），
     * 与支付宝原生码形态互斥；不动数据库、只翻配置就能切回来。
     */
    private boolean cashierEnabled = false;

    /** 网关地址（含 /openapi/chaipay 前缀） */
    private String gatewayUrl = "http://localhost:8099/openapi/chaipay";

    /** 商户应用 ID */
    private String appId;

    /**
     * 本院在 chaipay 平台的商户号。交易归户靠它，不传平台侧只能记到 UNKNOWN，
     * 收单金额就没法进医院的结算户。
     */
    private String merchantNo;

    /** 商户应用私钥（PKCS8，Base64），请求签名用 */
    private String appPrivateKey;

    /** chaipay 平台公钥（X509，Base64），响应与回调验签用 */
    private String chaipayPublicKey;

    /** 回调地址，chaipay 支付成功后推到这里 */
    private String notifyUrl;

    /** 交易币种，院内收费为人民币 */
    private String currency = "CNY";
}
