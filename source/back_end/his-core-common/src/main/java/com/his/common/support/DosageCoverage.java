package com.his.common.support;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 长处方「药量能撑几天」换算。
 *
 * <p>只用库里已有的两列回答一个问题：这个处方数量按药品规格算，够吃几天？
 * 规格串（sys_drug.specification）本库写法统一为「每最小单位强度 * 每包装数量单位」，
 * 如 {@code 0.5g*20片}、{@code 0.25g*24粒}、{@code 10mg*24片}；
 * 单次剂量列（biz_prescription_detail.single_dosage）可能写 {@code 0.5g}（按重量/容量）
 * 也可能写 {@code 1片}（按个数），两种口径都要能算。
 *
 * <p><b>算不出就返回 null，调用方按「无法判断」放过。</b> 规格在本库没有强制标准化
 * （还有 {@code 5ml:0.1g}、{@code 100ml/瓶} 这类写法），宁可漏拦一单，
 * 也不能因为一段特殊规格把正常处方卡死——这是「药量校验」唯一可接受的失败方向。
 */
public final class DosageCoverage {

    private DosageCoverage() {
    }

    /**
     * 个数类单位：单次剂量按个数填时与包装数量同量纲，直接相除即可
     */
    private static final String COUNT_UNITS = "片粒袋支丸枚贴喷滴";

    /**
     * 重量/容量换算到基准单位（重量统一到 mg，容量统一到 ml）。
     * 两个维度不能互算，靠 {@link #dimension(String)} 先判维度。
     */
    private static final Map<String, BigDecimal> TO_BASE = Map.of(
            "g", new BigDecimal("1000"),
            "mg", BigDecimal.ONE,
            "ug", new BigDecimal("0.001"),
            "ml", BigDecimal.ONE
    );

    /**
     * 规格：强度 + 可选单位 + 分隔符 + 包装数量 + 个数单位。
     * 分隔符吃到 * × x X 四种写法（历史数据混着写）
     */
    private static final Pattern SPEC = Pattern.compile(
            "(\\d+(?:\\.\\d+)?)\\s*([a-zA-Zμ]+)?\\s*[*×xX]\\s*(\\d+)\\s*([" + COUNT_UNITS + "])");

    /**
     * 单次剂量：数值 + 可选单位
     */
    private static final Pattern AMOUNT = Pattern.compile(
            "^\\s*(\\d+(?:\\.\\d+)?)\\s*([a-zA-Zμ]+|[" + COUNT_UNITS + "])?");

    /**
     * 中文频次：每日/每天/一日 + 次数（阿拉伯或中文数字）
     */
    private static final Pattern TIMES_CN = Pattern.compile(
            "(?:每日|每天|一日|1日)\\s*([0-9一二三四五六七八九十两]+)\\s*(?:次|剂|回|片|粒)");

    /**
     * 英文简写频次
     */
    private static final Map<String, Integer> TIMES_LATIN = Map.of(
            "qd", 1, "bid", 2, "tid", 3, "qid", 4
    );

    /**
     * 每 N 小时一次：q8h → 3 次/日
     */
    private static final Pattern TIMES_QNH = Pattern.compile("q\\s*(\\d{1,2})\\s*h");

    /**
     * 中文数字（只到十：频次不会更高，超过十的写法交给「解析不出就放过」）
     */
    private static Integer cnDigit(char c) {
        return switch (c) {
            case '一' -> 1;
            case '二', '两' -> 2;
            case '三' -> 3;
            case '四' -> 4;
            case '五' -> 5;
            case '六' -> 6;
            case '七' -> 7;
            case '八' -> 8;
            case '九' -> 9;
            case '十' -> 10;
            default -> null;
        };
    }

    /**
     * 规格解析结果：每最小单位强度 + 每包装含多少个最小单位
     *
     * @param strength     每片/粒/支的含量（如 0.5g 的 0.5），无单位写法时为 null
     * @param strengthUnit 含量单位（g/mg/ml），无单位时为 null
     * @param count        每包装数量（如 20 片/盒）
     * @param countUnit    包装内的个数单位（片/粒/支…）
     */
    public record Spec(BigDecimal strength, String strengthUnit, int count, String countUnit) {
    }

    /**
     * 单次剂量解析结果
     */
    public record Amount(BigDecimal value, String unit) {
    }

    /**
     * 这个数量按规格够用几天；无法判断时返回 null（调用方必须放过，不能当成 0 天）。
     *
     * @param quantity      处方数量（按包装单位，如盒），与库存/收费同一口径
     * @param singleDosage  单次剂量原文，如 {@code 0.5g}、{@code 1片}
     * @param frequency     用药频次原文，如 {@code 一日三次}、{@code bid}
     * @param specification 药品规格原文，如 {@code 0.5g*20片}
     * @return 向下取整的天数；任一项解析不出返回 null
     */
    public static Integer coveredDays(BigDecimal quantity, String singleDosage, String frequency,
                                      String specification) {
        if (quantity == null || quantity.signum() <= 0) {
            return null;
        }
        Spec spec = parseSpec(specification);
        if (spec == null) {
            return null;
        }
        Integer times = timesPerDay(frequency);
        if (times == null || times <= 0) {
            return null;
        }
        Amount dose = parseAmount(singleDosage);
        if (dose == null || dose.value().signum() <= 0) {
            return null;
        }
        BigDecimal perPack;
        BigDecimal perDose;
        if (isCountUnit(dose.unit())) {
            // 单次剂量按个数填：包装 20 片，每次 1 片（片/粒混写一律按个数处理，
            // 医生在胶囊上写成「1片」是常态，不能因为一个字不同就整单跳过校验）
            perPack = BigDecimal.valueOf(spec.count());
            perDose = dose.value();
        } else {
            // 单次剂量按含量填：必须同维度（重量对重量、容量对容量）才有意义
            String doseDim = dimension(dose.unit());
            String strengthDim = dimension(spec.strengthUnit());
            if (doseDim == null || !doseDim.equals(strengthDim) || spec.strength() == null) {
                return null;
            }
            BigDecimal strengthBase = spec.strength().multiply(TO_BASE.get(norm(spec.strengthUnit())));
            BigDecimal doseBase = dose.value().multiply(TO_BASE.get(norm(dose.unit())));
            perPack = strengthBase.multiply(BigDecimal.valueOf(spec.count()));
            perDose = doseBase;
        }
        BigDecimal perDay = perDose.multiply(BigDecimal.valueOf(times));
        if (perDay.signum() <= 0) {
            return null;
        }
        BigDecimal total = quantity.multiply(perPack);
        return total.divide(perDay, 0, RoundingMode.DOWN).intValue();
    }

    /**
     * 规格解析；不是「强度*数量单位」结构的一律返回 null（如 5ml:0.1g、100ml/瓶）
     */
    public static Spec parseSpec(String specification) {
        if (specification == null || specification.isBlank()) {
            return null;
        }
        Matcher m = SPEC.matcher(specification);
        if (!m.find()) {
            return null;
        }
        BigDecimal strength;
        try {
            strength = new BigDecimal(m.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
        String unit = m.group(2) == null ? null : norm(m.group(2));
        // 单位必须是认识的含量单位，否则强度没有意义（如 "24片*3板"）
        if (unit != null && !TO_BASE.containsKey(unit)) {
            return null;
        }
        int count;
        try {
            count = Integer.parseInt(m.group(3));
        } catch (NumberFormatException e) {
            return null;
        }
        return count > 0 ? new Spec(strength, unit, count, m.group(4)) : null;
    }

    /**
     * 单次剂量解析；没有数字就返回 null（「半片」「适量」这类不猜）
     */
    public static Amount parseAmount(String dosage) {
        if (dosage == null || dosage.isBlank()) {
            return null;
        }
        Matcher m = AMOUNT.matcher(dosage);
        if (!m.find()) {
            return null;
        }
        BigDecimal value;
        try {
            value = new BigDecimal(m.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
        String unit = m.group(2) == null ? null : norm(m.group(2));
        return new Amount(value, unit);
    }

    /**
     * 每日次数：先认英文简写，再认 qNh，最后认中文「一日三次」。
     * 解析不出返回 null（「必要时」「临时」都属于不按日规律服用，不该套长处方天数）
     */
    public static Integer timesPerDay(String frequency) {
        if (frequency == null || frequency.isBlank()) {
            return null;
        }
        String text = frequency.trim().toLowerCase(Locale.ROOT);
        Integer latin = TIMES_LATIN.get(text);
        if (latin != null) {
            return latin;
        }
        Matcher qnh = TIMES_QNH.matcher(text);
        if (qnh.find()) {
            int hours = Integer.parseInt(qnh.group(1));
            return hours > 0 ? Math.max(1, 24 / hours) : null;
        }
        Matcher cn = TIMES_CN.matcher(text);
        if (cn.find()) {
            return firstDigit(cn.group(1));
        }
        return null;
    }

    /**
     * 是否个数类单位（片/粒/支…）：这类单位之间不区分具体字形，统一按「个」计
     */
    private static boolean isCountUnit(String unit) {
        return unit != null && unit.length() == 1 && COUNT_UNITS.contains(unit);
    }

    /**
     * 维度：重量 / 容量。不同维度不能互换，跨维度一律放弃换算
     */
    private static String dimension(String unit) {
        if (unit == null) {
            return null;
        }
        String n = norm(unit);
        return switch (n) {
            case "g", "mg", "ug" -> "weight";
            case "ml" -> "volume";
            default -> null;
        };
    }

    /**
     * 单位归一：大小写、全角、中文单位都收成 TO_BASE 的键
     */
    private static String norm(String unit) {
        if (unit == null) {
            return null;
        }
        return unit.trim().toLowerCase(Locale.ROOT)
                .replace("毫克", "mg")
                .replace("微克", "ug")
                .replace("克", "g")
                .replace("毫升", "ml")
                .replace("μ", "u");
    }

    /**
     * 「1」「三」「十」都取首个数字；取不到返回 null
     */
    private static Integer firstDigit(String token) {
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (c >= '0' && c <= '9') {
                return c - '0';
            }
            Integer cn = cnDigit(c);
            if (cn != null) {
                return cn;
            }
        }
        return null;
    }
}
