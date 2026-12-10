package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 出院交接状态（biz_discharge_handover.handover_status）。
 */
@Getter
public enum DischargeHandoverStatusEnum {
    PENDING(1, "待交接"),
    DONE(2, "已完成");

    private final int code;
    private final String label;

    DischargeHandoverStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static DischargeHandoverStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (DischargeHandoverStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        DischargeHandoverStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        DischargeHandoverStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        DischargeHandoverStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}