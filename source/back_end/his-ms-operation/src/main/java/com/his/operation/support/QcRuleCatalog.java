package com.his.operation.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.common.enums.SysGenderEnum;
import com.his.operation.entity.BizQcRule;
import com.his.operation.entity.BizQcRuleTerm;
import com.his.operation.mapper.BizQcRuleMapper;
import com.his.operation.mapper.BizQcRuleTermMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * 质控规则目录加载器：规则主表 + 限定词表的统一读取出口。
 *
 * <p>规则启停、分级、排除科室、匹配词都落库配置，引擎判定时从这里取；规则停用或未铺底时
 * 返回空，由调用方决定是否回退内置兜底。规则量小，每次查询直读库，不做本地缓存，避免
 * 后台改了规则不生效。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QcRuleCatalog {

    private final BizQcRuleMapper ruleMapper;
    private final BizQcRuleTermMapper termMapper;

    /**
     * 取启用中的规则定义；停用、删除或未配置时返回 {@code null}。
     */
    public BizQcRule getEnabledRule(String ruleCode) {
        if (ruleCode == null || ruleCode.isBlank()) {
            return null;
        }
        return ruleMapper.selectOne(new LambdaQueryWrapper<BizQcRule>()
                .eq(BizQcRule::getRuleCode, ruleCode)
                .eq(BizQcRule::getStatus, 1)
                .eq(BizQcRule::getDelFlag, 0));
    }

    /**
     * 取规则下与患者性别相反的专属词表：男患者取女专属词（termGender=2），
     * 女患者取男专属词（termGender=1）；通用词不参与性别矛盾判定。
     *
     * @param ruleCode 规则编码
     * @param patientGender 患者性别（1-男 2-女 9-未知）
     * @return 匹配词列表，规则停用/无词时返回空列表
     */
    public List<String> oppositeGenderTerms(String ruleCode, Integer patientGender) {
        SysGenderEnum gender = SysGenderEnum.fromCode(patientGender);
        if (gender == null || gender == SysGenderEnum.UNKNOWN) {
            return Collections.emptyList();
        }
        // 患者为男 → 核对女性专属词；患者为女 → 核对男性专属词
        int target = gender == SysGenderEnum.MALE ? 2 : 1;
        List<BizQcRuleTerm> terms = termMapper.selectList(new LambdaQueryWrapper<BizQcRuleTerm>()
                .eq(BizQcRuleTerm::getRuleCode, ruleCode)
                .eq(BizQcRuleTerm::getStatus, 1)
                .eq(BizQcRuleTerm::getDelFlag, 0)
                .eq(BizQcRuleTerm::getTermGender, target)
                .orderByAsc(BizQcRuleTerm::getSortOrder));
        return terms.stream().map(BizQcRuleTerm::getTerm).filter(t -> t != null && !t.isBlank()).toList();
    }

    /**
     * 取规则下的全部启用词行（按 sort_order 升序）。
     *
     * <p>给"成对关系"类规则用（术式 ↔ 必备诊断、过敏原 ↔ 药品）：这类规则要同时读
     * term 与 target_term，不能只取词面。规则未铺底返回空列表，由调用方决定是否为"不判"。
     */
    public List<BizQcRuleTerm> terms(String ruleCode) {
        if (ruleCode == null || ruleCode.isBlank()) {
            return Collections.emptyList();
        }
        List<BizQcRuleTerm> terms = termMapper.selectList(new LambdaQueryWrapper<BizQcRuleTerm>()
                .eq(BizQcRuleTerm::getRuleCode, ruleCode)
                .eq(BizQcRuleTerm::getStatus, 1)
                .eq(BizQcRuleTerm::getDelFlag, 0)
                .orderByAsc(BizQcRuleTerm::getSortOrder));
        return terms == null ? Collections.emptyList() : terms;
    }

    /**
     * 规则是否排除该科室（排除科室ID 逗号分隔；空=全院生效）。
     */
    public boolean isExcluded(BizQcRule rule, Long deptId) {
        if (rule == null || deptId == null || rule.getExcludeDeptIds() == null || rule.getExcludeDeptIds().isBlank()) {
            return false;
        }
        return Arrays.stream(rule.getExcludeDeptIds().split(","))
                .map(String::trim)
                .anyMatch(id -> id.equals(String.valueOf(deptId)));
    }
}
