package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 治疗申请缴费状态枚举（biz_treatment_apply.pay_status）
 *
 * <p>门诊处置是收费前置：接诊医生开单只生成「待缴费」，收费成功后才允许治疗室执行。
 * 与 {@link BillingStatusEnum} 不是一回事：那个是某一次执行有没有记上账，这个是这张处置单收没收到钱。
 */
@Getter
public enum TreatmentApplyPayStatusEnum {

    UNPAID(0, "待缴费"),
    PAID(1, "已缴费");

    private final int code;
    private final String label;

    TreatmentApplyPayStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TreatmentApplyPayStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (TreatmentApplyPayStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        TreatmentApplyPayStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        TreatmentApplyPayStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        TreatmentApplyPayStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}