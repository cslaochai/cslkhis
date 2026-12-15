package com.his.common.enums;

import org.apache.commons.lang3.StringUtils;

/**
 * 价格属性枚举：一个项目的价格「谁说了算」。
 *
 * <p>这一列决定了院内能不能自己改价，不是描述性字段：
 * <ul>
 *   <li>政府指导价：省医保局定基准、统筹区浮动执行，医院只能在区间内申报执行价，超出必须报批；</li>
 *   <li>市场调节价：医院自主定价，但必须先备案、再公示，公示期满才能对外执行；</li>
 *   <li>试行价：新增项目立项后的 1~2 年试行期，医院自主定价并备案，期满转正式价。</li>
 * </ul>
 */
public enum PriceTypeEnum {

    GOVERNMENT_GUIDE(1, "政府指导价"),
    MARKET_REGULATED(2, "市场调节价"),
    TRIAL(3, "试行价");

    private final Integer code;
    private final String desc;

    PriceTypeEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public Integer getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static PriceTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (PriceTypeEnum item : values()) {
            if (code.equals(item.code)) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        PriceTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.desc;
    }

    public static String getLabel(Integer code, String defaultValue) {
        PriceTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.desc;
    }

    public static String getLabelOrUnknown(Integer code) {
        PriceTypeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.desc;
    }
}