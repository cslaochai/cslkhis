package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 病室（病房）类型：按可安置床位数归档，隔离间是用途例外。
 *
 * <p>只描述房间本身，不承载「谁负责」——责任医师/责任护士是患者级关系，
 * 门牌按房间聚合展示时现算，不落在这一列。
 */
@Getter
public enum WardRoomTypeEnum {

    SINGLE(1, "单人间"),
    DOUBLE(2, "双人间"),
    TRIPLE(3, "三人间"),
    MULTI(4, "四人间及以上"),
    ISOLATION(5, "隔离间"),
    ;

    private final Integer code;
    private final String label;

    WardRoomTypeEnum(Integer code, String label) {
        this.code = code;
        this.label = label;
    }

    public static WardRoomTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (WardRoomTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    /**
     * 展示：合法→label；null/脏值→空串
     */
    public static String getLabel(Integer code) {
        WardRoomTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /**
     * 调用方自带缺省文案
     */
    public static String getLabel(Integer code, String defaultValue) {
        WardRoomTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }
}
