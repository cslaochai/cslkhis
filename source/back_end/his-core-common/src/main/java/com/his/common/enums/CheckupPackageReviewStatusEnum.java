package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 体检套餐定价审核状态枚举（状态机）。
 *
 * <pre>
 *         提交审核              审批通过
 *  草稿(0) ────────▶ 待审核(1) ────────▶ 已生效(2)
 *    ▲  ▲                  │                │
 *    │  └── 编辑回草稿 ◀────┘ 驳回(3)        │ 编辑改价
 *    │             │                        │
 *    └─────────────┴────────────────────────┘
 * </pre>
 *
 * 与套餐启停（his_enable_status）正交：只有「已生效 + 启用」的套餐才能用于体检登记。
 */
@Getter
public enum CheckupPackageReviewStatusEnum {

    DRAFT(0, "草稿"),
    PENDING(1, "待审核"),
    EFFECTIVE(2, "已生效"),
    REJECTED(3, "已驳回");

    private final int code;
    private final String label;

    CheckupPackageReviewStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static CheckupPackageReviewStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (CheckupPackageReviewStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        CheckupPackageReviewStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        CheckupPackageReviewStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        CheckupPackageReviewStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
