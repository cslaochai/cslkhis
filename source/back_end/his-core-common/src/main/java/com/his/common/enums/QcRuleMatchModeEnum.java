package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 规则限定词的匹配方式（{@code biz_qc_rule_term.match_mode}）。
 *
 * <p>同一个词表既能放中文片段（"卵巢"），也能放编码段（"C53-C58"），差别只在这列。
 * 匹配逻辑收在本枚举，避免每个调用方各写一套 {@code contains}。
 */
@Getter
public enum QcRuleMatchModeEnum {

    /**
     * 子串：诊断名称包含该词
     */
    SUBSTRING(1, "子串"),

    /**
     * 前缀：诊断名称以该词开头
     */
    PREFIX(2, "前缀"),

    /**
     * 精确：诊断名称或 ICD 编码与之完全相等
     */
    EXACT(3, "精确"),

    /**
     * 编码段：ICD 编码落在该段内，如 {@code C53-C58}、单码 {@code C56}
     */
    CODE_RANGE(4, "编码段"),

    /**
     * 正则：诊断名称按正则表达式匹配
     */
    REGEX(5, "正则");

    private final int code;

    private final String label;

    QcRuleMatchModeEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static QcRuleMatchModeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (QcRuleMatchModeEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /**
     * 判定该词是否命中诊断。
     *
     * @param term          配置的匹配值（中文片段或编码段）
     * @param icdCode       ICD-10 编码（可空）
     * @param diagnosisName 诊断名称（可空）
     * @return 命中返回 true；词或诊断一侧为空时一律 false（宁可漏判，不误判）
     */
    public boolean hit(String term, String icdCode, String diagnosisName) {
        String word = term == null ? null : term.trim();
        if (StringUtils.isBlank(word)) {
            return false;
        }
        String code = icdCode == null ? null : icdCode.trim().toUpperCase();
        String name = diagnosisName == null ? null : diagnosisName.trim();
        return switch (this) {
            case SUBSTRING -> StringUtils.isNotBlank(name) && name.contains(word);
            case PREFIX -> StringUtils.isNotBlank(name) && name.startsWith(word);
            case EXACT -> word.equals(name) || word.equalsIgnoreCase(code);
            case CODE_RANGE -> inCodeRange(word, code);
            case REGEX -> StringUtils.isNotBlank(name) && name.matches(word);
        };
    }

    /**
     * 编码段判定：只比较"字母前缀 + 数字主段"，{@code C53.901} 落在 {@code C53-C58} 内。
     * 段写法容错 {@code -}、{@code ~}、{@code —}；解析不出数字主段一律不命中。
     */
    private boolean inCodeRange(String term, String code) {
        if (StringUtils.isBlank(code)) {
            return false;
        }
        String normalized = term.toUpperCase().replace("~", "-").replace("—", "-").replace("－", "-");
        int dash = normalized.indexOf('-');
        if (dash < 0) {
            return code.equals(normalized) || code.startsWith(normalized + ".") || code.startsWith(normalized + "-");
        }
        String from = normalized.substring(0, dash).trim();
        String to = normalized.substring(dash + 1).trim();
        int[] codeKey = codeKey(code);
        int[] fromKey = codeKey(from);
        int[] toKey = codeKey(to);
        if (codeKey == null || fromKey == null || toKey == null) {
            return false;
        }
        // 首字母不同属不同疾病章，不加区分会把 A 段编码算进 C 段
        if (codeKey[0] != fromKey[0]) {
            return false;
        }
        return codeKey[1] >= Math.min(fromKey[1], toKey[1]) && codeKey[1] <= Math.max(fromKey[1], toKey[1]);
    }

    /**
     * 取编码的"首字母 + 数字主段"，如 {@code C53.901} 得 {@code ['C', 53]}；解析不出返回 null。
     */
    private int[] codeKey(String code) {
        if (StringUtils.isBlank(code)) {
            return null;
        }
        String trimmed = code.trim().toUpperCase();
        if (!Character.isLetter(trimmed.charAt(0))) {
            return null;
        }
        int end = 1;
        while (end < trimmed.length() && Character.isDigit(trimmed.charAt(end))) {
            end++;
        }
        if (end == 1) {
            return null;
        }
        try {
            return new int[]{trimmed.charAt(0), Integer.parseInt(trimmed.substring(1, end))};
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        QcRuleMatchModeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        QcRuleMatchModeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        QcRuleMatchModeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
