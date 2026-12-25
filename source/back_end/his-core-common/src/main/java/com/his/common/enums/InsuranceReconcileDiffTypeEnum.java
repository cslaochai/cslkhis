package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 医保对账差异类型（码值口径见 biz_insurance_reconcile_diff.diff_type 列注释）。
 */
@Getter
public enum InsuranceReconcileDiffTypeEnum {

    LOCAL_ONLY(1, "本地有医保侧无"),
    AMOUNT_MISMATCH(2, "金额不符"),
    REMOTE_ONLY(3, "医保侧多出"),
    SUM_MISMATCH(4, "总账与明细不符"),
    /** 本地开了单、医保也回了盘，只是本地账单状态没推进（漏销账），不是缺单 */
    LOCAL_UNSETTLED(5, "本地未销账");

    private final Integer code;
    private final String desc;

    InsuranceReconcileDiffTypeEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static InsuranceReconcileDiffTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (InsuranceReconcileDiffTypeEnum item : values()) {
            if (code.equals(item.code)) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串
    public static String getLabel(Integer code) {
        InsuranceReconcileDiffTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.desc;
    }

    public static String getLabel(Integer code, String defaultValue) {
        InsuranceReconcileDiffTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.desc;
    }

    public static String getLabelOrUnknown(Integer code) {
        InsuranceReconcileDiffTypeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.desc;
    }
}
