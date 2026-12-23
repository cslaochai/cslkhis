package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 临床规则一级分类（{@code biz_qc_rule.category}）。
 *
 * <p>对齐国家医保智能审核「两库」框架的分类口径：医疗类管临床合理性，管理类管流程与文书，
 * 政策类管医保支付政策。码值来自建表列注释，新增分类必须同步列注释与规则维护页下拉。
 */
@Getter
public enum QcRuleCategoryEnum {

    /**
     * 医疗类：性别/年龄/适应证/项目互斥等临床合理性规则
     */
    MEDICAL(1, "医疗类"),

    /**
     * 管理类：文书完整性、时限、流程节点等管理要求
     */
    MANAGEMENT(2, "管理类"),

    /**
     * 政策类：医保目录、支付限定、贯标口径等政策要求
     */
    POLICY(3, "政策类");

    private final int code;

    private final String label;

    QcRuleCategoryEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static QcRuleCategoryEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (QcRuleCategoryEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        QcRuleCategoryEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        QcRuleCategoryEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        QcRuleCategoryEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}