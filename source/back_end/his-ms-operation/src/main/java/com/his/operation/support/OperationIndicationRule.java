package com.his.operation.support;

import com.his.common.util.TextUtil;
import com.his.operation.entity.BizQcRule;
import com.his.operation.entity.BizQcRuleTerm;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 术式适应证与年龄适配规则（手术侧的"这个术式该不该开"判定）。
 *
 * <p>与性别规则（{@link OperationGenderRule}）分开两条编码，因为语义完全不同：
 * 性别规则是"这个术式只给某一性别做"（词本身有性别属性），适应证规则是"这个术式必须先有某个诊断"
 * （术式与诊断的成对关系，两边都要看），年龄规则是"这个术式只在某年龄段做"。混在一条规则里，
 * 后台配错一处会连带三件事都不准。
 *
 * <p>三者的共同口径：规则未铺底或停用即<b>不判</b>（不是"默认通过"），词表为空也不判 ——
 * 宁可漏拦，也不能凭空给出一条医生无法整改的矛盾。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperationIndicationRule {

    /**
     * 术式—适应证规则：term 术式名关键词，target_term 必备诊断名关键词（同术式多行 = 任一诊断满足即可）
     */
    public static final String INDICATION_RULE_CODE = "QC-OP-INDICATION-001";

    /**
     * 术式—年龄规则：term 术式名关键词，age_min/age_max/age_unit 适用年龄区间
     */
    public static final String AGE_RULE_CODE = "QC-OP-AGE-001";

    private final QcRuleCatalog qcRuleCatalog;

    /**
     * 适应证矛盾：拟施术式命中规则，但住院诊断里找不到它要求的那条诊断。
     *
     * @param operationName 拟施手术名称
     * @param diagnosis     住院诊断原文（入院诊断/出院诊断，两者都有就都传进来）
     * @return 矛盾描述；无矛盾、规则未生效或数据不足时返回 {@code null}
     */
    public String indicationConflict(String operationName, String diagnosis) {
        if (!TextUtil.hasText(operationName) || !TextUtil.hasText(diagnosis)) {
            return null;
        }
        BizQcRule rule = qcRuleCatalog.getEnabledRule(INDICATION_RULE_CODE);
        if (rule == null) {
            return null;
        }
        List<BizQcRuleTerm> terms = qcRuleCatalog.terms(INDICATION_RULE_CODE);
        if (terms.isEmpty()) {
            return null;
        }
        String name = operationName.trim();
        // 同一术式配了多行诊断 = 任一满足即可（「腹腔镜胆囊切除」可由胆囊结石或胆囊炎支撑）
        Set<String> required = new LinkedHashSet<>();
        boolean operationMatched = false;
        for (BizQcRuleTerm term : terms) {
            if (!TextUtil.hasText(term.getTerm()) || !name.contains(term.getTerm())) {
                continue;
            }
            operationMatched = true;
            String requiredDiagnosis = term.getTargetTerm();
            if (!TextUtil.hasText(requiredDiagnosis)) {
                continue;
            }
            if (diagnosis.contains(requiredDiagnosis)) {
                return null;
            }
            required.add(requiredDiagnosis);
        }
        if (!operationMatched || required.isEmpty()) {
            return null;
        }
        return "拟施手术「" + name + "」的适应证为「" + String.join("」或「", required)
                + "」，本次住院诊断中未见该诊断；请核对术式与诊断（术式与诊断不匹配属适应证不符）";
    }

    /**
     * 年龄矛盾：拟施术式命中规则，患者年龄落在适用区间之外。
     *
     * <p>只按"岁"判：手术申请单上只有岁（月/天精度的小儿术式请配 0~0 岁 + 单独规则），
     * 拿岁去套"天"级区间会整片误判。
     *
     * @param operationName 拟施手术名称
     * @param age           患者年龄（岁，空则不判）
     * @return 矛盾描述；无矛盾或规则未生效时返回 {@code null}
     */
    public String ageConflict(String operationName, Integer age) {
        if (!TextUtil.hasText(operationName) || age == null) {
            return null;
        }
        BizQcRule rule = qcRuleCatalog.getEnabledRule(AGE_RULE_CODE);
        if (rule == null) {
            return null;
        }
        String name = operationName.trim();
        for (BizQcRuleTerm term : qcRuleCatalog.terms(AGE_RULE_CODE)) {
            if (!TextUtil.hasText(term.getTerm()) || !name.contains(term.getTerm())) {
                continue;
            }
            if (term.getAgeMin() == null && term.getAgeMax() == null) {
                continue;
            }
            boolean tooYoung = term.getAgeMin() != null && age < term.getAgeMin();
            boolean tooOld = term.getAgeMax() != null && age > term.getAgeMax();
            if (!tooYoung && !tooOld) {
                continue;
            }
            return "拟施手术「" + name + "」适用年龄为" + ageRangeText(term.getAgeMin(), term.getAgeMax())
                    + "，本例患者 " + age + " 岁；请核对术式或患者年龄（术式与年龄不匹配）";
        }
        return null;
    }

    /**
     * 逐条列出所有矛盾（一次把话说全，避免医生改一条再被拦一次）。
     */
    public List<String> conflicts(String operationName, String diagnosis, Integer age) {
        List<String> messages = new ArrayList<>();
        String indication = indicationConflict(operationName, diagnosis);
        if (indication != null) {
            messages.add(indication);
        }
        String ageText = ageConflict(operationName, age);
        if (ageText != null) {
            messages.add(ageText);
        }
        return messages;
    }

    private String ageRangeText(Integer min, Integer max) {
        if (min != null && max != null) {
            return min + "~" + max + " 岁";
        }
        if (min != null) {
            return "≥" + min + " 岁";
        }
        return "≤" + max + " 岁";
    }
}
