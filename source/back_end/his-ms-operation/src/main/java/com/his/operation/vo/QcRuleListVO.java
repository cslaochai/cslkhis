package com.his.operation.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 临床规则列表出参（规则维护页表格一行）。
 */
@Data
public class QcRuleListVO implements Serializable {

    /**
     * 主键（雪花ID，按字符串出参防前端丢精度）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 规则编码
     */
    private String ruleCode;

    /**
     * 规则名称
     */
    private String ruleName;

    /**
     * 一级分类码值（1-医疗类 2-管理类 3-政策类）
     */
    private Integer category;

    /**
     * 一级分类文案
     */
    private String categoryText;

    /**
     * 二级分类码值
     */
    private String ruleType;

    /**
     * 二级分类文案
     */
    private String ruleTypeText;

    /**
     * 控制等级码值（1-提示 2-重要 3-否决）
     */
    private Integer severity;

    /**
     * 控制等级文案
     */
    private String severityText;

    /**
     * 触发环节码值（逗号分隔）
     */
    private String stages;

    /**
     * 触发环节文案（逗号分隔，按码值升序）
     */
    private String stagesText;

    /**
     * 适用就诊类型码值（逗号分隔）
     */
    private String encounterScope;

    /**
     * 适用就诊类型文案（逗号分隔）
     */
    private String encounterScopeText;

    /**
     * 排除科室ID（逗号分隔）
     */
    private String excludeDeptIds;

    /**
     * 生效日期
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveFrom;

    /**
     * 失效日期
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveTo;

    /**
     * 评价标准
     */
    private String standard;

    /**
     * 排序
     */
    private Integer sortOrder;

    /**
     * 状态（1-启用 0-停用）
     */
    private Integer status;

    /**
     * 词表条数（启用中）
     */
    private Integer termCount;

    /**
     * 最后修改人
     */
    private String updateBy;

    /**
     * 最后修改时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}