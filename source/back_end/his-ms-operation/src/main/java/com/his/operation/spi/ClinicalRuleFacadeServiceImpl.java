package com.his.operation.spi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.operation.entity.BizQcRule;
import com.his.operation.entity.BizQcRuleTerm;
import com.his.operation.mapper.BizQcRuleMapper;
import com.his.operation.mapper.BizQcRuleTermMapper;
import com.his.spi.service.ClinicalRuleFacadeService;
import com.his.spi.vo.ClinicalRuleTermVO;
import com.his.spi.vo.ClinicalRuleVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 可配置临床规则端口实现（规则表宿主模块）。
 *
 * <p>只注入两个规则 Mapper，不牵本模块的编排 Service —— 端口实现必须是叶子，
 * 否则任何一个取规则的调用方都会被拖进整张服务图（构造器注入连带 Bean 环）。
 */
@Service
@RequiredArgsConstructor
public class ClinicalRuleFacadeServiceImpl implements ClinicalRuleFacadeService {

    private final BizQcRuleMapper ruleMapper;

    private final BizQcRuleTermMapper termMapper;

    @Override
    public ClinicalRuleVO getRule(String ruleCode) {
        if (ruleCode == null || ruleCode.isBlank()) {
            return null;
        }
        // 停用规则也要返回（status=0）：调用方要能区分"主动关闭"与"未铺底"，
        // 停用若返回 null，就会退回内置兜底，等于管理员关不掉
        BizQcRule rule = ruleMapper.selectOne(new LambdaQueryWrapper<BizQcRule>()
                .eq(BizQcRule::getRuleCode, ruleCode.trim())
                .eq(BizQcRule::getDelFlag, 0));
        if (rule == null) {
            return null;
        }
        ClinicalRuleVO vo = toRuleVo(rule);
        vo.setTerms(loadTerms(ruleCode.trim()));
        return vo;
    }

    private List<ClinicalRuleTermVO> loadTerms(String ruleCode) {
        List<BizQcRuleTerm> terms = termMapper.selectList(new LambdaQueryWrapper<BizQcRuleTerm>()
                .eq(BizQcRuleTerm::getRuleCode, ruleCode)
                .eq(BizQcRuleTerm::getStatus, 1)
                .eq(BizQcRuleTerm::getDelFlag, 0)
                .orderByAsc(BizQcRuleTerm::getSortOrder));
        List<ClinicalRuleTermVO> list = new ArrayList<>();
        if (terms == null) {
            return list;
        }
        for (BizQcRuleTerm term : terms) {
            ClinicalRuleTermVO vo = new ClinicalRuleTermVO();
            vo.setTerm(term.getTerm());
            vo.setTermType(term.getTermType());
            vo.setTermGender(term.getTermGender());
            vo.setMatchMode(term.getMatchMode());
            vo.setAgeMin(term.getAgeMin());
            vo.setAgeMax(term.getAgeMax());
            vo.setAgeUnit(term.getAgeUnit());
            vo.setTargetTerm(term.getTargetTerm());
            vo.setSortOrder(term.getSortOrder());
            list.add(vo);
        }
        return list;
    }

    private ClinicalRuleVO toRuleVo(BizQcRule rule) {
        ClinicalRuleVO vo = new ClinicalRuleVO();
        vo.setRuleCode(rule.getRuleCode());
        vo.setRuleName(rule.getRuleName());
        vo.setRuleType(rule.getRuleType());
        vo.setSeverity(rule.getSeverity());
        vo.setStages(rule.getStages());
        vo.setEncounterScope(rule.getEncounterScope());
        vo.setExcludeDeptIds(rule.getExcludeDeptIds());
        vo.setStandard(rule.getStandard());
        vo.setEffectiveFrom(rule.getEffectiveFrom());
        vo.setEffectiveTo(rule.getEffectiveTo());
        vo.setStatus(rule.getStatus());
        return vo;
    }
}
