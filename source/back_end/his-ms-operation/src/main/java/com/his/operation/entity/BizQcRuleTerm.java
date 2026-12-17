package com.his.operation.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 质控规则限定词表：规则主表 {@link BizQcRule} 下的匹配词/限定值。
 *
 * <p>性别限定规则按 {@link #termGender} 区分男女专属部位词；诊断适配、项目互斥等
 * 规则复用同一表，词类型由 {@link #termType} 区分，预留扩展。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_qc_rule_term")
public class BizQcRuleTerm extends BaseEntity {

    /**
     * 关联规则编码
     */
    private String ruleCode;

    /**
     * 匹配词（部位/诊断/项目名称的片段，子串匹配）
     */
    private String term;

    /**
     * 词适用性别（1-男专属 2-女专属 0/空-通用词）
     */
    private Integer termGender;

    /**
     * 词类型（BODY_PART-部位词 DIAG-诊断词 ITEM-项目词）
     */
    private String termType;

    /**
     * 匹配方式（1-子串 2-前缀 3-精确 4-编码段 5-正则）
     */
    private Integer matchMode;

    /**
     * 适用年龄下限（含端点；null 表示不限）
     */
    private Integer ageMin;

    /**
     * 适用年龄上限（含端点；null 表示不限）
     */
    private Integer ageMax;

    /**
     * 年龄单位（1-岁 2-月 3-天）
     */
    private Integer ageUnit;

    /**
     * 关系右值：成对规则（互斥诊断、诊断↔项目）的对方词值，单值规则留空
     */
    private String targetTerm;

    /**
     * 同规则内排序
     */
    private Integer sortOrder;

    /**
     * 状态（1-启用 0-停用）
     */
    private Integer status;

    /**
     * 删除标志（0-正常 1-删除）
     */
    @TableField(fill = FieldFill.INSERT)
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;
}
