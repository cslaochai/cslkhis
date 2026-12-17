package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 临床路径入径来源枚举（区分经治医师医生站入径与质控办代录）
 */
@Getter
public enum PathwayEnrollSourceEnum {

    DOCTOR_STATION(1, "医生站"),
    QC_ENTRY(2, "质控代录");

    private final int code;
    private final String label;

    PathwayEnrollSourceEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PathwayEnrollSourceEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (PathwayEnrollSourceEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        PathwayEnrollSourceEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        PathwayEnrollSourceEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        PathwayEnrollSourceEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}