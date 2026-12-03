package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 院内位置类别（导诊台问路速查用）。
 */
@Getter
public enum FrontDeskLocationTypeEnum {

    DEPT(1, "临床科室"),
    EXAM(2, "检查/检验"),
    WINDOW(3, "收费/服务窗口"),
    PHARMACY(4, "药房"),
    WARD(5, "病区"),
    OTHER(6, "其他");

    private final int code;
    private final String label;

    FrontDeskLocationTypeEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static FrontDeskLocationTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (FrontDeskLocationTypeEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /** 展示：合法→label；null/脏值→空串 */
    public static String getLabel(Integer code) {
        FrontDeskLocationTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }
}
