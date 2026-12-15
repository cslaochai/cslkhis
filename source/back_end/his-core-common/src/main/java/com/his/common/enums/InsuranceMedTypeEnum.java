package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 医保医疗类别（国标报文 med_type：2001 待遇检查、2201 门诊挂号、2301 住院登记、2303/2304 住院结算共用）。
 *
 * <p>码值是国标字符串（11/14/21），不是库里的 0/1 计数，比较一律走 {@code equals}。
 *
 * <p>为什么要有这个枚举：待遇结论文案（「普通住院待遇正常（本地参保）」）原来靠一个
 * private switch 把 medType 翻成中文，码值散落在 4 个调用点（住院登记、门诊/住院结算、补结算）。
 * 国标再加一个医疗类别时，switch 与散落的字面量必然有一套漏改，患者看到的就是「医疗类别xx」。
 */
@Getter
public enum InsuranceMedTypeEnum {

    OUTPATIENT("11", "普通门诊"),
    CHRONIC("14", "门诊慢特病"),
    INPATIENT("21", "普通住院");

    /**
     * 国标 med_type 码值（落报文原文）
     */
    private final String code;

    /**
     * 展示文案（拼待遇结论用）
     */
    private final String label;

    InsuranceMedTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static InsuranceMedTypeEnum fromCode(String code) {
        if (null == code) {
            return null;
        }
        for (InsuranceMedTypeEnum item : values()) {
            if (code.equals(item.code)) {
                return item;
            }
        }
        return null;
    }

    /**
     * 展示：合法码值→label；null/未纳入的码值→空串
     */
    public static String getLabel(String code) {
        InsuranceMedTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /**
     * 调用方自带缺省文案（待遇结论里用「本次就医」，避免出现空白的「待遇正常」）
     */
    public static String getLabel(String code, String defaultValue) {
        InsuranceMedTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /**
     * 异常/审计：null/未纳入的码值→未知(n)，保留原始码值便于排查
     */
    public static String getLabelOrUnknown(String code) {
        InsuranceMedTypeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
