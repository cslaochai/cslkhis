package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 器械包送达方式（码值口径 = biz_cssd_demand.delivery_type 列注释）。
 *
 * <p>真实医院从供应室到手术间有物流机器人、气动物流、护工三种走法，系统只记「怎么送的、什么时候到的」，
 * 不控制运输设备 —— 机器人调度归设备侧，HIS 只做交接留痕。
 */
@Getter
public enum CssdDeliveryTypeEnum {

    MANUAL(1, "人工送达"),
    ROBOT(2, "机器人送达"),
    PNEUMATIC(3, "气动物流");

    private final int code;
    private final String label;

    CssdDeliveryTypeEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static CssdDeliveryTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (CssdDeliveryTypeEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        CssdDeliveryTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        CssdDeliveryTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        CssdDeliveryTypeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
