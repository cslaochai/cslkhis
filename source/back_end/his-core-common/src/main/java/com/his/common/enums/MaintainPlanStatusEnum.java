package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 设备维保计划状态枚举（年度计划行：待执行 → 已派工 → 已完成）。
 */
@Getter
public enum MaintainPlanStatusEnum {

    PENDING(1, "待执行"),
    ASSIGNED(2, "已派工"),
    FINISHED(3, "已完成"),
    CANCELED(4, "已取消");

    private final int code;
    private final String label;

    MaintainPlanStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static MaintainPlanStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (MaintainPlanStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        MaintainPlanStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        MaintainPlanStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        MaintainPlanStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
