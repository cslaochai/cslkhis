package com.his.clinical.support;

import com.his.common.util.TextUtil;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 长期处方开具的准入口径（职称 + 疾病相关专业）。
 *
 * <p>依据《长期处方管理规范（试行）》（国卫办医发〔2021〕8 号）及其政策解读，不是产品自选：
 * <ol>
 *   <li><b>首次</b>长期处方：二级以上医疗机构中<b>具有与疾病相关专业</b>的
 *       <b>中级以上专业技术职务任职资格</b>的医师开具（基层机构同为主级以上）。</li>
 *   <li><b>再次</b>开具：二级以上医疗机构疾病相关专业医师即可，<b>不再卡中级</b>。</li>
 * </ol>
 *
 * <p>所以这里只服务于「首次长处方」这一关：{@code upsert/review}（建档、续档）是随访管理动作，
 * 规范没有对建档设职称门槛，慢病专员、公卫医师、护士都能建。
 *
 * <p>与 {@link com.his.common.support.EmpTitleCode#SENIOR} 的区别：SENIOR 是「上级医师」口径（副高起，
 * 用于病危审签），这里是「中级起」口径，两者不能互相替代。
 *
 * <p>科目码统一按<b>去点</b>比较：{@code sys_department.subject_code} 存 {@code 0304}，
 * 科目名录存 {@code 03.04}，历史数据两种写法都有，比较前一律 {@link #normSubject}。
 * 科室未维护科目（空白）时<b>放行</b>——未配置不参与限制，否则整院开不出首张长处方。
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ChronicEnrollScope {

    /**
     * 可开具「首次」长期处方的职称：201 主治（主管）医师 / 301 副主任医师 / 401 主任医师。
     * 药、护、技系列（2xx~5xx 非医师档）不在内。
     */
    public static final Set<String> PRESCRIBER_TITLES = Set.of("201", "301", "401");

    /**
     * 病种 → 允许的诊疗科目（去点格式）。
     *
     * <p>{@code 03} 是内科总科目（部分医院医生直接挂内科）、{@code 02} 全科、{@code 20} 急诊：
     * 全科与急诊放行的是「首诊发现、转专科随访」的常见慢病，与真实医院一致。
     * 未列出的病种不限制（空集合 = 放行），新增病种请按专科归属补齐。
     */
    private static final Map<String, Set<String>> DISEASE_SUBJECTS = build();

    private static Map<String, Set<String>> build() {
        Map<String, Set<String>> m = new LinkedHashMap<>();
        // 心血管
        m.put("I10", Set.of("0304", "03", "02", "20"));
        m.put("I25.1", Set.of("0304", "03"));
        // 内分泌代谢
        m.put("E11", Set.of("0307", "03", "02", "20"));
        m.put("E10", Set.of("0307", "03"));
        m.put("E03.9", Set.of("0307", "03"));
        m.put("E78.5", Set.of("0304", "0307", "03", "02", "20"));
        // 呼吸
        m.put("J44.9", Set.of("0301", "03", "02"));
        m.put("J45", Set.of("0301", "03", "02", "20"));
        // 肾脏
        m.put("N18.9", Set.of("0306", "03"));
        // 神经
        m.put("I69.3", Set.of("0303", "03"));
        // 消化与感染
        m.put("K74.6", Set.of("0302", "03"));
        m.put("B18.1", Set.of("0302", "16"));
        // 风湿与骨
        m.put("M06.9", Set.of("0308", "03"));
        m.put("M81.9", Set.of("0308", "0403", "03"));
        // 精神
        m.put("F20", Set.of("15"));
        // 泌尿
        m.put("N40", Set.of("0404"));
        // 肿瘤
        m.put("Z51.1", Set.of("19"));
        return Map.copyOf(m);
    }

    /**
     * 科目码归一：去空白、去点、转大写。空白返回空串。
     */
    public static String normSubject(String subjectCode) {
        if (!TextUtil.hasText(subjectCode)) {
            return "";
        }
        return subjectCode.trim().replace(".", "").toUpperCase(Locale.ROOT);
    }

    /**
     * 职称码是否达到「首次长期处方」门槛（中级及以上）。
     */
    public static boolean titleAllows(String titleCode) {
        return TextUtil.hasText(titleCode) && PRESCRIBER_TITLES.contains(titleCode.trim());
    }

    /**
     * 病种是否属于该科目的常规范围。
     *
     * @param diseaseCode 病种 ICD-10（大小写不敏感）
     * @param subjectCode 科室诊疗科目（带不带点均可）
     * @return 科目空白、病种未配置归属时一律 true（不限制）；配置了归属就按集合判
     */
    public static boolean subjectAllows(String diseaseCode, String subjectCode) {
        String subj = normSubject(subjectCode);
        if (subj.isEmpty()) {
            return true;
        }
        Set<String> allowed = allowedSubjects(diseaseCode);
        return allowed.isEmpty() || allowed.contains(subj);
    }

    /**
     * 该病种允许的科目集合；未配置返回空集合（表示不限制）。
     */
    public static Set<String> allowedSubjects(String diseaseCode) {
        if (!TextUtil.hasText(diseaseCode)) {
            return Set.of();
        }
        return DISEASE_SUBJECTS.getOrDefault(diseaseCode.trim().toUpperCase(Locale.ROOT), Set.of());
    }

    /**
     * 该科目可常规开具长处方的病种清单（用于前端病种下拉标注「本科室常规」）。
     * 科目空白时返回全部病种——与 {@link #subjectAllows} 的放行口径保持一致。
     */
    public static List<String> diseasesOfSubject(String subjectCode) {
        String subj = normSubject(subjectCode);
        if (subj.isEmpty()) {
            return List.copyOf(DISEASE_SUBJECTS.keySet());
        }
        return DISEASE_SUBJECTS.entrySet().stream()
                .filter(e -> e.getValue().contains(subj))
                .map(Map.Entry::getKey)
                .toList();
    }
}
