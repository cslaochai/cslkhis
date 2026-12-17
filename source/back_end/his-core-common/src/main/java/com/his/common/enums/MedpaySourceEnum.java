package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 按病种付费结算结果来源（biz_medpay_settle.source）。
 *
 * <p>同一张出院结算账单、同一分组版本会并存两行：院内按本地分组器算出来的是「预判」，
 * 医保经办机构按上传清单（4101）回执的是「核定」。两行一比就是入组一致率与金额偏差。
 */
@Getter
public enum MedpaySourceEnum {

    /**
     * 院内预判：本院分组器 + 本地费率跑出来的应付，仅供出院前预估，不能当账。
     */
    LOCAL_SIM(1, "院内预判"),

    /**
     * 医保端核定：医保经办机构分组算出的应付标准，是月度清算的依据。
     */
    INSURER(2, "医保端核定");

    private final int code;
    private final String label;

    MedpaySourceEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    /**
     * 码值转枚举，未匹配返回 null
     */
    public static MedpaySourceEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (MedpaySourceEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /**
     * 展示文案：合法→label；null/脏值→空串
     */
    public static String getLabel(Integer code) {
        MedpaySourceEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /**
     * 展示文案（调用方自带缺省）
     */
    public static String getLabel(Integer code, String defaultValue) {
        MedpaySourceEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /**
     * 异常/审计口径：脏值保留原始码值便于排查
     */
    public static String getLabelOrUnknown(Integer code) {
        MedpaySourceEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}