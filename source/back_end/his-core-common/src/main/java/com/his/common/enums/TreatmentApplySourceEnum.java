package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 治疗申请开单来源枚举（biz_treatment_apply.source）
 *
 * <p>真实医院的处置单由接诊医生开；护士只能「代录」，且必须在单子上留来源标记，
 * 否则审计看不出这张收费单是谁的意志，等于执行科室自己创收。
 */
@Getter
public enum TreatmentApplySourceEnum {

    DOCTOR(1, "医生申请"),
    STATION(2, "治疗室代录");

    private final int code;
    private final String label;

    TreatmentApplySourceEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TreatmentApplySourceEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (TreatmentApplySourceEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        TreatmentApplySourceEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        TreatmentApplySourceEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        TreatmentApplySourceEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}