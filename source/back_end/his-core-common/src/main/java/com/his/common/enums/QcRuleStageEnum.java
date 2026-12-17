package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 规则的触发环节（{@code biz_qc_rule.stages} 的单个码值）。
 *
 * <p>与 {@link QcRuleEncounterEnum} 是两个维度：环节是"什么时候判"，就诊类型是"判谁"。
 * 规则列里以逗号分隔存多个码值，空表示全部环节生效。
 */
@Getter
public enum QcRuleStageEnum {

    /**
     * 事前开单：医生提交医嘱/申请单时
     */
    BEFORE(1, "事前开单"),

    /**
     * 事中：结诊定稿、执行记账等业务落库时
     */
    DURING(2, "事中执行"),

    /**
     * 事后：结算清单、病案首页、质控归档
     */
    AFTER(3, "事后结算");

    private final int code;

    private final String label;

    QcRuleStageEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static QcRuleStageEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (QcRuleStageEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        QcRuleStageEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        QcRuleStageEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        QcRuleStageEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
