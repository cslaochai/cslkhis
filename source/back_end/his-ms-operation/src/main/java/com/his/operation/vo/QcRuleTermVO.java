package com.his.operation.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;

/**
 * 规则词表出参（维护页词表子表一行）。
 */
@Data
public class QcRuleTermVO implements Serializable {

    /**
     * 主键（雪花ID，按字符串出参防前端丢精度）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 所属规则编码
     */
    private String ruleCode;

    /**
     * 匹配词
     */
    private String term;

    /**
     * 词类型码值
     */
    private String termType;

    /**
     * 词类型文案
     */
    private String termTypeText;

    /**
     * 词适用性别码值（1-男专属 2-女专属 0-通用词）
     */
    private Integer termGender;

    /**
     * 词适用性别文案
     */
    private String termGenderText;

    /**
     * 匹配方式码值（1-子串 2-前缀 3-精确 4-编码段 5-正则）
     */
    private Integer matchMode;

    /**
     * 匹配方式文案
     */
    private String matchModeText;

    /**
     * 关系右值（成对规则的对方词值）
     */
    private String targetTerm;

    /**
     * 适用年龄下限
     */
    private Integer ageMin;

    /**
     * 适用年龄上限
     */
    private Integer ageMax;

    /**
     * 年龄单位码值（1-岁 2-月 3-天）
     */
    private Integer ageUnit;

    /**
     * 年龄单位文案
     */
    private String ageUnitText;

    /**
     * 同规则内排序
     */
    private Integer sortOrder;

    /**
     * 状态（1-启用 0-停用）
     */
    private Integer status;

    /**
     * 备注
     */
    private String remark;
}