package com.his.clinical.support;

import com.his.common.enums.DiagnosisAgeUnitEnum;
import com.his.common.enums.DiagnosisFitEnum;
import com.his.common.enums.EnableStatusEnum;
import com.his.common.enums.QcRuleMatchModeEnum;
import com.his.common.enums.SysGenderEnum;
import com.his.common.support.ClinicalTextMatcher;
import com.his.common.util.TextUtil;
import com.his.spi.service.ClinicalRuleFacadeService;
import com.his.spi.vo.ClinicalRuleTermVO;
import com.his.spi.vo.ClinicalRuleVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 诊断与患者性别/年龄的适配判定（公共判定，一处口径）。
 *
 * <p>判定顺序：先认规则库（{@code biz_qc_rule}/{@code biz_qc_rule_term}，病案室后台维护），
 * 规则未铺底时退回内置词表兜底 —— 部署漏跑增量 SQL 不至于让校验整体悬空；规则被<b>停用</b>则
 * 视为管理员主动关闭，返回无法判定且不兜底（否则后台关不掉这条规则）。
 *
 * <p>只做"诊断"这一侧的判定，不负责表述轻重：同一结论在结诊是二次确认、在归档/医保上传是
 * 硬拦，档位由调用方的节点决定，判定本身不写死级别。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DiagnosisFitPolicy {

    /**
     * 性别—诊断矛盾规则编码（525 号增量铺底）
     */
    public static final String GENDER_DIAG_RULE_CODE = "QC-GENDER-DIAG-001";

    /**
     * 年龄—诊断矛盾规则编码（525 号增量铺底）
     */
    public static final String AGE_DIAG_RULE_CODE = "QC-AGE-DIAG-001";

    /**
     * 互斥诊断规则编码（526 号增量铺底）
     */
    public static final String EXCL_DIAG_RULE_CODE = "QC-DIAG-EXCL-001";

    /**
     * 主要诊断类型限制规则编码（526 号增量铺底）
     */
    public static final String MAIN_DIAG_RULE_CODE = "QC-MAIN-DIAG-001";

    /**
     * 科室—性别适配规则编码（526 号增量铺底）
     */
    public static final String DEPT_GENDER_RULE_CODE = "QC-DEPT-GENDER-001";

    /**
     * 科室—年龄适配规则编码（526 号增量铺底）
     */
    public static final String DEPT_AGE_RULE_CODE = "QC-DEPT-AGE-001";

    /**
     * 性别—既往史矛盾规则编码（527 号增量铺底）
     */
    public static final String GENDER_HISTORY_RULE_CODE = "QC-GENDER-HISTORY-001";

    /**
     * 过敏史—处方矛盾规则编码（527 号增量铺底）
     */
    public static final String ALLERGY_RX_RULE_CODE = "QC-ALLERGY-RX-001";

    /**
     * 检查项目—性别矛盾规则编码（527 号增量铺底）
     */
    public static final String GENDER_ITEM_RULE_CODE = "QC-GENDER-ITEM-001";

    /**
     * 内置兜底：女性专属诊断词（规则未铺底时使用）
     */
    private static final List<String> DEFAULT_FEMALE_ONLY = List.of(
            "妊娠", "分娩", "子宫", "卵巢", "月经", "输卵管", "阴道", "宫颈", "胎盘", "产褥", "剖宫产");

    /**
     * 内置兜底：男性专属诊断词（规则未铺底时使用）
     */
    private static final List<String> DEFAULT_MALE_ONLY = List.of(
            "前列腺", "睾丸", "精囊", "阴茎", "附睾");

    private final ClinicalRuleFacadeService clinicalRuleFacadeService;

    /**
     * 性别—诊断矛盾判定。
     *
     * <p>只查"异性专属词"：男患者查女性专属词，女患者查男性专属词；通用词（term_gender=0）
     * 不参与，否则「乳腺」这种男女都会得的部位会被误伤。
     */
    public DiagnosisFitVerdict judgeGender(DiagnosisFitQuery query) {
        return judgeGenderText(query, query.getDiagnosisName(), GENDER_DIAG_RULE_CODE, true);
    }

    /**
     * 性别—既往史矛盾判定：男性既往史出现妊娠/分娩/月经/子宫手术等。
     *
     * <p>与诊断判定共用词法，但规则编码与词表独立 —— 既往史写的是"过去发生过什么"，
     * 与"本次诊断是什么"不是一件事，混用一张词表会互相污染。
     */
    public DiagnosisFitVerdict judgeHistoryGender(DiagnosisFitQuery query) {
        return judgeGenderText(query, query.getPastHistory(), GENDER_HISTORY_RULE_CODE, false);
    }

    /**
     * 过敏史—处方矛盾判定：过敏史记载的过敏原，与本次处方药品同类。
     *
     * <p>成对关系：term 是过敏原（青霉素），target_term 是药品名关键词（阿莫西林）。
     * 只查"已开处方"，没开药时不存在用药风险，直接相符。
     */
    public DiagnosisFitVerdict judgeAllergy(DiagnosisFitQuery query) {
        String allergy = query.getAllergyHistory();
        List<String> drugs = query.getPrescriptionDrugs();
        if (!TextUtil.hasText(allergy)) {
            return DiagnosisFitVerdict.notJudged("过敏史为空，无法做用药过敏判定");
        }
        if (drugs == null || drugs.isEmpty()) {
            // 本次未开处方，谈不上用药过敏
            return DiagnosisFitVerdict.matched();
        }
        ClinicalRuleVO rule = clinicalRuleFacadeService.getRule(ALLERGY_RX_RULE_CODE);
        if (rule == null || !isEnabled(rule) || !applicable(rule, query) || rule.getTerms() == null) {
            return DiagnosisFitVerdict.notJudged("过敏—处方规则未生效");
        }
        for (ClinicalRuleTermVO term : rule.getTerms()) {
            String allergen = term.getTerm();
            String drugKeyword = term.getTargetTerm();
            if (!TextUtil.hasText(allergen) || !TextUtil.hasText(drugKeyword)) {
                continue;
            }
            if (!ClinicalTextMatcher.containsAffirmed(allergy, allergen)) {
                continue;
            }
            for (String drug : drugs) {
                if (!TextUtil.hasText(drug) || !drug.contains(drugKeyword)) {
                    continue;
                }
                String message = String.format("患者过敏史记载「%s」，本次处方含「%s」，属同类用药，请更换药品或核对过敏史",
                        allergen, drug);
                return DiagnosisFitVerdict.conflict(DiagnosisFitEnum.LOGIC_CONFLICT, rule.getRuleCode(),
                        allergen + " ⟷ " + drugKeyword, message, rule.getStandard());
            }
        }
        return DiagnosisFitVerdict.matched();
    }

    /**
     * 检查/检验项目与患者性别矛盾：男性开子宫附件超声、女性开前列腺检查。
     *
     * <p>本规则的 term_gender 与 L01 同义（"该词专属的性别"），term 是项目名关键词。
     */
    public DiagnosisFitVerdict judgeItemGender(DiagnosisFitQuery query) {
        SysGenderEnum gender = SysGenderEnum.fromCode(query.getGender());
        if (gender == null || gender == SysGenderEnum.UNKNOWN) {
            return DiagnosisFitVerdict.notJudged("患者性别未知，不做项目适配判定");
        }
        List<String> items = query.getInspectionItems();
        if (items == null || items.isEmpty()) {
            // 本次未开检查，无从矛盾
            return DiagnosisFitVerdict.matched();
        }
        ClinicalRuleVO rule = clinicalRuleFacadeService.getRule(GENDER_ITEM_RULE_CODE);
        if (rule == null || !isEnabled(rule) || !applicable(rule, query) || rule.getTerms() == null) {
            return DiagnosisFitVerdict.notJudged("项目—性别规则未生效");
        }
        for (ClinicalRuleTermVO term : rule.getTerms()) {
            Integer itemGender = term.getTermGender();
            if (!TextUtil.hasText(term.getTerm()) || itemGender == null || itemGender == 0
                    || itemGender == query.getGender()) {
                continue;
            }
            for (String item : items) {
                if (!TextUtil.hasText(item) || !item.contains(term.getTerm())) {
                    continue;
                }
                String message = String.format("检查项目「%s」仅适用于%s患者，本例为%s，请核对开单项目",
                        item, SysGenderEnum.getLabel(itemGender), gender.getLabel());
                return DiagnosisFitVerdict.conflict(DiagnosisFitEnum.LOGIC_CONFLICT, rule.getRuleCode(),
                        term.getTerm(), message, rule.getStandard());
            }
        }
        return DiagnosisFitVerdict.matched();
    }

    /**
     * 性别专属词判定主体。
     *
     * @param text        被查文本（诊断名/既往史）
     * @param ruleCode    规则编码
     * @param useFallback 规则未铺底时是否退回内置词表（只有诊断侧有历史口径包袱，既往史没有）
     */
    private DiagnosisFitVerdict judgeGenderText(DiagnosisFitQuery query, String text,
                                                String ruleCode, boolean useFallback) {
        SysGenderEnum gender = SysGenderEnum.fromCode(query.getGender());
        if (gender == null || gender == SysGenderEnum.UNKNOWN) {
            return DiagnosisFitVerdict.notJudged("患者性别未知，不做性别排他判定");
        }
        String name = text;
        if (!TextUtil.hasText(name)) {
            return DiagnosisFitVerdict.notJudged("被查文本为空，无法做性别排他判定");
        }
        ClinicalRuleVO rule = clinicalRuleFacadeService.getRule(ruleCode);
        if (rule == null) {
            if (!useFallback) {
                return DiagnosisFitVerdict.notJudged("性别专属词规则未铺底");
            }
            // 规则未铺底：退回内置词表，保证升级前已有的拦截能力不丢
            String hit = oppositeHit(gender, name, DEFAULT_FEMALE_ONLY, DEFAULT_MALE_ONLY);
            return hit == null ? DiagnosisFitVerdict.matched()
                    : genderConflict(gender, hit, ruleCode, null);
        }
        if (!isEnabled(rule)) {
            return DiagnosisFitVerdict.notJudged("性别专属词规则已停用");
        }
        if (!applicable(rule, query)) {
            return DiagnosisFitVerdict.notJudged("性别专属词规则不适用于本次就诊");
        }
        if (rule.getTerms() == null || rule.getTerms().isEmpty()) {
            if (!useFallback) {
                return DiagnosisFitVerdict.notJudged("性别专属词规则未配置词表");
            }
            String hit = oppositeHit(gender, name, DEFAULT_FEMALE_ONLY, DEFAULT_MALE_ONLY);
            return hit == null ? DiagnosisFitVerdict.matched()
                    : genderConflict(gender, hit, rule.getRuleCode(), rule.getStandard());
        }
        int opposite = gender == SysGenderEnum.MALE ? SysGenderEnum.FEMALE.getCode() : SysGenderEnum.MALE.getCode();
        for (ClinicalRuleTermVO term : rule.getTerms()) {
            Integer termGender = term.getTermGender();
            // 通用词（0/空）与同性别专属词都不构成矛盾
            if (termGender == null || termGender == 0 || termGender != opposite) {
                continue;
            }
            if (hitTerm(term, query, name)) {
                return genderConflict(gender, term.getTerm(), rule.getRuleCode(), rule.getStandard());
            }
        }
        return DiagnosisFitVerdict.matched();
    }

    /**
     * 年龄—诊断矛盾判定。
     *
     * <p>年龄区间语义是"该诊断的适用年龄"（含端点，null 表示该侧不限）：患者年龄落在区间外才矛盾。
     * 未配年龄区间的词只参与命中、不参与年龄判定 —— 词表里混放纯部位词时不会被误判。
     */
    public DiagnosisFitVerdict judgeAge(DiagnosisFitQuery query) {
        if (query.getAge() == null && query.getBirthDate() == null) {
            return DiagnosisFitVerdict.notJudged("患者年龄未知，不做年龄排他判定");
        }
        String name = query.getDiagnosisName();
        if (!TextUtil.hasText(name) && !TextUtil.hasText(query.getIcdCode())) {
            return DiagnosisFitVerdict.notJudged("诊断为空，无法做年龄排他判定");
        }
        ClinicalRuleVO rule = clinicalRuleFacadeService.getRule(AGE_DIAG_RULE_CODE);
        if (rule == null) {
            // 年龄判定没有可兜底的内置词表：年龄适用范围是临床口径，不能凭空规定
            return DiagnosisFitVerdict.notJudged("年龄—诊断规则未铺底");
        }
        if (!isEnabled(rule)) {
            return DiagnosisFitVerdict.notJudged("年龄—诊断规则已停用");
        }
        if (!applicable(rule, query)) {
            return DiagnosisFitVerdict.notJudged("年龄—诊断规则不适用于本次就诊");
        }
        if (rule.getTerms() == null || rule.getTerms().isEmpty()) {
            return DiagnosisFitVerdict.notJudged("年龄—诊断规则未配置限定词");
        }
        boolean precisionMissing = false;
        for (ClinicalRuleTermVO term : rule.getTerms()) {
            if (term.getAgeMin() == null && term.getAgeMax() == null) {
                continue;
            }
            if (!hitTerm(term, query, name)) {
                continue;
            }
            DiagnosisAgeUnitEnum unit = DiagnosisAgeUnitEnum.fromCode(term.getAgeUnit());
            Integer patientAge = ageInUnit(query, unit);
            if (patientAge == null) {
                // 精度不够（缺出生日期又按天/月配置）：记下来，别拿近似值判矛盾
                precisionMissing = true;
                continue;
            }
            if (inRange(patientAge, term.getAgeMin(), term.getAgeMax())) {
                continue;
            }
            String unitLabel = unit == null ? DiagnosisAgeUnitEnum.YEAR.getLabel() : unit.getLabel();
            String message = String.format("患者年龄 %d %s，诊断「%s」仅适用于 %s",
                    patientAge, unitLabel, TextUtil.ellipsis(name, 40),
                    ageRangeText(term.getAgeMin(), term.getAgeMax(), unitLabel));
            return DiagnosisFitVerdict.conflict(DiagnosisFitEnum.AGE_CONFLICT, rule.getRuleCode(),
                    term.getTerm(), message, rule.getStandard());
        }
        if (precisionMissing) {
            return DiagnosisFitVerdict.notJudged("缺出生日期，无法按天/月精度判定年龄适用范围");
        }
        return DiagnosisFitVerdict.matched();
    }

    /**
     * 互斥诊断判定：同一次就诊的诊段里同时出现互斥的两条诊断。
     *
     * <p>成对关系配在规则库（term 为左值、target_term 为右值），只认"两边都出现"，
     * 单侧出现不判 —— 「糖尿病」单独出现是正常的，「糖尿病 + 低血糖」同时成立于一次就诊才是不可能。
     */
    public DiagnosisFitVerdict judgeExclusion(DiagnosisFitQuery query) {
        String name = query.getDiagnosisName();
        if (!TextUtil.hasText(name)) {
            return DiagnosisFitVerdict.notJudged("诊断为空，无法做互斥判定");
        }
        ClinicalRuleVO rule = clinicalRuleFacadeService.getRule(EXCL_DIAG_RULE_CODE);
        if (rule == null) {
            return DiagnosisFitVerdict.notJudged("互斥诊断规则未铺底");
        }
        if (!isEnabled(rule) || !applicable(rule, query) || rule.getTerms() == null) {
            return DiagnosisFitVerdict.notJudged("互斥诊断规则未生效");
        }
        for (ClinicalRuleTermVO term : rule.getTerms()) {
            String left = term.getTerm();
            String right = term.getTargetTerm();
            if (!TextUtil.hasText(left) || !TextUtil.hasText(right)) {
                continue;
            }
            if (ClinicalTextMatcher.containsAffirmed(name, left)
                    && ClinicalTextMatcher.containsAffirmed(name, right)) {
                String message = String.format("本次诊断同时出现「%s」与「%s」，二者互斥，请删除非本次就诊的那条",
                        left, right);
                return DiagnosisFitVerdict.conflict(DiagnosisFitEnum.LOGIC_CONFLICT, rule.getRuleCode(),
                        left + " ⟷ " + right, message, rule.getStandard());
            }
        }
        return DiagnosisFitVerdict.matched();
    }

    /**
     * 主要诊断类型限制判定：症状性（R00-R99）、非疾病状态（Z00-Z99）不得作住院主要诊断。
     *
     * <p>只查病案首页主要诊断编码，门诊不判 —— 门诊写「发热待查（R50）」是合法诊断，
     * 拿同一条规则卡门诊会把正常的初诊挡在门外。
     */
    public DiagnosisFitVerdict judgeMainDiagnosisType(DiagnosisFitQuery query) {
        String code = query.getMainDiagnosisCode();
        if (!TextUtil.hasText(code)) {
            return DiagnosisFitVerdict.notJudged("未填主要诊断编码，不做主诊类型判定");
        }
        ClinicalRuleVO rule = clinicalRuleFacadeService.getRule(MAIN_DIAG_RULE_CODE);
        if (rule == null) {
            return DiagnosisFitVerdict.notJudged("主诊类型规则未铺底");
        }
        if (!isEnabled(rule) || !applicable(rule, query) || rule.getTerms() == null) {
            return DiagnosisFitVerdict.notJudged("主诊类型规则未生效");
        }
        for (ClinicalRuleTermVO term : rule.getTerms()) {
            QcRuleMatchModeEnum mode = matchModeOf(term);
            if (!mode.hit(term.getTerm(), code, query.getMainDiagnosisName())) {
                continue;
            }
            String name = TextUtil.hasText(query.getMainDiagnosisName())
                    ? query.getMainDiagnosisName() : code;
            String message = String.format("主要诊断「%s」属症状性/非疾病编码，不能作为住院主要诊断，请改选明确的疾病诊断",
                    name);
            return DiagnosisFitVerdict.conflict(DiagnosisFitEnum.LOGIC_CONFLICT, rule.getRuleCode(),
                    term.getTerm(), message, rule.getStandard());
        }
        return DiagnosisFitVerdict.matched();
    }

    /**
     * 科室—性别适配判定：男性不得在妇科/产科就诊，女性不得在男科就诊。
     *
     * <p>本规则的 term 是科室名关键词、term_gender 是"该科室适用的患者性别"（不是词本身的属性），
     * 与 L01 的专属词语义相反，规则编码分开、语义各自写在规则说明里，避免一处配错两处误判。
     */
    public DiagnosisFitVerdict judgeDeptGender(DiagnosisFitQuery query) {
        ClinicalRuleVO rule = clinicalRuleFacadeService.getRule(DEPT_GENDER_RULE_CODE);
        if (rule == null) {
            return DiagnosisFitVerdict.notJudged("科室—性别规则未铺底");
        }
        SysGenderEnum gender = SysGenderEnum.fromCode(query.getGender());
        if (gender == null || gender == SysGenderEnum.UNKNOWN) {
            return DiagnosisFitVerdict.notJudged("患者性别未知，不做科室适配判定");
        }
        if (!isEnabled(rule) || !applicable(rule, query) || rule.getTerms() == null) {
            return DiagnosisFitVerdict.notJudged("科室—性别规则未生效");
        }
        String deptName = query.getDeptName();
        if (!TextUtil.hasText(deptName)) {
            return DiagnosisFitVerdict.notJudged("就诊科室为空，不做科室适配判定");
        }
        for (ClinicalRuleTermVO term : rule.getTerms()) {
            Integer fitGender = term.getTermGender();
            if (!TextUtil.hasText(term.getTerm()) || fitGender == null || fitGender == 0) {
                continue;
            }
            if (!deptName.contains(term.getTerm()) || fitGender == query.getGender()) {
                continue;
            }
            String message = String.format("就诊科室「%s」仅适用于%s患者，本例为%s，请核对挂号科室",
                    deptName, SysGenderEnum.getLabel(fitGender), gender.getLabel());
            return DiagnosisFitVerdict.conflict(DiagnosisFitEnum.GENDER_CONFLICT, rule.getRuleCode(),
                    term.getTerm(), message, rule.getStandard());
        }
        return DiagnosisFitVerdict.matched();
    }

    /**
     * 科室—年龄适配判定：儿科/新生儿科超出年龄范围只给提示（成人先心病等长期随访是合法情形）。
     */
    public DiagnosisFitVerdict judgeDeptAge(DiagnosisFitQuery query) {
        ClinicalRuleVO rule = clinicalRuleFacadeService.getRule(DEPT_AGE_RULE_CODE);
        if (rule == null) {
            return DiagnosisFitVerdict.notJudged("科室—年龄规则未铺底");
        }
        if (query.getAge() == null) {
            return DiagnosisFitVerdict.notJudged("患者年龄未知，不做科室适配判定");
        }
        if (!isEnabled(rule) || !applicable(rule, query) || rule.getTerms() == null) {
            return DiagnosisFitVerdict.notJudged("科室—年龄规则未生效");
        }
        String deptName = query.getDeptName();
        if (!TextUtil.hasText(deptName)) {
            return DiagnosisFitVerdict.notJudged("就诊科室为空，不做科室适配判定");
        }
        for (ClinicalRuleTermVO term : rule.getTerms()) {
            if (!TextUtil.hasText(term.getTerm()) || !deptName.contains(term.getTerm())) {
                continue;
            }
            if (term.getAgeMin() == null && term.getAgeMax() == null) {
                continue;
            }
            if (inRange(query.getAge(), term.getAgeMin(), term.getAgeMax())) {
                continue;
            }
            String message = String.format("患者年龄 %d 岁，科室「%s」适用 %s，请核对挂号科室",
                    query.getAge(), deptName,
                    ageRangeText(term.getAgeMin(), term.getAgeMax(), DiagnosisAgeUnitEnum.YEAR.getLabel()));
            return DiagnosisFitVerdict.conflict(DiagnosisFitEnum.AGE_CONFLICT, rule.getRuleCode(),
                    term.getTerm(), message, rule.getStandard());
        }
        return DiagnosisFitVerdict.matched();
    }

    /**
     * 规则是否启用（0-停用 1-启用）
     */
    private boolean isEnabled(ClinicalRuleVO rule) {        return rule.getStatus() != null && rule.getStatus() == EnableStatusEnum.ENABLED.getCode();
    }

    /**
     * 规则是否作用于本次就诊：就诊类型、触发环节、生效期、排除科室四个维度。
     */
    private boolean applicable(ClinicalRuleVO rule, DiagnosisFitQuery query) {
        if (!scopeContains(rule.getEncounterScope(),
                query.getEncounter() == null ? null : query.getEncounter().getCode())) {
            return false;
        }
        if (!scopeContains(rule.getStages(), query.getStage() == null ? null : query.getStage().getCode())) {
            return false;
        }
        LocalDate bizDate = query.getBizDate() == null ? LocalDate.now() : query.getBizDate();
        if (rule.getEffectiveFrom() != null && bizDate.isBefore(rule.getEffectiveFrom())) {
            return false;
        }
        if (rule.getEffectiveTo() != null && bizDate.isAfter(rule.getEffectiveTo())) {
            return false;
        }
        // 排除科室：命中即不适用（全院规则该列为空）
        return query.getDeptId() == null || !csvContains(rule.getExcludeDeptIds(), String.valueOf(query.getDeptId()));
    }

    /**
     * 逗号分隔的范围列是否包含该码值；列为空表示"全部适用"。
     */
    private boolean scopeContains(String scopeCsv, Integer code) {
        if (!TextUtil.hasText(scopeCsv)) {
            return true;
        }
        if (code == null) {
            return false;
        }
        return csvContains(scopeCsv, String.valueOf(code));
    }

    private boolean csvContains(String csv, String value) {
        if (!TextUtil.hasText(csv) || value == null) {
            return false;
        }
        for (String part : csv.split(",")) {
            if (part.trim().equals(value)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 未配置匹配方式时按子串处理（498 号建表时的唯一语义），保证历史词行不改也能用。
     */
    private QcRuleMatchModeEnum matchModeOf(ClinicalRuleTermVO term) {
        QcRuleMatchModeEnum mode = QcRuleMatchModeEnum.fromCode(term.getMatchMode());
        return mode == null ? QcRuleMatchModeEnum.SUBSTRING : mode;
    }

    /**
     * 词是否命中诊断。子串档走 {@link ClinicalTextMatcher#containsAffirmed}：
     * 「排除卵巢癌」「否认新生儿黄疸」这类否定表述不算命中，否则把鉴别诊断读成确诊。
     * 编码段/精确/正则档按字面比，不做否定判定（编码不存在否定语义）。
     */
    private boolean hitTerm(ClinicalRuleTermVO term, DiagnosisFitQuery query, String name) {
        QcRuleMatchModeEnum mode = matchModeOf(term);
        if (mode == QcRuleMatchModeEnum.SUBSTRING) {
            return TextUtil.hasText(name) && ClinicalTextMatcher.containsAffirmed(name, term.getTerm());
        }
        return mode.hit(term.getTerm(), query.getIcdCode(), name);
    }

    /**
     * 把患者年龄换算到规则使用的单位。按天/月判定必须有出生日期：
     * 只有"岁"时换算出来的下限值会把 11 个月的婴儿算成 0 天，宁可判"无法判定"也不误判。
     */
    private Integer ageInUnit(DiagnosisFitQuery query, DiagnosisAgeUnitEnum unit) {
        if (unit == null || unit == DiagnosisAgeUnitEnum.YEAR) {
            return query.getAge();
        }
        LocalDate birthDate = query.getBirthDate();
        if (birthDate == null) {
            return null;
        }
        LocalDate bizDate = query.getBizDate() == null ? LocalDate.now() : query.getBizDate();
        if (bizDate.isBefore(birthDate)) {
            return null;
        }
        if (unit == DiagnosisAgeUnitEnum.MONTH) {
            return (int) ChronoUnit.MONTHS.between(birthDate, bizDate);
        }
        return (int) ChronoUnit.DAYS.between(birthDate, bizDate);
    }

    private boolean inRange(int age, Integer min, Integer max) {
        return (min == null || age >= min) && (max == null || age <= max);
    }

    private String ageRangeText(Integer min, Integer max, String unitLabel) {
        if (min != null && max != null) {
            return min + "~" + max + unitLabel;
        }
        if (min != null) {
            return "≥" + min + unitLabel;
        }
        return "≤" + max + unitLabel;
    }

    /**
     * 内置词表命中：男患者查女性专属词，女患者查男性专属词。
     */
    private String oppositeHit(SysGenderEnum gender, String diagnosisName,
                               List<String> femaleOnly, List<String> maleOnly) {
        List<String> words = gender == SysGenderEnum.MALE ? femaleOnly : maleOnly;
        for (String word : words) {
            if (ClinicalTextMatcher.containsAffirmed(diagnosisName, word)) {
                return word;
            }
        }
        return null;
    }

    private DiagnosisFitVerdict genderConflict(SysGenderEnum gender, String word, String ruleCode, String basis) {
        String oppositeSide = gender == SysGenderEnum.MALE ? "女性" : "男性";
        String message = String.format("患者性别为%s，诊断却出现%s专属表述「%s」，请核对患者性别或诊断",
                gender.getLabel(), oppositeSide, word);
        return DiagnosisFitVerdict.conflict(DiagnosisFitEnum.GENDER_CONFLICT, ruleCode, word, message, basis);
    }
}
