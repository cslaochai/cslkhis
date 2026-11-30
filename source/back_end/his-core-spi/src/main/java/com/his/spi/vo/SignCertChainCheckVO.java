package com.his.spi.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

/**
 * 证书链校验结果。
 *
 * <p>只回答「这张证书的链是不是首尾相接」，不回答「这张证书该不该被信任」——
 * 根信任由 CA 侧负责，HIS 侧没有根证也验不到根。
 */
@Data
public class SignCertChainCheckVO {

    /**
     * 证书ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long certId;

    /**
     * 证书编号
     */
    private String certNo;

    /**
     * 证书状态（1-有效 2-已吊销 3-待CA签发）
     */
    private Integer certStatus;

    /**
     * 是否存了证书链
     */
    private Boolean chainPresent;

    /**
     * 链是否自洽（chainPresent 为 false 时恒 false）
     */
    private Boolean chainValid;

    /**
     * 人话结论
     */
    private String message;
}
