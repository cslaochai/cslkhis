package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 规则的年龄单位（{@code biz_qc_rule_term.age_unit}）。
 *
 * <p>新生儿期按天、婴幼儿按月、其余按岁，同一张词表要能混着配；
 * 只有单位一致才能比较区间，判定前必须先把患者年龄换到规则的货币单位上。
 */
@Getter
public enum DiagnosisAgeUnitEnum {

    /**
     * 岁
     */
    YEAR(1, "岁"),

    /**
     * 月
     */
    MONTH(2, "月"),

    /**
     * 天
     */
    DAY(3, "天");

    private final int code;

    private final String label;

    DiagnosisAgeUnitEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static DiagnosisAgeUnitEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (DiagnosisAgeUnitEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        DiagnosisAgeUnitEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        DiagnosisAgeUnitEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        DiagnosisAgeUnitEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
