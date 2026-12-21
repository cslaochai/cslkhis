package com.his.charge.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.math.BigDecimal;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.LocalDateTime;

/**
 * 欠费处置申请 VO（台账列表与待办只读详情共用）。
 */
@Data
public class ArrearsDisposalVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 处置申请号
     */
    private String disposalNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    private String admissionNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    private String patientNo;

    private String patientName;

    private String deptName;

    /**
     * 绿色通道（空即普通患者）
     */
    private String greenChannel;

    /**
     * 申请时欠费额（快照）
     */
    private BigDecimal arrearsAmount;

    /**
     * 申请处置金额
     */
    private BigDecimal applyAmount;

    private Integer disposalType;

    /**
     * 处置方式文案（枚举唯一文案来源：ArrearsDisposalTypeEnum#getLabel）
     */
    private String disposalTypeText;

    private String reason;

    private Integer applyStatus;

    /**
     * 申请状态文案（ArrearsDisposalStatusEnum#getLabel）
     */
    private String applyStatusText;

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
}
