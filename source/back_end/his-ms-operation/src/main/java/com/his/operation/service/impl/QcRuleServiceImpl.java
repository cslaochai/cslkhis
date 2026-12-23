package com.his.operation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.enums.AgeUnitEnum;
import com.his.common.enums.DelFlagEnum;
import com.his.common.enums.EnableStatusEnum;
import com.his.common.enums.QcRuleCategoryEnum;
import com.his.common.enums.QcRuleEncounterEnum;
import com.his.common.enums.QcRuleMatchModeEnum;
import com.his.common.enums.QcRuleStageEnum;
import com.his.common.enums.QcRuleTermTypeEnum;
import com.his.common.enums.QcRuleTypeEnum;
import com.his.common.enums.QcSeverityEnum;
import com.his.common.enums.SysGenderEnum;
import com.his.common.exception.BusinessException;
import com.his.operation.dto.QcRulePageQueryDTO;
import com.his.operation.dto.QcRuleStatusUpsertDTO;
import com.his.operation.dto.QcRuleTermPageQueryDTO;
import com.his.operation.dto.QcRuleTermUpsertDTO;
import com.his.operation.dto.QcRuleUpsertDTO;
import com.his.operation.entity.BizQcRule;
import com.his.operation.entity.BizQcRuleTerm;
import com.his.operation.mapper.BizQcRuleMapper;
import com.his.operation.mapper.BizQcRuleTermMapper;
import com.his.operation.service.QcRuleService;
import com.his.operation.vo.QcRuleDetailVO;
import com.his.operation.vo.QcRuleListVO;
import com.his.operation.vo.QcRuleTermVO;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 临床规则维护实现。
 *
 * <p>两条业务约束写在服务层（不属单字段码值校验）：
 * <ol>
 *   <li><b>规则编码不可改</b>：编码是各规则实现类的寻址键（{@code OperationGenderRule.RULE_CODE} 等），
 *       改名等于把校验换成空跑；新增错了只能停用，不能改编码顶替。</li>
 *   <li><b>规则不物理删除</b>：主档唯一键 {@code uk_qc_rule_code} 不含 del_flag，软删会占着编码，
 *       而同编码重建又会被旧行挡住；更重要的是删掉后医生照常开单、规则一声不响地失效。
 *       因此只提供启停，词表才允许删（词表无唯一键，逻辑删即可）。</li>
 * </ol>
 * 改动即时生效：{@code QcRuleCatalog} 每次直读库不做缓存，保存后下一个开单请求就按新词表判。
 */
@Service
@RequiredArgsConstructor
public class QcRuleServiceImpl extends ServiceImpl<BizQcRuleMapper, BizQcRule> implements QcRuleService {

    private final BizQcRuleTermMapper termMapper;

    @Override
    public IPage<QcRuleListVO> listPage(QcRulePageQueryDTO query) {
        LambdaQueryWrapper<BizQcRule> wrapper = new LambdaQueryWrapper<BizQcRule>()
                .eq(BizQcRule::getDelFlag, DelFlagEnum.NORMAL.getCode())
                .eq(query.getCategory() != null, BizQcRule::getCategory, query.getCategory())
                .eq(StringUtils.isNotBlank(query.getRuleType()), BizQcRule::getRuleType, query.getRuleType())
                .eq(query.getStatus() != null, BizQcRule::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(BizQcRule::getRuleCode, query.getKeyword())
                        .or().like(BizQcRule::getRuleName, query.getKeyword()))
                .orderByAsc(BizQcRule::getCategory)
                .orderByAsc(BizQcRule::getSortOrder)
                .orderByAsc(BizQcRule::getRuleCode);
        Page<BizQcRule> paged = page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        List<String> ruleCodes = paged.getRecords().stream().map(BizQcRule::getRuleCode).toList();
        Map<String, Integer> termCounts = termCountMap(ruleCodes);
        return paged.convert(rule -> {
            QcRuleListVO vo = new QcRuleListVO();
            fillListVO(vo, rule);
            vo.setTermCount(termCounts.getOrDefault(rule.getRuleCode(), 0));
            return vo;
        });
    }

    @Override
    public QcRuleDetailVO getDetailById(Long id) {
        if (id == null) {
            throw new BusinessException("规则ID不能为空");
        }
        BizQcRule rule = getById(id);
        if (rule == null || Objects.equals(DelFlagEnum.DELETED.getCode(), rule.getDelFlag())) {
            throw new BusinessException("规则不存在");
        }
        QcRuleDetailVO vo = new QcRuleDetailVO();
        fillListVO(vo, rule);
        List<BizQcRuleTerm> terms = termMapper.selectList(new LambdaQueryWrapper<BizQcRuleTerm>()
                .eq(BizQcRuleTerm::getRuleCode, rule.getRuleCode())
                .eq(BizQcRuleTerm::getDelFlag, DelFlagEnum.NORMAL.getCode())
                .orderByAsc(BizQcRuleTerm::getSortOrder)
                .orderByAsc(BizQcRuleTerm::getId));
        vo.setTerms(terms.stream().map(this::toTermVO).toList());
        vo.setTermCount((int) terms.stream()
                .filter(t -> Objects.equals(EnableStatusEnum.ENABLED.getCode(), t.getStatus())).count());
        vo.setCreateBy(rule.getCreateBy());
        vo.setCreateTime(rule.getCreateTime());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long upsert(QcRuleUpsertDTO dto) {
        String ruleCode = dto.getRuleCode().trim();
        BizQcRule entity;
        if (dto.getId() == null) {
            entity = new BizQcRule();
            entity.setRuleCode(ruleCode);
        } else {
            entity = getById(dto.getId());
            if (entity == null) {
                throw new BusinessException("规则不存在");
            }
            // 规则编码是各实现类的寻址键，改名等于把校验换成空跑
            if (!ruleCode.equals(entity.getRuleCode())) {
                throw new BusinessException("规则编码不允许修改（" + entity.getRuleCode()
                        + " 被规则实现类按编码引用，改名会让校验静默失效）");
            }
        }
        long sameCode = count(new LambdaQueryWrapper<BizQcRule>()
                .eq(BizQcRule::getRuleCode, ruleCode)
                .eq(BizQcRule::getDelFlag, DelFlagEnum.NORMAL.getCode())
                .ne(dto.getId() != null, BizQcRule::getId, dto.getId()));
        if (sameCode > 0) {
            throw new BusinessException("规则编码「" + ruleCode + "」已存在");
        }
        if (dto.getEffectiveFrom() != null && dto.getEffectiveTo() != null
                && dto.getEffectiveFrom().isAfter(dto.getEffectiveTo())) {
            throw new BusinessException("生效日期不能晚于失效日期");
        }
        entity.setRuleName(dto.getRuleName().trim());
        entity.setCategory(dto.getCategory());
        entity.setRuleType(dto.getRuleType());
        entity.setSeverity(dto.getSeverity());
        entity.setStages(normalizeCodes(dto.getStages()));
        entity.setExcludeDeptIds(normalizeCodes(dto.getExcludeDeptIds()));
        entity.setEncounterScope(normalizeCodes(dto.getEncounterScope()));
        entity.setEffectiveFrom(dto.getEffectiveFrom());
        entity.setEffectiveTo(dto.getEffectiveTo());
        entity.setStandard(StringUtils.trimToNull(dto.getStandard()));
        entity.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        entity.setStatus(dto.getStatus());
        entity.setRemark(StringUtils.trimToNull(dto.getRemark()));
        saveOrUpdate(entity);
        return entity.getId();
    }

    @Override
    public void updateStatus(QcRuleStatusUpsertDTO dto) {
        BizQcRule rule = getById(dto.getId());
        if (rule == null) {
            throw new BusinessException("规则不存在");
        }
        rule.setStatus(dto.getStatus());
        updateById(rule);
    }

    @Override
    public IPage<QcRuleTermVO> termListPage(QcRuleTermPageQueryDTO query) {
        LambdaQueryWrapper<BizQcRuleTerm> wrapper = new LambdaQueryWrapper<BizQcRuleTerm>()
                .eq(BizQcRuleTerm::getRuleCode, query.getRuleCode().trim())
                .eq(BizQcRuleTerm::getDelFlag, DelFlagEnum.NORMAL.getCode())
                .eq(StringUtils.isNotBlank(query.getTermType()), BizQcRuleTerm::getTermType, query.getTermType())
                .eq(query.getStatus() != null, BizQcRuleTerm::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(BizQcRuleTerm::getTerm, query.getKeyword())
                        .or().like(BizQcRuleTerm::getTargetTerm, query.getKeyword()))
                .orderByAsc(BizQcRuleTerm::getSortOrder)
                .orderByAsc(BizQcRuleTerm::getId);
        return termMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper)
                .convert(this::toTermVO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long termUpsert(QcRuleTermUpsertDTO dto) {
        String ruleCode = dto.getRuleCode().trim();
        BizQcRule rule = getOne(new LambdaQueryWrapper<BizQcRule>()
                .eq(BizQcRule::getRuleCode, ruleCode)
                .eq(BizQcRule::getDelFlag, DelFlagEnum.NORMAL.getCode()));
        if (rule == null) {
            throw new BusinessException("规则「" + ruleCode + "」不存在，请先新建规则");
        }
        BizQcRuleTerm entity;
        if (dto.getId() == null) {
            entity = new BizQcRuleTerm();
            entity.setRuleCode(ruleCode);
        } else {
            entity = termMapper.selectById(dto.getId());
            if (entity == null) {
                throw new BusinessException("词表条目不存在");
            }
            // 词表不许跨规则搬：搬走后原规则的判定会少一个词，且新规则可能根本不吃这类词
            if (!ruleCode.equals(entity.getRuleCode())) {
                throw new BusinessException("不支持把词表条目改挂到其他规则");
            }
        }
        // 同规则下词 + 关系右值唯一，重复行会让命中次数翻倍、维护页也分不清哪行在生效
        String targetTerm = StringUtils.trimToNull(dto.getTargetTerm());
        long duplicated = termMapper.selectCount(new LambdaQueryWrapper<BizQcRuleTerm>()
                .eq(BizQcRuleTerm::getRuleCode, ruleCode)
                .eq(BizQcRuleTerm::getTerm, dto.getTerm().trim())
                .eq(BizQcRuleTerm::getDelFlag, DelFlagEnum.NORMAL.getCode())
                .eq(targetTerm != null, BizQcRuleTerm::getTargetTerm, targetTerm)
                .isNull(targetTerm == null, BizQcRuleTerm::getTargetTerm)
                .ne(dto.getId() != null, BizQcRuleTerm::getId, dto.getId()));
        if (duplicated > 0) {
            throw new BusinessException("规则「" + ruleCode + "」下已有相同词条「" + dto.getTerm().trim() + "」");
        }
        if (dto.getAgeMin() != null && dto.getAgeMax() != null && dto.getAgeMin() > dto.getAgeMax()) {
            throw new BusinessException("年龄下限不能大于上限");
        }
        entity.setTerm(dto.getTerm().trim());
        entity.setTermType(dto.getTermType());
        entity.setTermGender(dto.getTermGender());
        entity.setMatchMode(dto.getMatchMode());
        entity.setTargetTerm(targetTerm);
        entity.setAgeMin(dto.getAgeMin());
        entity.setAgeMax(dto.getAgeMax());
        entity.setAgeUnit(dto.getAgeUnit());
        entity.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        entity.setStatus(dto.getStatus());
        entity.setRemark(StringUtils.trimToNull(dto.getRemark()));
        if (entity.getId() == null) {
            termMapper.insert(entity);
        } else {
            termMapper.updateById(entity);
        }
        return entity.getId();
    }

    @Override
    public void termDeleteById(Long id) {
        if (id == null) {
            throw new BusinessException("词表条目ID不能为空");
        }
        BizQcRuleTerm term = termMapper.selectById(id);
        if (term == null) {
            throw new BusinessException("词表条目不存在");
        }
        // 词表无唯一键，逻辑删即可；主档才需要担心唯一键占位
        termMapper.deleteById(id);
    }

    /**
     * 批量统计规则下启用中的词条数（列表页一列，避免逐行 count）。
     */
    private Map<String, Integer> termCountMap(Collection<String> ruleCodes) {
        if (ruleCodes == null || ruleCodes.isEmpty()) {
            return Collections.emptyMap();
        }
        QueryWrapper<BizQcRuleTerm> wrapper = new QueryWrapper<>();
        wrapper.select("rule_code", "COUNT(*) AS cnt")
                .eq("status", EnableStatusEnum.ENABLED.getCode())
                .eq("del_flag", DelFlagEnum.NORMAL.getCode())
                .in("rule_code", ruleCodes)
                .groupBy("rule_code");
        Map<String, Integer> counts = new HashMap<>();
        for (Map<String, Object> row : termMapper.selectMaps(wrapper)) {
            Object code = row.get("rule_code");
            Object cnt = row.get("cnt");
            if (code != null) {
                counts.put(String.valueOf(code), cnt == null ? 0 : ((Number) cnt).intValue());
            }
        }
        return counts;
    }

    private void fillListVO(QcRuleListVO vo, BizQcRule rule) {
        vo.setId(rule.getId());
        vo.setRuleCode(rule.getRuleCode());
        vo.setRuleName(rule.getRuleName());
        vo.setCategory(rule.getCategory());
        vo.setCategoryText(QcRuleCategoryEnum.getLabel(rule.getCategory()));
        vo.setRuleType(rule.getRuleType());
        vo.setRuleTypeText(QcRuleTypeEnum.getLabel(rule.getRuleType()));
        vo.setSeverity(rule.getSeverity());
        vo.setSeverityText(QcSeverityEnum.getLabel(rule.getSeverity()));
        vo.setStages(rule.getStages());
        vo.setStagesText(labelsOf(rule.getStages(), code -> QcRuleStageEnum.getLabel(code)));
        vo.setEncounterScope(rule.getEncounterScope());
        vo.setEncounterScopeText(labelsOf(rule.getEncounterScope(), code -> QcRuleEncounterEnum.getLabel(code)));
        vo.setExcludeDeptIds(rule.getExcludeDeptIds());
        vo.setEffectiveFrom(rule.getEffectiveFrom());
        vo.setEffectiveTo(rule.getEffectiveTo());
        vo.setStandard(rule.getStandard());
        vo.setSortOrder(rule.getSortOrder());
        vo.setStatus(rule.getStatus());
        vo.setUpdateBy(rule.getUpdateBy());
        vo.setUpdateTime(rule.getUpdateTime());
    }

    private QcRuleTermVO toTermVO(BizQcRuleTerm term) {
        QcRuleTermVO vo = new QcRuleTermVO();
        vo.setId(term.getId());
        vo.setRuleCode(term.getRuleCode());
        vo.setTerm(term.getTerm());
        vo.setTermType(term.getTermType());
        vo.setTermTypeText(QcRuleTermTypeEnum.getLabel(term.getTermType()));
        vo.setTermGender(term.getTermGender());
        vo.setTermGenderText(genderLabel(term.getTermGender()));
        vo.setMatchMode(term.getMatchMode());
        vo.setMatchModeText(QcRuleMatchModeEnum.getLabel(term.getMatchMode()));
        vo.setTargetTerm(term.getTargetTerm());
        vo.setAgeMin(term.getAgeMin());
        vo.setAgeMax(term.getAgeMax());
        vo.setAgeUnit(term.getAgeUnit());
        vo.setAgeUnitText(AgeUnitEnum.getLabel(term.getAgeUnit()));
        vo.setSortOrder(term.getSortOrder());
        vo.setStatus(term.getStatus());
        vo.setRemark(term.getRemark());
        return vo;
    }

    /**
     * 词性别文案：通用词显示「通用」而不是空串，否则维护页分不清"没配"与"不限"。
     */
    private String genderLabel(Integer termGender) {
        if (termGender == null || termGender == SysGenderEnum.UNKNOWN.getCode()) {
            return "通用";
        }
        return SysGenderEnum.getLabel(termGender, "通用");
    }

    /**
     * 逗号码值转文案：{@code 1,2} → {@code 事前开单、事中执行}；未配置返回空串（表示全部生效）。
     */
    private String labelsOf(String codes, java.util.function.IntFunction<String> labeler) {
        if (StringUtils.isBlank(codes)) {
            return StringUtils.EMPTY;
        }
        return Arrays.stream(codes.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .map(code -> {
                    try {
                        return labeler.apply(Integer.parseInt(code));
                    } catch (NumberFormatException ex) {
                        return StringUtils.EMPTY;
                    }
                })
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.joining("、"));
    }

    /**
     * 逗号码值归一：去空白、去空段、去重后用逗号连接；空串返回 null（表示"全部生效"）。
     */
    private String normalizeCodes(String codes) {
        if (StringUtils.isBlank(codes)) {
            return null;
        }
        return Arrays.stream(codes.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .distinct()
                .collect(Collectors.joining(","));
    }
}