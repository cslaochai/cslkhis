package com.his.clinical.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalDate;

/**
 * 「我的就诊」列表行：今天本人接诊的患者 + 其病历/处置/处方的可回看状态。
 * 只读回看用，不含任何金额，处置与处方的金额口径在各自台账页。
 */
@Data
public class MyVisitListVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long queueId;

    private String queueNo;

    /**
     * 排队状态（2-候诊中 3-就诊中 4-已就诊）
     */
    private Integer queueStatus;

    private String queueStatusText;

    private Integer sequenceNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    private String patientNo;

    private String patientName;

    private Integer gender;

    private Integer age;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long registId;

    private LocalDate visitDate;

    private String deptName;

    /**
     * 挂号类型（1-普通号 2-专家号 3-急诊号 4-免费号）
     */
    private Integer registType;

    private String registTypeText;

    /**
     * 就诊开始/结束时间（未开始为空）
     */
    private LocalDateTime startTime;

    private LocalDateTime endTime;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long recordId;

    private String recordNo;

    /**
     * 病历状态（1-草稿 2-已提交 3-已归档 4-已作废 5-待整改）
     */
    private Integer recordStatus;

    private String recordStatusText;

    /**
     * 签名状态（0-未签名 1-已签名 2-签名已失效）
     */
    private Integer signStatus;

    /**
     * 诊断名称（列表摘要，详情仍在病历里看）
     */
    private String diagnosisName;

    /**
     * 我开的处置条数（不含已取消）
     */
    private Integer treatmentCount;

    /**
     * 处方张数（不含已取消）
     */
    private Integer prescriptionCount;

    /**
     * 在途/已批准的更正单（是否可再申请、是否已解锁可改）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long correctionId;

    private Integer correctionStatus;

    private String correctionStatusText;

    /**
     * 待整改截止日期（质控退回时填）
     */
    private LocalDate reworkDeadline;

    /**
     * 质控退回要求（列表上让医生一眼看到改什么）
     */
    private String reworkRequirement;
}
