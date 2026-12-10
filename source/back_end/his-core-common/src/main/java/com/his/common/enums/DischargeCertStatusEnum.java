package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 出院证明状态（biz_discharge_certificate.cert_status）。
 */
@Getter
public enum DischargeCertStatusEnum {
    VALID(1, "有效"),
    VOID(2, "已作废");

    private final int code;
    private final String label;

    DischargeCertStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static DischargeCertStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (DischargeCertStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        DischargeCertStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        DischargeCertStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        DischargeCertStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}