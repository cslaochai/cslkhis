package com.his.operation.dto;

import com.his.common.base.PageParam;
import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 规则词表分页查询入参（按规则编码查该规则下的匹配词）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class QcRuleTermPageQueryDTO extends PageParam implements Serializable {

    /**
     * 所属规则编码（必填）
     */
    @NotBlank(message = "规则编码不能为空")
    @Size(max = 40, message = "规则编码过长")
    private String ruleCode;

    /**
     * 关键词：匹配词 / 关系右值（模糊）
     */
    private String keyword;

    /**
     * 词类型（BODY_PART/DIAG/ICD/DEPT/DRUG/ITEM/OPERATION）
     */
    private String termType;

    /**
     * 状态（1-启用 0-停用）
     */
    @AllowedValues(values = {"0", "1"}, message = "状态取值不合法")
    private Integer status;
}