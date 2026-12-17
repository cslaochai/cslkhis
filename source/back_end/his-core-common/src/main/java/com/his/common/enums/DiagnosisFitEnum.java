package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 诊断与患者人口学特征（性别/年龄）的适配结论。
 *
 * <p>{@link #NOT_JUDGED} 不是"相符"：性别未知、年龄未知、缺出生日期导致精度不够、
 * 或规则库未铺底时都落这一档。区分两者是让调用方能决定"放行"还是"提示去补资料"，
 * 把无法判定说成相符等于用沉默冒充通过。
 */
@Getter
public enum DiagnosisFitEnum {

    /**
     * 相符：诊断与性别/年龄无冲突
     */
    MATCH(1, "相符"),

    /**
     * 性别矛盾：诊断仅适用于某一性别，与患者性别不符
     */
    GENDER_CONFLICT(2, "性别矛盾"),

    /**
     * 年龄矛盾：诊断有明确年龄适用范围，患者年龄落在范围外
     */
    AGE_CONFLICT(3, "年龄矛盾"),

    /**
     * 其他逻辑矛盾：互斥诊断同时成立、主要诊断用了症状性编码等
     */
    LOGIC_CONFLICT(4, "逻辑矛盾"),

    /**
     * 无法判定：条件不足（性别/年龄未知、精度不够、规则未配置）
     */
    NOT_JUDGED(9, "无法判定");

    private final int code;

    private final String label;

    DiagnosisFitEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static DiagnosisFitEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (DiagnosisFitEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        DiagnosisFitEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        DiagnosisFitEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        DiagnosisFitEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
