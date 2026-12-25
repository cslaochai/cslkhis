package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 慢特病待遇申请来源（1-医生申请 2-窗口受理）。
 */
@Getter
public enum YbChronicApplySourceEnum {

    DOCTOR(1, "医生申请"),
    WINDOW(2, "窗口受理");

    private final int code;
    private final String label;

    YbChronicApplySourceEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static YbChronicApplySourceEnum fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (YbChronicApplySourceEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        YbChronicApplySourceEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }
}
