package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 规则限定词的词类型（{@code biz_qc_rule_term.term_type}）。
 *
 * <p>同一张词表承载多类规则的匹配词：性别限定收部位词/手术词，适应证限定收诊断词，
 * 项目互斥收项目词，科室限定收科室名。词类型只决定维护页的分组与提示文案，
 * 判定逻辑仍由各规则实现类按规则编码取词，不按词类型分支。
 */
@Getter
public enum QcRuleTermTypeEnum {

    /**
     * 部位词：按解剖部位判性别专属（卵巢、前列腺）
     */
    BODY_PART("BODY_PART", "部位词"),

    /**
     * 诊断词：按诊断名称/编码匹配
     */
    DIAG("DIAG", "诊断词"),

    /**
     * 编码：ICD-10/ICD-9-CM-3 编码或编码段
     */
    ICD("ICD", "编码"),

    /**
     * 科室：科室名称片段
     */
    DEPT("DEPT", "科室"),

    /**
     * 药品：药品通用名/类别片段
     */
    DRUG("DRUG", "药品"),

    /**
     * 项目：检查检验/收费项目名称片段
     */
    ITEM("ITEM", "项目"),

    /**
     * 手术：手术/操作名称片段
     */
    OPERATION("OPERATION", "手术");

    private final String code;

    private final String label;

    QcRuleTermTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static QcRuleTermTypeEnum fromCode(String code) {
        if (null == code) {
            return null;
        }
        for (QcRuleTermTypeEnum item : values()) {
            if (code.equals(item.code)) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(String code) {
        QcRuleTermTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(String code, String defaultValue) {
        QcRuleTermTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(String code) {
        QcRuleTermTypeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}