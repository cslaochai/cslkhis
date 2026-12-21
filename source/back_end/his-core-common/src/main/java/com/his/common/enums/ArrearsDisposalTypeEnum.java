package com.his.common.enums;

import org.apache.commons.lang3.StringUtils;

/**
 * 欠费处置方式枚举（落在欠费处置申请单的处置方式列）。
 *
 * <p>区别只在于这笔欠费最后由谁的钱平掉：
 * 挂账＝仍算患者应收、只是从欠费榜摘出来等日后追缴；
 * 疾病应急救助基金＝国家专项支付（需医务科核身份与临床合理性）；
 * 院内减免＝医院自己承担成本（需财务科核金额）。
 */
public enum ArrearsDisposalTypeEnum {

    WRITE_OFF(1, "挂账待追缴"),
    EMERGENCY_FUND(2, "疾病应急救助基金"),
    HOSPITAL_WAIVER(3, "院内减免");

    private final Integer code;
    private final String label;

    ArrearsDisposalTypeEnum(Integer code, String label) {
        this.code = code;
        this.label = label;
    }

    public Integer getCode() {
        return code;
    }

    /**
     * 展示：合法→文案；null/脏值→空串，绝不返回 null
     */
    public static String getLabel(Integer code) {
        ArrearsDisposalTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        ArrearsDisposalTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /**
     * 异常/审计口径：null/脏值→未知(n)，保留原始码值便于排查
     */
    public static String getLabelOrUnknown(Integer code) {
        ArrearsDisposalTypeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }

    public static ArrearsDisposalTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (ArrearsDisposalTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
