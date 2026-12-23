package com.his.operation.support;

import com.his.common.enums.SysGenderEnum;
import com.his.common.util.TextUtil;
import com.his.operation.entity.BizQcRule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 性别—手术操作矛盾规则（对齐病历质控 L01「性别与诊断矛盾」的同类逻辑性校验）。
 *
 * <p>规则定义与匹配词表走 {@link QcRuleCatalog} 读取规则主表/词表，后台可配：规则启停、
 * 控制等级、排除科室、男女专属部位词都在库里维护。规则停用或词表未铺底时，回退内置
 * 默认词表兜底，保证校验不悬空。
 *
 * <p>词表只收<b>器官专属</b>部位词：甲状腺、疝气、阑尾这类男女都做的术式不入表，避免子串误伤；
 * 乳腺按术式细分——保乳、区段、旋切、活检这类腺体术式男性不做（男性乳腺发育做的是皮下乳腺组织
 * 切除，术式名不含这些词），入女性专属词；乳腺癌根治/改良根治男性确有发生，不入表，交给适应证
 * 规则判「诊断里有没有乳腺疾病」。性别未知（9）或名称留空时不判，矛盾结论只在码值可信时给出。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperationGenderRule {

    /** 本规则在规则主表中的编码。 */
    public static final String RULE_CODE = "QC-GENDER-OP-001";

    private final QcRuleCatalog qcRuleCatalog;

    /** 内置兜底：男性专属部位词（规则停用/词表未铺底时使用）。 */
    private static final List<String> DEFAULT_MALE_ONLY = List.of(
            "前列腺", "睾丸", "附睾", "精索", "阴茎", "包皮", "阴囊", "精囊", "隐睾", "尿道下裂");

    /** 内置兜底：女性专属部位词（规则停用/词表未铺底时使用）。 */
    private static final List<String> DEFAULT_FEMALE_ONLY = List.of(
            "子宫", "卵巢", "输卵管", "阴道", "宫颈", "外阴", "阴唇", "阴蒂", "剖宫产", "宫腔镜",
            // 保乳/腺体活检类：男性乳腺无腺体可保，男性乳腺发育做的是皮下乳腺组织切除（名称不含这些词）
            "乳腺部分切除", "乳腺区段", "乳腺旋切", "乳腺活检", "保乳");

    /**
     * 核对患者性别与拟施手术名称是否矛盾。
     *
     * @param gender 患者性别（1-男 2-女 9-未知，取自患者主档）
     * @param operationName 拟施手术名称
     * @return 命中的专属词；无矛盾、规则停用、性别未知或名称为空时返回 {@code null}
     */
    public String conflictWord(Integer gender, String operationName) {
        SysGenderEnum g = SysGenderEnum.fromCode(gender);
        if (g == null || g == SysGenderEnum.UNKNOWN || !TextUtil.hasText(operationName)) {
            return null;
        }
        BizQcRule rule = qcRuleCatalog.getEnabledRule(RULE_CODE);
        if (rule == null) {
            // 规则停用或未铺底：不拦截，避免兜底规则悬空
            return null;
        }
        List<String> words = qcRuleCatalog.oppositeGenderTerms(RULE_CODE, gender);
        if (words.isEmpty()) {
            // 词表未配置：回退内置默认词表
            words = g == SysGenderEnum.MALE ? DEFAULT_FEMALE_ONLY : DEFAULT_MALE_ONLY;
        }
        String name = operationName.trim();
        return words.stream().filter(name::contains).findFirst().orElse(null);
    }

    /**
     * 矛盾描述文案：与 L01 质控口径一致，标明性别、术式与专属部位。
     *
     * @param gender 患者性别
     * @param operationName 拟施手术名称
     * @param word 命中的专属词
     */
    public String conflictMessage(Integer gender, String operationName, String word) {
        SysGenderEnum g = SysGenderEnum.fromCode(gender);
        String genderLabel = g == null ? "未知" : g.getLabel();
        String side = g == SysGenderEnum.MALE ? "女性专属" : "男性专属";
        return "患者性别为" + genderLabel + "，拟施手术「" + operationName + "」属" + side
                + "术式（含「" + word + "」），性别与手术矛盾；请核对患者性别或术式（与质控 L01 同类逻辑性矛盾）";
    }
}
