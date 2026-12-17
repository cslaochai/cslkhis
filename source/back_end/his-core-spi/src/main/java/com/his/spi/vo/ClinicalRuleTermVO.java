package com.his.spi.vo;

import lombok.Data;

/**
 * 规则限定词（跨模块契约）：词值 + 匹配方式 + 适用性别/年龄区间。
 *
 * <p>只带判定要用的字段，不带规则主表信息，也不暴露宿主模块实体。
 */
@Data
public class ClinicalRuleTermVO {

    /**
     * 匹配值：中文片段（"卵巢"）或 ICD 编码段（"C53-C58"）
     */
    private String term;

    /**
     * 词类型（BODY_PART-部位词 DIAG-诊断词 ITEM-项目词）
     */
    private String termType;

    /**
     * 词适用性别（1-男专属 2-女专属 0-通用词）
     */
    private Integer termGender;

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
     * 关系右值：成对规则（互斥诊断、诊断↔项目）的对方词值，单值规则为空
     */
    private String targetTerm;

    /**
     * 同规则内排序
     */
    private Integer sortOrder;
}
