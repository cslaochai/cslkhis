package com.his.clinical.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 电子签名看板按业务类型的一行聚合：签名看板把这类行相加即得全局计数。
 */
@Data
public class SignatureBizTypeStatVO {

    /**
     * 业务类型码值（SignBizTypeEnum）
     */
    private Integer bizType;

    /**
     * 该类型签名总条数
     */
    private Long total;

    /**
     * 有效签名条数
     */
    private Long valid;

    /**
     * 已作废条数（sign_status <> 1）
     */
    private Long invalid;

    /**
     * 有效但未验签条数
     */
    private Long unchecked;

    /**
     * 验签失败条数
     */
    private Long failed;

    /**
     * 该类型当日新增条数
     */
    private Long todayCount;

    /**
     * 该类型最后一次签名时刻；全局最后签名时间取各行之最大
     */
    private LocalDateTime lastSignedTime;
}
