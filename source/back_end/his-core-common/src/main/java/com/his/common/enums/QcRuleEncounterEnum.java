package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 规则适用的就诊类型（{@code biz_qc_rule.encounter_scope} 的单个码值）。
 *
 * <p>与 {@link QcRuleStageEnum} 是两个维度，不可互相代替：就诊类型回答"门诊还是住院"，
 * 触发环节回答"事前/事中/事后"。规则列里以逗号分隔存多个码值（如 {@code 1,3}），空表示全部。
 */
@Getter
public enum QcRuleEncounterEnum {

    /**
     * 门诊
     */
    OUTPATIENT(1, "门诊"),

    /**
     * 住院
     */
    INPATIENT(2, "住院"),

    /**
     * 急诊
     */
    EMERGENCY(3, "急诊");

    private final int code;

    private final String label;

    QcRuleEncounterEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static QcRuleEncounterEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (QcRuleEncounterEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        QcRuleEncounterEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        QcRuleEncounterEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        QcRuleEncounterEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
