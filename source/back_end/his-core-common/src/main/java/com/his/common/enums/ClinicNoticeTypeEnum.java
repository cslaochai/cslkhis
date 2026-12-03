package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 导诊台今日出诊公告类型（只对外展示「停了」和「换人了」两类事实）。
 */
@Getter
public enum ClinicNoticeTypeEnum {

    STOP(1, "停诊"),

    REPLACE(2, "换诊");

    private final int code;
    private final String label;

    ClinicNoticeTypeEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static ClinicNoticeTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (ClinicNoticeTypeEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        ClinicNoticeTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }
}
