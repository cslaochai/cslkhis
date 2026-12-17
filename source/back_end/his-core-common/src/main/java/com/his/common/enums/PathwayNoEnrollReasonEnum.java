package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 临床路径不入径原因类型枚举（一次住院未入径时登记，用于统计不入径率）
 */
@Getter
public enum PathwayNoEnrollReasonEnum {

    NOT_ELIGIBLE(1, "不符合准入标准"),
    PATIENT_REFUSED(2, "患者拒绝"),
    COMORBIDITY(3, "合并症/禁忌"),
    ECONOMIC(4, "费用/经济原因"),
    OTHER(5, "其他");

    private final int code;
    private final String label;

    PathwayNoEnrollReasonEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PathwayNoEnrollReasonEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (PathwayNoEnrollReasonEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        PathwayNoEnrollReasonEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        PathwayNoEnrollReasonEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        PathwayNoEnrollReasonEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}