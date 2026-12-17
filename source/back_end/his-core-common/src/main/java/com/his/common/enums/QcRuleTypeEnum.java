package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 临床规则二级分类（{@code biz_qc_rule.rule_type}）。
 *
 * <p>码值来自 498 号增量的列注释；新增分类必须同步该列注释与规则维护页下拉，
 * 否则库里的码值与界面各说一套。
 */
@Getter
public enum QcRuleTypeEnum {

    /**
     * 性别限定：诊断/手术/项目仅适用于某一性别
     */
    GENDER("GENDER", "性别限定"),

    /**
     * 年龄限定：诊断/项目仅适用于某年龄段
     */
    AGE("AGE", "年龄限定"),

    /**
     * 诊断适配：诊断与性别、年龄之外的其他适配关系
     */
    DIAG_MATCH("DIAG_MATCH", "诊断适配"),

    /**
     * 项目互斥：两条项目不能同时开立
     */
    ITEM_EXCL("ITEM_EXCL", "项目互斥"),

    /**
     * 适应证限定：项目仅在特定诊断下可用
     */
    INDICATION("INDICATION", "适应证限定"),

    /**
     * 过敏用药：过敏原与处方药品同类
     */
    ALLERGY("ALLERGY", "过敏用药");

    private final String code;

    private final String label;

    QcRuleTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static QcRuleTypeEnum fromCode(String code) {
        if (null == code) {
            return null;
        }
        for (QcRuleTypeEnum item : values()) {
            if (code.equals(item.code)) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(String code) {
        QcRuleTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(String code, String defaultValue) {
        QcRuleTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(String code) {
        QcRuleTypeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
