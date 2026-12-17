package com.his.charge.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * DRG 组权重行出参（权重费率维护页列表）。
 */
@Data
public class DrgWeightVO implements Serializable {

    /**
     * DRG 组主键
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * DRG 组编码
     */
    private String drgCode;

    /**
     * DRG 组名称
     */
    private String drgName;

    /**
     * MDC 主要诊断大类
     */
    private String mdcCode;

    /**
     * ADRG 编码
     */
    private String adrgCode;

    /**
     * 行类型（0-正常入组 1-QY 歧义组 2-未入组占位）
     */
    private Integer rowKind;

    /**
     * 权重（RW）
     */
    private BigDecimal weight;

    /**
     * 病组支付标准（元）= 权重 × 费率 的回写快照
     */
    private BigDecimal payStandard;

    /**
     * 来源（国家/省/市版本名称）
     */
    private String source;

    /**
     * 版本号
     */
    private String version;

    /**
     * 状态（0-停用 1-启用）
     */
    private Integer status;

    /**
     * 更新人
     */
    private String updateBy;

    /**
     * 更新时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}