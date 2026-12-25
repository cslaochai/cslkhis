package com.his.charge.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 医保对账差异台账出参。
 */
@Data
public class InsuranceReconcileDiffVO {

    /**
     * 主键ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 账期日（yyyy-MM-dd）
     */
    private String billDate;

    /**
     * 结算账单号
     */
    private String settleNo;

    /**
     * 医保交易号（医保侧无此笔时为空）
     */
    private String tradeNo;

    /**
     * 就诊类型码值（1-门诊 2-住院）
     */
    private Integer encounterType;

    /**
     * 就诊类型文案
     */
    private String encounterTypeText;

    /**
     * 医保医疗类别码
     */
    private String medType;

    /**
     * 差异类型码值
     */
    private Integer diffType;

    /**
     * 差异类型文案
     */
    private String diffTypeText;

    /**
     * 差异说明
     */
    private String diffDesc;

    /**
     * 本地金额
     */
    private BigDecimal localAmount;

    /**
     * 医保侧金额（医保侧无此笔时为空）
     */
    private BigDecimal remoteAmount;

    /**
     * 处理状态码值
     */
    private Integer handleStatus;

    /**
     * 处理状态文案
     */
    private String handleStatusText;

    /**
     * 处理说明
     */
    private String handleRemark;

    /**
     * 处理人
     */
    private String handleBy;

    /**
     * 处理时间
     */
    private LocalDateTime handleTime;

    /**
     * 最后写入批次号
     */
    private String batchNo;
}
