package com.his.spi.vo;

import lombok.Data;

/**
 * 签名证书概览计数：一次聚合取回全部档位，替代「逐档各打一条 count」。
 */
@Data
public class SignCertCountVO {

    /**
     * 证书总张数（含已吊销）
     */
    private Long total;

    /**
     * 有效证书张数
     */
    private Long active;

    /**
     * 已吊销证书张数
     */
    private Long revoked;

    /**
     * 自动签发（签名时按需补发）的证书张数
     */
    private Long autoIssued;

    /**
     * 已持有有效证书的员工数（按员工去重）
     */
    private Long activeEmployees;
}
