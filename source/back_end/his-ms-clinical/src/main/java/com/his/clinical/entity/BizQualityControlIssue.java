package com.his.clinical.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.EqualsAndHashCode;
import lombok.Data;

/**
 * 病案质控问题明细实体（一条规则命中一行）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_quality_control_issue")
public class BizQualityControlIssue extends BaseEntity {

    /**
     * 质控单ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long qcId;

    /**
     * 质控单号
     */
    private String qcNo;

    /**
     * 病历来源
     */
    private String recordSource;

    /**
     * 病历ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long recordId;

    /**
     * 患者ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    /**
     * 规则编码
     */
    private String ruleCode;
    /**
     * 规则名称
     */
    private String ruleName;
    /**
     * 维度（1-完整性 2-规范性 3-逻辑性）
     */
    private Integer dimension;
    /**
     * 严重度（1-提示 2-重要 3-否决）
     */
    private Integer severity;
    /**
     * 扣分
     */
    private Integer deduct;
    /**
     * 问题字段
     */
    private String fieldName;
    /**
     * 问题描述
     */
    private String errorDetail;
    /**
     * 整改建议
     */
    private String suggestion;
    /**
     * 病历原文证据（截断）
     */
    private String evidence;

    /**
     * 缺陷来源（1-机器规则 2-人工录入）
     */
    private Integer source;

    /**
     * 人工录入所属三级流转单ID（机器缺陷为空，靠 qcId 归属质控单）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long flowId;

    /**
     * 录入时所在质控级别（1-科级 2-病案室 3-医务处）
     */
    private Integer flowLevel;
}
