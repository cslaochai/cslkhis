package com.his.clinical.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 三级质控流转单 VO
 */
@Data
public class RecordQcFlowVO {

    /**
     * 主键
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 流转单号
     */
    private String flowNo;

    /**
     * 病历ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long recordId;

    /**
     * 病历来源（OUTPATIENT/INPATIENT）
     */
    private String recordSource;

    /**
     * 患者ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    /**
     * 患者姓名
     */
    private String patientName;

    /**
     * 病历所属科室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 病历所属科室名称
     */
    private String deptName;

    /**
     * 流转状态（1-科级待审 2-病案室待审 3-医务处待审 4-终审通过 5-整改中）
     */
    private Integer flowStatus;

    /**
     * 当前停留级（1科级 2病案室 3医务处；整改中=需回到的级）
     */
    private Integer currentLevel;

    /**
     * 最近一次退回发生级
     */
    private Integer returnLevel;

    /**
     * 最近一次退回的缺陷明细
     */
    private String returnReason;

    /**
     * 最近一次退回的整改要求
     */
    private String returnRequirement;

    /**
     * 整改期限
     */
    private LocalDate returnDeadline;

    /**
     * 发起时快照的机器质控单ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long baseQcId;

    /**
     * 机器质控得分（终审评分的基线）
     */
    private Integer baseScore;

    /**
     * 机器质控缺陷数
     */
    private Integer baseErrorCount;

    /**
     * 机器质控最高严重度（0-无问题 1-提示 2-重要 3-否决）
     */
    private Integer baseSeverityMax;

    /**
     * 机器质控缺陷摘要
     */
    private String baseSummary;

    /**
     * 终审定级（1-甲级 2-乙级 3-丙级）
     */
    private Integer grade;

    /**
     * 终审评分
     */
    private Integer finalScore;

    /**
     * 终审意见
     */
    private String finalOpinion;

    /**
     * 终审人（取时间线上最后一条「终审通过」动作的操作人，不是 update_by ——
     * 终审后又补录缺陷会把 update_by 改掉）
     */
    private String finalBy;

    /**
     * 终审时间
     */
    private LocalDateTime finalTime;

    /**
     * 创建人
     */
    private String createBy;
    /**
     * 创建时间
     */
    private LocalDateTime createTime;
    /**
     * 备注
     */
    private String remark;

    // 文案（后端算好，前端零映射）
    private String flowStatusText;
    /** 当前停留级文案（由枚举 label 渲染） */
    private String currentLevelText;
    /** 最近一次退回发生级文案（由枚举 label 渲染） */
    private String returnLevelText;
    /** 终审定级文案（由枚举 label 渲染） */
    private String gradeText;
    /** 病历来源文案（由枚举 label 渲染） */
    private String recordSourceText;

    /**
     * 该病历的缺陷明细：机器规则命中的（随 base_qc_id 快照）+ 各级人工补录的，
     * 混排一个列表，详情页逐条对照病历原文
     */
    private java.util.List<QcIssueVO> issues;
}
