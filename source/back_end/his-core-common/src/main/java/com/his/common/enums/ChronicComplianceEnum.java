package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 慢病用药依从性（复审评估项）。
 */
@Getter
public enum ChronicComplianceEnum {

    GOOD(1, "良好"),
    FAIR(2, "一般"),
    POOR(3, "差");

    private final int code;
    private final String label;

    ChronicComplianceEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static ChronicComplianceEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (ChronicComplianceEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        ChronicComplianceEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        ChronicComplianceEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        ChronicComplianceEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
