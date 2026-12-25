package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 慢病病情控制情况（复审评估项）：「达标」指该病种管理目标达成（如血压/血糖控制到目标值）。
 */
@Getter
public enum ChronicControlStatusEnum {

    ON_TARGET(1, "达标"),
    OFF_TARGET(2, "未达标");

    private final int code;
    private final String label;

    ChronicControlStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static ChronicControlStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (ChronicControlStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        ChronicControlStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        ChronicControlStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        ChronicControlStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
