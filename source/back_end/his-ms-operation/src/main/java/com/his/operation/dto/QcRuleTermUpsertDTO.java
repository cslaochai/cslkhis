package com.his.operation.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 规则词表新增/修改入参。
 *
 * <p>一行词就是一个判定单元：性别限定看 {@code termGender}，适应证限定读 {@code term} ↔
 * {@code targetTerm} 这对关系（同一术式多行右值表示"任一诊断满足即通过"），
 * 年龄限定看 {@code ageMin}/{@code ageMax}/{@code ageUnit}。
 */
@Data
public class QcRuleTermUpsertDTO implements Serializable {

    /**
     * 主键（空=新增）
     */
    private Long id;

    /**
     * 所属规则编码
     */
    @NotBlank(message = "规则编码不能为空")
    @Size(max = 40, message = "规则编码过长")
    private String ruleCode;

    /**
     * 匹配词（部位/诊断/项目名称片段，按 matchMode 匹配）
     */
    @NotBlank(message = "匹配词不能为空")
    @Size(max = 100, message = "匹配词过长")
    private String term;

    /**
     * 词类型（BODY_PART/DIAG/ICD/DEPT/DRUG/ITEM/OPERATION）
     */
    @NotBlank(message = "词类型不能为空")
    @AllowedValues(values = {"BODY_PART", "DIAG", "ICD", "DEPT", "DRUG", "ITEM", "OPERATION"},
            message = "词类型取值不合法")
    private String termType;

    /**
     * 词适用性别（1-男专属 2-女专属 0-通用词）
     */
    @AllowedValues(values = {"0", "1", "2"}, message = "词性别取值不合法")
    private Integer termGender;

    /**
     * 匹配方式（1-子串 2-前缀 3-精确 4-编码段 5-正则）
     */
    @NotNull(message = "匹配方式不能为空")
    @AllowedValues(values = {"1", "2", "3", "4", "5"}, message = "匹配方式取值不合法")
    private Integer matchMode;

    /**
     * 关系右值：成对规则的对方词值（单值规则留空）
     */
    @Size(max = 100, message = "关系右值过长")
    private String targetTerm;

    /**
     * 适用年龄下限（含端点；空=不限）
     */
    @Min(value = 0, message = "年龄下限不能为负")
    @Max(value = 150, message = "年龄下限超出合理范围")
    private Integer ageMin;

    /**
     * 适用年龄上限（含端点；空=不限）
     */
    @Min(value = 0, message = "年龄上限不能为负")
    @Max(value = 150, message = "年龄上限超出合理范围")
    private Integer ageMax;

    /**
     * 年龄单位（1-岁 2-月 3-天）
     */
    @AllowedValues(values = {"1", "2", "3"}, message = "年龄单位取值不合法")
    private Integer ageUnit;

    /**
     * 同规则内排序
     */
    private Integer sortOrder;

    /**
     * 状态（1-启用 0-停用）
     */
    @NotNull(message = "状态不能为空")
    @AllowedValues(values = {"0", "1"}, message = "状态取值不合法")
    private Integer status;

    /**
     * 备注
     */
    @Size(max = 500, message = "备注过长")
    private String remark;
}