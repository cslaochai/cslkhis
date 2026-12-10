package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 离院类型（biz_discharge_handover.handover_type）。
 */
@Getter
public enum DischargeHandoverTypeEnum {
    NORMAL(1, "普通离院"),
    TRANSFER_HOSPITAL(2, "转院"),
    TRANSFER_COMMUNITY(3, "转社区"),
    DEATH(4, "死亡");

    private final int code;
    private final String label;

    DischargeHandoverTypeEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static DischargeHandoverTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (DischargeHandoverTypeEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        DischargeHandoverTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        DischargeHandoverTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        DischargeHandoverTypeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}