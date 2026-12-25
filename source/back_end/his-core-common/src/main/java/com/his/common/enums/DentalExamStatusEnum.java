package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 口腔牙位检查单状态：草稿可继续改牙位，已确认是本次检查的定稿（医生签完不再动）。
 */
@Getter
public enum DentalExamStatusEnum {

    DRAFT(1, "草稿"),
    CONFIRMED(2, "已确认");

    private final int code;
    private final String label;

    DentalExamStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static DentalExamStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (DentalExamStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        DentalExamStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        DentalExamStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        DentalExamStatusEnum item = fromCode(code);
        if (item != null) {
            return item.label;
        }
        return code == null ? "未知" : "未知(" + code + ")";
    }
}
