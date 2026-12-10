package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 护理评估待办状态枚举（护士站「待评估」提醒用，派生值不落库）。
 */
@Getter
public enum NursingAssessmentDueStatusEnum {

    WAIT_FIRST(1, "待首评"),
    OVERDUE_FIRST(2, "首评超时"),
    WAIT_REVIEW(3, "待复评");

    private final int code;
    private final String label;

    NursingAssessmentDueStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static NursingAssessmentDueStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (NursingAssessmentDueStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        NursingAssessmentDueStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        NursingAssessmentDueStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        NursingAssessmentDueStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}