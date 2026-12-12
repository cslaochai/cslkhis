package com.his.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 急诊分诊意识状态码值（MEWS 五项之一）。
 *
 * <p>码值口径来自 WS/T 810—2022《基层医疗卫生机构急重患者判断及转诊技术标准》
 * 表 1「意识」维度：清楚 / 对声音有反应 / 对疼痛有反应 / 无反应（AVPU 四档）。
 *
 * <p><b>为什么分值写在枚举上</b>：MEWS 的 AVPU 分值恒为 A=0/V=1/P=2/U=3，
 * 原先由 {@code EmergencyMewsRules} 用 {@code code - 1} 推算——码值恰好等于分值加一，
 * 于是任何一次插档/调序都会让后面所有档的分值整体错位且不报错。改由每档显式声明分值后，
 * 新增档位必须自己填分，编译器挡在编译期，评分表也不会被隐式改动。
 * 分值只描述本档，不参与区间判定（体征那几项的区间切片仍在 {@code EmergencyMewsRules}）。
 */
@Getter
@AllArgsConstructor
public enum EmergencyConsciousnessEnum {

    /**
     * 1-清楚（MEWS 0 分）
     */
    CLEAR(1, "清楚", 0),

    /**
     * 2-对声音有反应（MEWS 1 分）
     */
    VOICE(2, "对声音有反应", 1),

    /**
     * 3-对疼痛有反应（MEWS 2 分）
     */
    PAIN(3, "对疼痛有反应", 2),

    /**
     * 4-无反应（MEWS 3 分）
     */
    UNRESPONSIVE(4, "无反应", 3);

    /**
     * 意识码值
     */
    private final int code;

    /**
     * 意识文案
     */
    private final String label;

    /**
     * 本档在 MEWS「意识」项的分值（0~3）
     */
    private final int mewsScore;

    public static EmergencyConsciousnessEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (EmergencyConsciousnessEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static boolean isValid(Integer code) {
        return fromCode(code) != null;
    }

    /**
     * 展示口径：脏码值出空串；null 出「未采」（意识是 MEWS 必采项，缺项必须显式说出来，
     * 不能悄悄按 0 分算完还不告诉分诊台）
     */
    public static String getLabel(Integer code) {
        if (null == code) {
            return "未采";
        }
        EmergencyConsciousnessEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }
}
