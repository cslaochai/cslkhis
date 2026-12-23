package com.his.operation.dto;

import com.his.common.base.PageParam;
import com.his.common.validation.AllowedValues;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 临床规则维护分页查询入参。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class QcRulePageQueryDTO extends PageParam implements Serializable {

    /**
     * 关键词：规则编码 / 规则名称 / 匹配词（模糊）
     */
    private String keyword;

    /**
     * 一级分类（1-医疗类 2-管理类 3-政策类）
     */
    @AllowedValues(values = {"1", "2", "3"}, message = "分类取值不合法")
    private Integer category;

    /**
     * 二级分类（GENDER/AGE/DIAG_MATCH/ITEM_EXCL/INDICATION/ALLERGY）
     */
    private String ruleType;

    /**
     * 状态（1-启用 0-停用）
     */
    @AllowedValues(values = {"0", "1"}, message = "状态取值不合法")
    private Integer status;
}