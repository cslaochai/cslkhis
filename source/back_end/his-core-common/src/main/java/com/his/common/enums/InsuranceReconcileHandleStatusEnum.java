package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 医保对账差异处理状态（码值口径见 biz_insurance_reconcile_diff.handle_status 列注释）。
 * 4-已消除 由系统自动置：下一轮对账该笔差异不再复现即视为已补平。
 */
@Getter
public enum InsuranceReconcileHandleStatusEnum {

    PENDING(0, "待处理"),
    REPOSTED(1, "已补传"),
    REVERSED(2, "已冲正"),
    IGNORED(3, "无需处理"),
    RESOLVED(4, "已消除");

    private final Integer code;
    private final String desc;

    InsuranceReconcileHandleStatusEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static InsuranceReconcileHandleStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (InsuranceReconcileHandleStatusEnum item : values()) {
            if (code.equals(item.code)) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串
    public static String getLabel(Integer code) {
        InsuranceReconcileHandleStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.desc;
    }

    public static String getLabel(Integer code, String defaultValue) {
        InsuranceReconcileHandleStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.desc;
    }

    public static String getLabelOrUnknown(Integer code) {
        InsuranceReconcileHandleStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.desc;
    }

    /**
     * 人工可置的处理结论（待处理/已消除 是系统态，不由人工选）
     */
    public static boolean isManualCode(Integer code) {
        return REPOSTED.code.equals(code) || REVERSED.code.equals(code) || IGNORED.code.equals(code);
    }
}
