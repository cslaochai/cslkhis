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
import java.time.LocalDateTime;

/**
 * 欠费处置申请单（挂账 / 疾病应急救助基金 / 院内减免）。
 *
 * <p>599 起新增：绿色通道患者在院期间不停费、不催缴，但这笔钱最终要落账，
 * 由收费处或病区发起处置申请，医务科核临床合理性与身份、财务科核金额，两级签完才核销。
 * 核销不改支付流水、不动班结，「核销额」就记在本表的 apply_amount 上，
 * 欠费口径计算时扣减 status=3 的金额。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_arrears_disposal")
public class BizArrearsDisposal extends BaseEntity {

    /**
     * 处置申请号（AD + 日期 + 序号）
     */
    private String disposalNo;

    /**
     * 入院ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    /**
     * 住院号（快照，待办与列表都不再回查入院记录）
     */
    private String admissionNo;

    /**
     * 患者ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    private String patientNo;

    private String patientName;

    /**
     * 科室名称（快照）
     */
    private String deptName;

    /**
     * 绿色通道（胸痛中心/卒中中心/创伤中心；申请时快照，为空即普通患者）
     */
    private String greenChannel;

    /**
     * 申请时欠费额（快照）：审批人据此判断申请金额是否合理
     */
    private BigDecimal arrearsAmount;

    /**
     * 申请处置金额
     */
    private BigDecimal applyAmount;

    /**
     * 处置方式（1-挂账待追缴 2-疾病应急救助基金 3-院内减免）
     */
    private Integer disposalType;

    /**
     * 申请理由
     */
    private String reason;

    /**
     * 申请状态（1-待审批 2-待核销 3-已核销 4-已驳回 5-已作废）
     */
    private Integer applyStatus;

    private String applyBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime applyTime;

    private String auditBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditTime;

    private String auditOpinion;

    private String writeOffBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime writeOffTime;

    private String cancelBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime cancelTime;

    private String cancelReason;

    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;

    /** 备注 */
    private String remark;
}
