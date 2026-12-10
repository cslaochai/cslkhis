package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 出院床位终末处理状态（biz_discharge_handover.bed_clean_status）。
 */
@Getter
public enum BedCleanStatusEnum {
    NONE(0, "未处理"),
    NOTIFIED(1, "已通知"),
    STERILIZED(2, "已终末消毒");

    private final int code;
    private final String label;

    BedCleanStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static BedCleanStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (BedCleanStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        BedCleanStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        BedCleanStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        BedCleanStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}