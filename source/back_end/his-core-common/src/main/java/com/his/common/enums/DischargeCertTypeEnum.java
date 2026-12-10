package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 出院证明类型（biz_discharge_certificate.cert_type）。
 */
@Getter
public enum DischargeCertTypeEnum {
    DIAGNOSIS(1, "诊断证明"),
    DISCHARGE(2, "出院证"),
    REST(3, "休息证明");

    private final int code;
    private final String label;

    DischargeCertTypeEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static DischargeCertTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (DischargeCertTypeEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        DischargeCertTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        DischargeCertTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        DischargeCertTypeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}