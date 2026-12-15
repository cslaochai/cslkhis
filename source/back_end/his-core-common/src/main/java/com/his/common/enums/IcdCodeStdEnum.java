package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * ICD 编码口径：同一张码表里同时收「医保版贯标码」与院内历史缩写码，用本列区分。
 */
@Getter
public enum IcdCodeStdEnum {

    /**
     * 历史缩写码：院内沿用的旧编码，医保上传前要靠对照表转换
     */
    LEGACY(0, "历史缩写码"),

    /**
     * 医保版贯标码：医保结算清单与病案首页上传用的标准码
     */
    INSURANCE(1, "医保版贯标码");

    private final int code;

    private final String label;

    IcdCodeStdEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static IcdCodeStdEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (IcdCodeStdEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /**
     * 展示：合法→label；null/脏值→空串，绝不返回 null
     */
    public static String getLabel(Integer code) {
        IcdCodeStdEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /**
     * 调用方自带缺省文案
     */
    public static String getLabel(Integer code, String defaultValue) {
        IcdCodeStdEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /**
     * 异常/审计：null/脏值→未知(n)，保留原始码值便于排查
     */
    public static String getLabelOrUnknown(Integer code) {
        IcdCodeStdEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
