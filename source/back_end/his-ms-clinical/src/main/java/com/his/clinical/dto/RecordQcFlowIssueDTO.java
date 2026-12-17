package com.his.clinical.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 人工补录一条质控缺陷 DTO
 * <p>
 * 用途：科级/病案室/医务处审核时，机器规则查不出来的问题（病程描述与诊断不符、上级医师查房记录
 * 空洞、知情同意书缺项等）由人补进来，与机器命中的缺陷同表同列、同一列表展示。
 * 补录不改机器质控单的 error_count/score —— 机器分是留痕事实，人审的加减只在流转单基线之上体现。
 */
@Data
public class RecordQcFlowIssueDTO implements Serializable {

    /**
     * 流转单ID
     */
    @NotNull(message = "流转单ID不能为空")
    private Long flowId;

    /**
     * 缺陷描述（必填，写清哪里不对）
     */
    @NotBlank(message = "缺陷描述不能为空")
    private String errorDetail;

    /**
     * 规则编码（可空；填了就是规则库里某条把不准的规则，如 QC-GENDER-DIAG-001）
     */
    private String ruleCode;

    /**
     * 规则/问题名称（必填，列表第一列显示）
     */
    @NotBlank(message = "问题名称不能为空")
    private String ruleName;

    /**
     * 维度（1-完整性 2-规范性 3-逻辑性）
     */
    @NotNull(message = "维度不能为空")
    @AllowedValues(values = {"1", "2", "3"}, message = "维度取值不合法")
    private Integer dimension;

    /**
     * 严重度（1-提示 2-重要 3-否决）
     */
    @NotNull(message = "严重度不能为空")
    @AllowedValues(values = {"1", "2", "3"}, message = "严重度取值不合法")
    private Integer severity;

    /**
     * 扣分（可空，0-100）
     */
    @Min(value = 0, message = "扣分不能为负")
    @Max(value = 100, message = "扣分不能超过 100")
    private Integer deduct;

    /**
     * 问题字段（可空，如「主诊断」「现病史」）
     */
    private String fieldName;

    /**
     * 整改建议（可空）
     */
    private String suggestion;

    /**
     * 病历原文证据（可空，截断存）
     */
    private String evidence;
}
