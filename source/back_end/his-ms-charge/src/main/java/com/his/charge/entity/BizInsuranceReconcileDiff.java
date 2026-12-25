package com.his.charge.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 医保对账差异台账：账期对账算出的每一笔差异逐条留存，供事后查询、导出与逐笔处理留痕。
 * 待办（ins-reconcile）只是提醒，本表才是底账。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_insurance_reconcile_diff")
public class BizInsuranceReconcileDiff extends BaseEntity {

    /**
     * 账期日（本地结算账单日）
     */
    private LocalDate billDate;

    /**
     * 本地结算账单号（勾对键；医保侧多出时为医保侧单号）
     */
    private String settleNo;

    /**
     * 医保交易号（医保侧无此笔时为空）
     */
    private String tradeNo;

    /**
     * 就诊类型（1-门诊 2-住院，见 EncounterTypeEnum）：门诊与住院分开核对
     */
    private Integer encounterType;

    /**
     * 医保医疗类别码（med_type，原样存局端码值）
     */
    private String medType;

    /**
     * 差异类型（见 InsuranceReconcileDiffTypeEnum）
     */
    private Integer diffType;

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
     * 处理状态（见 InsuranceReconcileHandleStatusEnum）
     */
    private Integer handleStatus;

    /**
     * 处理说明
     */
    private String handleRemark;

    /**
     * 处理人姓名
     */
    private String handleBy;

    /**
     * 处理人ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long handleById;

    /**
     * 处理时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime handleTime;

    /**
     * 最后一次写入的对账批次号（yyyyMMddHHmmss）
     */
    private String batchNo;

    /**
     * 删除标志（0-正常 1-已删除）
     */
    @TableLogic
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;
}
