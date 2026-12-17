package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 设备维保派工单状态枚举。
 * <p>待派工 → 已派工 → 已完成；派错或设备停用走已作废。
 */
@Getter
public enum MaintainOrderStatusEnum {

    TO_ASSIGN(1, "待派工"),
    ASSIGNED(2, "已派工"),
    FINISHED(3, "已完成"),
    VOIDED(4, "已作废");

    private final int code;
    private final String label;

    MaintainOrderStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static MaintainOrderStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (MaintainOrderStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        MaintainOrderStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        MaintainOrderStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        MaintainOrderStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
