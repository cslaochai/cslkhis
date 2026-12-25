package com.his.clinical.support;

import com.his.common.util.TextUtil;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.Locale;

/**
 * ICD-10 对照码匹配器（长期处方病种目录与诊断对照共用一套判定）。
 *
 * <p>目录里的 icd_codes 是「逗号分隔的单码或同字母区间」：
 * {@code I10}、{@code I20-I25}、{@code I05-I08,I34-I37}。判定规则只有两条：
 * <ol>
 *   <li>单码：相等，或一方是另一方的细分码（I10 与 I10.1 视为同一病种）；</li>
 *   <li>区间：两端必须与诊断码同一字母系统（C00-C97 不得命中 I10），按字母后的整数序号闭区间比较。</li>
 * </ol>
 * 不做跨字母推断、不做模糊前缀（I2 不等于 I20-I25），错判会直接放行不该开的处方。
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class LongRxIcdMatcher {

    /**
     * 诊断码是否命中目录码表达式（可单码或多码逗号分隔）。
     *
     * @param icdExpr 目录码表达式，如 {@code I20-I25} 或 {@code I05-I08,I34-I37}
     * @param code    诊断 ICD-10 码，如 {@code I24.9}
     */
    public static boolean hit(String icdExpr, String code) {
        String expr = TextUtil.trimToEmpty(icdExpr).toUpperCase(Locale.ROOT);
        String target = TextUtil.trimToEmpty(code).toUpperCase(Locale.ROOT);
        if (expr.isEmpty() || target.isEmpty()) {
            return false;
        }
        for (String item : expr.split(",")) {
            if (hitSingle(item.trim(), target)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 单个码/区间表达式是否命中。
     */
    public static boolean hitSingle(String expr, String code) {
        if (expr.isEmpty() || code.isEmpty()) {
            return false;
        }
        int dash = expr.indexOf('-');
        if (dash > 0) {
            String lo = expr.substring(0, dash).trim();
            String hi = expr.substring(dash + 1).trim();
            // 区间两端必须同一字母系统，否则不猜（C00-C97 不该命中 I10）
            if (lo.isEmpty() || hi.isEmpty() || lo.charAt(0) != code.charAt(0) || hi.charAt(0) != code.charAt(0)) {
                return false;
            }
            int n = number(code);
            int loN = number(lo);
            int hiN = number(hi);
            return n >= 0 && loN >= 0 && hiN >= 0 && n >= loN && n <= hiN;
        }
        return code.equals(expr) || code.startsWith(expr + ".") || expr.startsWith(code + ".");
    }

    /**
     * 取 ICD 码的整数序号（I25.1 → 25、N18 → 18）；字母后无数字返回 -1。
     */
    public static int number(String icd) {
        int i = 0;
        while (i < icd.length() && !Character.isDigit(icd.charAt(i))) {
            i++;
        }
        int j = i;
        while (j < icd.length() && Character.isDigit(icd.charAt(j))) {
            j++;
        }
        if (j == i) {
            return -1;
        }
        try {
            return Integer.parseInt(icd.substring(i, j));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * 目录码表达式取主码：首个元素若为区间取起点码，否则取自身。
     * 无码返回空串，由调用方决定退回内部码。
     */
    public static String primaryOf(String icdExpr) {
        String expr = TextUtil.trimToEmpty(icdExpr).toUpperCase(Locale.ROOT);
        if (expr.isEmpty()) {
            return "";
        }
        String first = expr.split(",")[0].trim();
        int dash = first.indexOf('-');
        return dash > 0 ? first.substring(0, dash).trim() : first;
    }
}
