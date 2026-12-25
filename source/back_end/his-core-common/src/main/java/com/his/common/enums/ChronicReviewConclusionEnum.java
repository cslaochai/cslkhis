package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 慢病档案复审结论（一次复审必须落一个结论）。
 *
 * <p>续期 = 顺延档案有效期；终止长处方 = 档案留着、只停该病种长处方资格（湘卫医发〔2024〕1 号第二十二条）；
 * 作废档案 = 档案本身不该存在（误建/重复/诊断录错/死亡），退出在管台账。
 */
@Getter
public enum ChronicReviewConclusionEnum {

    RENEW(1, "续期"),
    STOP_LONG_RX(2, "终止长处方"),
    CANCEL_RECORD(3, "作废档案");

    private final int code;
    private final String label;

    ChronicReviewConclusionEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static ChronicReviewConclusionEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (ChronicReviewConclusionEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        ChronicReviewConclusionEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        ChronicReviewConclusionEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        ChronicReviewConclusionEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
