package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 手术申请审批结论（{@code biz_operation_approval.approve_result}）。
 */
@Getter
public enum OperationApproveResultEnum {
    /** 通过 */
    PASS(1, "通过"),
    /** 驳回（必须写意见，占位随之释放） */
    REJECT(2, "驳回");

    private final int code;
    private final String label;

    OperationApproveResultEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static OperationApproveResultEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (OperationApproveResultEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /** 展示：合法→label；null/脏值→空串 */
    public static String getLabel(Integer code) {
        OperationApproveResultEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /** 调用方自带缺省文案 */
    public static String getLabel(Integer code, String defaultValue) {
        OperationApproveResultEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /** 异常/审计：保留原始码值便于排查 */
    public static String getLabelOrUnknown(Integer code) {
        OperationApproveResultEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
