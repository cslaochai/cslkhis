package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 牙列枚举：同一张牙位图，恒牙（FDI 11–48）与乳牙（FDI 51–85）的牙位与颗数都不同，
 * 必须显式声明，不能靠牙位编码前缀去猜（51–85 与 11–48 的奇偶规则也不一致）。
 */
@Getter
public enum DentalDentitionEnum {

    PERMANENT(1, "恒牙"),
    PRIMARY(2, "乳牙");

    private final int code;
    private final String label;

    DentalDentitionEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static DentalDentitionEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (DentalDentitionEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        DentalDentitionEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        DentalDentitionEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        DentalDentitionEnum item = fromCode(code);
        if (item != null) {
            return item.label;
        }
        return code == null ? "未知" : "未知(" + code + ")";
    }
}
