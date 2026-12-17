package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 设备维保责任方枚举。
 * <p>保修期内由原厂承担，脱保后签第三方维保合同或设备科自修；
 * 决定派工时找谁、以及费用由谁出。
 */
@Getter
public enum MaintainResponsibleEnum {

    ORIGINAL(1, "原厂保修"),
    THIRD_PARTY(2, "第三方维保"),
    SELF(3, "设备科自修");

    private final int code;
    private final String label;

    MaintainResponsibleEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static MaintainResponsibleEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (MaintainResponsibleEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        MaintainResponsibleEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        MaintainResponsibleEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        MaintainResponsibleEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
