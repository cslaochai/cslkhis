package com.his.charge.service.impl;


import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.spi.service.RegistFacadeService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.RegistBriefVO;
import com.his.charge.config.ComplianceProperties;
import com.his.charge.dto.*;
import com.his.charge.entity.*;
import com.his.charge.mapper.*;
import com.his.charge.service.ComplianceAuditService;
import com.his.charge.service.SettlementEvidenceService;
import com.his.charge.support.IcdStdCodeResolver;
import com.his.charge.support.SettlementEvidence;
import com.his.charge.support.rule.ComplianceRule;
import com.his.charge.support.rule.RuleContext;
import com.his.charge.support.rule.RuleFinding;
import com.his.charge.vo.*;
import com.his.common.base.PageResult;
import com.his.common.constant.DictTypeConst;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.AuditResultStateEnum;
import com.his.common.enums.IcdCodeKindEnum;
import com.his.common.enums.RuleCatalogEnum;
import com.his.common.enums.SysGenderEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.spi.vo.Icd10BriefVO;
import com.his.spi.vo.IcdStdResolveVO;
import com.his.spi.vo.LabResultBriefVO;
import com.his.spi.service.DictCacheService;
import com.his.spi.service.RedisSequenceService;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 医保合规审核服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ComplianceAuditServiceImpl extends ServiceImpl<BizComplianceAuditMapper, BizComplianceAudit> implements ComplianceAuditService {

    private final DictCacheService dictCacheService;

    private final RedisSequenceService redisSequenceService;

    private final BizInsuranceSettlementMapper bizInsuranceSettlementMapper;

    private final RegistFacadeService registFacadeService;

    private final SystemFacadeService systemFacadeService;

    private final IcdStdCodeResolver icdStdCodeResolver;

    private final BizSettlementDiagnosisMapper bizSettlementDiagnosisMapper;

    private final BizSettlementOperationMapper bizSettlementOperationMapper;

    private final BizComplianceAuditMapper bizComplianceAuditMapper;

    private final BizComplianceAuditItemMapper bizComplianceAuditItemMapper;

    private final SysDrgGroupMapper sysDrgGroupMapper;

    private final SettlementEvidenceService settlementEvidenceService;

    private final ComplianceProperties complianceProperties;
    /**
     * 全部规则实现，Spring 自动注入
     */
    private final List<ComplianceRule> rules;

    // 编码明细维护
    @Override
    public SettlementCodingVO getCoding(Long settlementId) {
        BizInsuranceSettlement settlement = requireSettlement(settlementId);
        SettlementCodingVO vo = new SettlementCodingVO();
        vo.setSettlementId(settlementId);
        vo.setSettlementNo(settlement.getSettlementNo());
        vo.setDiagnoses(loadDiagnoses(settlementId).stream().map(this::toDiagnosisVO)
                .collect(Collectors.toList()));
        vo.setOperations(loadOperations(settlementId).stream().map(this::toOperationVO)
                .collect(Collectors.toList()));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveCoding(SettlementCodingUpsertDTO dto) {
        requireSettlement(dto.getSettlementId());

        Long settlementId = dto.getSettlementId();
        // 整单覆盖：先删旧明细（@TableLogic 生效，走逻辑删除，查询侧自动过滤 del_flag=0），再插入新明细
        bizSettlementDiagnosisMapper.delete(new LambdaQueryWrapper<BizSettlementDiagnosis>()
                .eq(BizSettlementDiagnosis::getSettlementId, settlementId));
        bizSettlementOperationMapper.delete(new LambdaQueryWrapper<BizSettlementOperation>()
                .eq(BizSettlementOperation::getSettlementId, settlementId));

        if (!CollectionUtils.isEmpty(dto.getDiagnoses())) {
            int seq = 0;
            for (SettlementDiagnosisUpsertDTO item : dto.getDiagnoses()) {
                BizSettlementDiagnosis entity = new BizSettlementDiagnosis();
                BeanUtils.copyProperties(item, entity);
                entity.setId(null);
                entity.setSettlementId(settlementId);
                entity.setSeqNo(item.getSeqNo() == null ? ++seq : item.getSeqNo());
                if (entity.getDiagType() == null) {
                    entity.setDiagType(1);
                }
                // 医保码只在能确定时自动写入（一对一已核对）；多选与无对应留空，
                // 由报盘前的 A02 拦下让编码员处理——保存阶段不阻断草稿
                entity.setYbCode(resolveYbCode(IcdCodeKindEnum.DIAGNOSIS.getCode(), entity.getIcdCode()));
                bizSettlementDiagnosisMapper.insert(entity);
            }
        }

        if (!CollectionUtils.isEmpty(dto.getOperations())) {
            int seq = 0;
            for (SettlementOperationUpsertDTO item : dto.getOperations()) {
                BizSettlementOperation entity = new BizSettlementOperation();
                BeanUtils.copyProperties(item, entity);
                entity.setId(null);
                entity.setSettlementId(settlementId);
                entity.setSeqNo(item.getSeqNo() == null ? ++seq : item.getSeqNo());
                if (entity.getIsMain() == null) {
                    entity.setIsMain(0);
                }
                entity.setYbCode(resolveYbCode(IcdCodeKindEnum.OPERATION.getCode(), entity.getOperCode()));
                bizSettlementOperationMapper.insert(entity);
            }
        }
    }

    // 审核

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void clearCoding(Long settlementId) {
        requireSettlement(settlementId);
        bizSettlementDiagnosisMapper.delete(new LambdaQueryWrapper<BizSettlementDiagnosis>()
                .eq(BizSettlementDiagnosis::getSettlementId, settlementId));
        bizSettlementOperationMapper.delete(new LambdaQueryWrapper<BizSettlementOperation>()
                .eq(BizSettlementOperation::getSettlementId, settlementId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ComplianceAuditDetailVO audit(Long settlementId, Integer auditType) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        if (!complianceProperties.isEnabled()) {
            throw new BusinessException("医保合规审核功能已关闭（insurance.compliance.enabled=false）");
        }
        BizInsuranceSettlement settlement = requireSettlement(settlementId);

        // 1. 聚合依据包（以 regist_id 为锚点）
        SettlementEvidence evidence = settlementEvidenceService.aggregate(settlement);

        // 2. 加载审核对象
        List<BizSettlementDiagnosis> diagnoses = loadDiagnoses(settlementId);
        List<BizSettlementOperation> operations = loadOperations(settlementId);

        // 3. 预加载规则所需的外部数据（避免规则内查库）
        RuleContext ctx = new RuleContext();
        ctx.setSettlement(settlement);
        ctx.setEvidence(evidence);
        ctx.setDiagnoses(diagnoses);
        ctx.setOperations(operations);
        ctx.setProperties(complianceProperties);
        ctx.setEnabledIcdCodes(loadEnabledIcdCodes());
        ctx.setDrgTableReady(sysDrgGroupMapper.selectCount(null) > 0);
        ctx.setDrgGroup(loadDrgGroup(settlement.getDrgCode()));
        ctx.setRecentSettlements(loadRecentSettlements(settlement));

        // 4. 跑规则
        List<RuleFinding> findings = new ArrayList<>();
        for (ComplianceRule rule : rules) {
            List<RuleFinding> result = rule.evaluate(ctx);
            if (CollectionUtils.isEmpty(result)) {
                // 规则没返回任何结论本身是个缺陷，必须暴露而不是静默跳过
                log.warn("合规规则未返回任何判定：group={}", rule.group());
                continue;
            }
            findings.addAll(result);
        }

        // 5. 三态统计
        Map<RuleCatalogEnum, AuditResultStateEnum> ruleStates = mergeByRule(findings);
        int hitCount = 0;
        int passCount = 0;
        int naCount = 0;
        int riskScore = 0;
        int maxHitRisk = 0;
        for (Map.Entry<RuleCatalogEnum, AuditResultStateEnum> e : ruleStates.entrySet()) {
            switch (e.getValue()) {
                case HIT:
                    hitCount++;
                    riskScore += RuleCatalogEnum.scoreOf(e.getKey().getRisk());
                    maxHitRisk = Math.max(maxHitRisk, e.getKey().getRisk());
                    break;
                case PASS:
                    passCount++;
                    break;
                default:
                    naCount++;
                    break;
            }
        }

        // 6. 落库
        BizComplianceAudit audit = new BizComplianceAudit();
        audit.setAuditNo(nextAuditNo());
        audit.setSettlementId(settlementId);
        audit.setRegistId(settlement.getRegistId());
        audit.setAuditType(auditType == null ? 1 : auditType);
        audit.setRiskLevel(maxHitRisk);
        audit.setRiskScore(riskScore);
        audit.setHitCount(hitCount);
        audit.setPassCount(passCount);
        audit.setNaCount(naCount);
        audit.setActualCost(evidence.actualCost());
        audit.setConclusion(buildConclusion(hitCount, naCount, riskScore, maxHitRisk));

        // DRG 字段：分组目录接了才写，缺哪一层就在备注里说清哪一层，别让空值看着像「没跑分组」
        SysDrgGroup group = ctx.getDrgGroup();
        if (!ctx.isDrgTableReady()) {
            audit.setRemark("未接入医保 DRG/DIP 分组方案，未计算入组与费用倍率");
        } else if (group == null) {
            audit.setRemark("清单未匹配到 DRG 分组，未计算费用倍率");
        } else {
            audit.setDrgCode(group.getDrgCode());
            audit.setDrgWeight(group.getWeight());
            audit.setPayStandard(group.getPayStandard());
            if (group.getPayStandard() != null && group.getPayStandard().signum() > 0) {
                audit.setCostRatio(evidence.actualCost()
                        .divide(group.getPayStandard(), 4, java.math.RoundingMode.HALF_UP));
            } else {
                audit.setRemark("分组目录已接入，病组支付标准由统筹区医保局另行下发，当前未接入，未计算费用倍率");
            }
        }

        audit.setAuditBy(operatorUser.getRealName());
        audit.setAuditTime(LocalDateTime.now());
        bizComplianceAuditMapper.insert(audit);

        for (RuleFinding f : findings) {
            BizComplianceAuditItem item = new BizComplianceAuditItem();
            item.setAuditId(audit.getId());
            item.setRuleCode(f.getRule().getCode());
            item.setRuleName(f.getRule().getName());
            item.setRuleGroup(f.getRule().getGroup());
            item.setResult(f.getResult().getCode());
            item.setRiskLevel(f.getRule().getRisk());
            item.setTargetType(f.getTargetType() == null ? f.getRule().getTargetType() : f.getTargetType());
            item.setTargetId(f.getTargetId());
            item.setTargetCode(f.getTargetCode());
            item.setTargetName(f.getTargetName());
            item.setEvidence(TextUtil.cut(f.getEvidence(), 1000));
            item.setSuggestion(TextUtil.cut(TextUtil.hasText(f.getSuggestion()) ? f.getSuggestion() : f.getRule().getSuggestion(), 500));
            bizComplianceAuditItemMapper.insert(item);
        }

        // 7. 回写诊断/手术的依据核对结果（三态），供清单编辑页直接看到
        writeBackEvidenceStatus(findings, diagnoses, operations);

        // 8. 组详情出参
        ComplianceAuditDetailVO vo = new ComplianceAuditDetailVO();
        BeanUtils.copyProperties(audit, vo);
        fillAuditText(vo);
        vo.setItems(loadAuditItems(audit.getId()).stream().map(this::toItemVO).collect(Collectors.toList()));
        vo.setHitItemCount((int) vo.getItems().stream()
                .filter(i -> i.getResult() != null && i.getResult() == 1).count());
        vo.setDiagnoses(loadDiagnoses(settlementId).stream().map(this::toDiagnosisVO)
                .collect(Collectors.toList()));
        vo.setOperations(loadOperations(settlementId).stream().map(this::toOperationVO)
                .collect(Collectors.toList()));
        return vo;
    }

    @Override
    public List<ComplianceAuditDetailVO> batchAudit(ComplianceBatchAuditDTO dto) {
        Set<Long> unique = new HashSet<>(dto.getSettlementIds());
        List<ComplianceAuditDetailVO> result = new ArrayList<>();
        Integer type = dto.getAuditType();
        for (Long id : unique) {
            if (id == null) {
                continue;
            }
            try {
                result.add(audit(id, type));
            } catch (BusinessException e) {
                // 单张失败不中断整批，但必须留下痕迹，不能静默跳过
                log.warn("批量合规筛查跳过结算清单 {}：{}", id, e.getMessage());
                ComplianceAuditDetailVO failed = new ComplianceAuditDetailVO();
                failed.setSettlementId(id);
                failed.setConclusion("审核失败：" + e.getMessage());
                result.add(failed);
            }
        }
        return result;
    }

    @Override
    public PageResult<ComplianceAuditVO> selectAuditPage(ComplianceAuditPageQueryDTO queryDTO) {
        LambdaQueryWrapper<BizComplianceAudit> wrapper = new LambdaQueryWrapper<BizComplianceAudit>()
                .eq(queryDTO.getSettlementId() != null, BizComplianceAudit::getSettlementId,
                        queryDTO.getSettlementId())
                .eq(queryDTO.getRegistId() != null, BizComplianceAudit::getRegistId, queryDTO.getRegistId())
                .eq(queryDTO.getRiskLevel() != null, BizComplianceAudit::getRiskLevel, queryDTO.getRiskLevel())
                .eq(queryDTO.getAuditType() != null, BizComplianceAudit::getAuditType, queryDTO.getAuditType())
                .orderByDesc(BizComplianceAudit::getCreateTime);

        Page<BizComplianceAudit> page = bizComplianceAuditMapper.selectPage(
                new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize()), wrapper);

        List<ComplianceAuditVO> voList = page.getRecords().stream().map(entity -> {
            ComplianceAuditVO vo = new ComplianceAuditVO();
            BeanUtils.copyProperties(entity, vo);
            fillAuditText(vo);
            BizInsuranceSettlement settlement = bizInsuranceSettlementMapper.selectById(entity.getSettlementId());
            if (settlement != null) {
                vo.setSettlementNo(settlement.getSettlementNo());
                if (!TextUtil.hasText(vo.getDrgCode())) {
                    vo.setDrgCode(settlement.getDrgCode());
                }
            }
            return vo;
        }).collect(Collectors.toList());

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), voList);
    }

    @Override
    public ComplianceAuditDetailVO getAuditDetail(Long auditId) {
        BizComplianceAudit audit = bizComplianceAuditMapper.selectById(auditId);
        if (audit == null) {
            throw new BusinessException("审核记录不存在");
        }
        ComplianceAuditDetailVO vo = new ComplianceAuditDetailVO();
        BeanUtils.copyProperties(audit, vo);
        fillAuditText(vo);
        List<ComplianceAuditItemVO> items = loadAuditItems(auditId).stream().map(this::toItemVO)
                .collect(Collectors.toList());
        vo.setItems(items);
        vo.setHitItemCount((int) items.stream().filter(i -> i.getResult() != null && i.getResult() == 1).count());
        BizInsuranceSettlement settlement = bizInsuranceSettlementMapper.selectById(audit.getSettlementId());
        if (settlement != null) {
            vo.setSettlementNo(settlement.getSettlementNo());
        }
        vo.setDiagnoses(loadDiagnoses(audit.getSettlementId()).stream().map(this::toDiagnosisVO)
                .collect(Collectors.toList()));
        vo.setOperations(loadOperations(audit.getSettlementId()).stream().map(this::toOperationVO)
                .collect(Collectors.toList()));
        return vo;
    }

    @Override
    public ComplianceEvidenceNarrativeVO getAiEvidenceNarrative(Long auditId) {
        BizComplianceAudit audit = bizComplianceAuditMapper.selectById(auditId);
        if (audit == null) {
            throw new BusinessException("审核记录不存在");
        }
        BizInsuranceSettlement settlement = requireSettlement(audit.getSettlementId());
        SettlementEvidence evidence = settlementEvidenceService.aggregate(settlement);

        ComplianceEvidenceNarrativeVO vo = new ComplianceEvidenceNarrativeVO();
        vo.setSettlementId(settlement.getId());
        vo.setSettlementNo(settlement.getSettlementNo());
        vo.setDrgCode(settlement.getDrgCode());
        vo.setPatientTag(buildPatientTag(evidence));
        vo.setDiagnosisText(buildDiagnosisText(settlement));
        // 送模型前截断：病历叙述是事实主体放宽到 1500，项目名与检验摘要 800，
        // 提示词总长可控，超长部分不是判定命中规则的关键依据
        vo.setRecordNarrative(TextUtil.cut(evidence.recordNarrative(), 1500));
        vo.setOrderNames(TextUtil.cut(evidence.allOrderNames(), 800));
        vo.setLabSummary(buildLabSummary(evidence));
        vo.setMissingList(new ArrayList<>(evidence.getMissing()));
        return vo;
    }

    /**
     * 患者标识只到「性别 + 年龄」：模型判证据够用，姓名/证件号不出模块
     */
    private String buildPatientTag(SettlementEvidence evidence) {
        Integer gender = evidence.gender();
        Integer age = evidence.age();
        SysGenderEnum g = SysGenderEnum.fromCode(gender);
        String genderText = g == null ? "性别未知" : g.getLabel();
        return age == null ? genderText : genderText + "，" + age + "岁";
    }

    private String buildDiagnosisText(BizInsuranceSettlement settlement) {
        String name = TextUtil.hasText(settlement.getDiagnosisName())
                ? settlement.getDiagnosisName() : settlement.getDiagnosis();
        if (!TextUtil.hasText(name)) {
            return "未填写";
        }
        return TextUtil.hasText(settlement.getDiagnosisCode())
                ? name + "（" + settlement.getDiagnosisCode() + "）" : name;
    }

    /**
     * 检验摘要只摆事实：项名：结果值单位（参考范围），最多 30 条防提示词失控
     */
    private String buildLabSummary(SettlementEvidence evidence) {
        List<LabResultBriefVO> results = evidence.getLabResults();
        if (CollectionUtils.isEmpty(results)) {
            return "无";
        }
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (LabResultBriefVO r : results) {
            if (count >= 30) {
                break;
            }
            if (!TextUtil.hasText(r.getLaboratoryItemName())) {
                continue;
            }
            sb.append(r.getLaboratoryItemName()).append("：")
                    .append(TextUtil.hasText(r.getResultValue()) ? r.getResultValue() : "无结果");
            if (TextUtil.hasText(r.getResultUnit())) {
                sb.append(r.getResultUnit());
            }
            if (TextUtil.hasText(r.getReferenceRange())) {
                sb.append("（参考 ").append(r.getReferenceRange()).append("）");
            }
            sb.append("；");
            count++;
        }
        String text = sb.toString();
        return !TextUtil.hasText(text) ? "无" : TextUtil.cut(text, 800);
    }

    // 内部方法

    /**
     * 同一规则的多个判定合并成规则级结论：HIT > PASS > 不适用
     */
    private Map<RuleCatalogEnum, AuditResultStateEnum> mergeByRule(List<RuleFinding> findings) {
        Map<RuleCatalogEnum, AuditResultStateEnum> states = new LinkedHashMap<>();
        for (RuleFinding f : findings) {
            AuditResultStateEnum current = states.get(f.getRule());
            if (current == null || rank(f.getResult()) > rank(current)) {
                states.put(f.getRule(), f.getResult());
            }
        }
        return states;
    }

    private int rank(AuditResultStateEnum state) {
        switch (state) {
            case HIT:
                return 3;
            case PASS:
                return 2;
            default:
                return 1;
        }
    }

    /**
     * 把规则结论回写到诊断/手术明细的 evidence_status / evidence_note
     */
    private void writeBackEvidenceStatus(List<RuleFinding> findings,
                                         List<BizSettlementDiagnosis> diagnoses,
                                         List<BizSettlementOperation> operations) {
        Map<Long, List<RuleFinding>> diagFindings = new HashMap<>();
        Map<Long, List<RuleFinding>> operFindings = new HashMap<>();
        for (RuleFinding f : findings) {
            if (f.getTargetId() == null || f.getTargetType() == null) {
                continue;
            }
            if (f.getTargetType() == 1) {
                diagFindings.computeIfAbsent(f.getTargetId(), k -> new ArrayList<>()).add(f);
            } else if (f.getTargetType() == 2) {
                operFindings.computeIfAbsent(f.getTargetId(), k -> new ArrayList<>()).add(f);
            }
        }

        for (BizSettlementDiagnosis d : diagnoses) {
            List<RuleFinding> list = diagFindings.get(d.getId());
            BizSettlementDiagnosis update = new BizSettlementDiagnosis();
            update.setId(d.getId());
            if (CollectionUtils.isEmpty(list)) {
                // 一条规则都没落到这条诊断上 —— 也是「未评估」，不能留空被读成正常
                update.setEvidenceStatus(AuditResultStateEnum.NOT_APPLICABLE.getCode());
                update.setEvidenceNote("无规则覆盖该诊断，未评估");
            } else {
                update.setEvidenceStatus(worst(list).getCode());
                update.setEvidenceNote(TextUtil.cut(buildNote(list), 500));
            }
            bizSettlementDiagnosisMapper.updateById(update);
        }

        for (BizSettlementOperation o : operations) {
            List<RuleFinding> list = operFindings.get(o.getId());
            BizSettlementOperation update = new BizSettlementOperation();
            update.setId(o.getId());
            if (CollectionUtils.isEmpty(list)) {
                update.setEvidenceStatus(AuditResultStateEnum.NOT_APPLICABLE.getCode());
                update.setEvidenceNote("无规则覆盖该手术操作，未评估");
            } else {
                update.setEvidenceStatus(worst(list).getCode());
                update.setEvidenceNote(TextUtil.cut(buildNote(list), 500));
            }
            bizSettlementOperationMapper.updateById(update);
        }
    }

    private AuditResultStateEnum worst(List<RuleFinding> list) {
        AuditResultStateEnum worst = AuditResultStateEnum.NOT_APPLICABLE;
        for (RuleFinding f : list) {
            if (rank(f.getResult()) > rank(worst)) {
                worst = f.getResult();
            }
        }
        return worst;
    }

    /**
     * 依据说明：命中的优先写，没有命中就写全部结论，保证「不适用」的原因一定落盘
     */
    private String buildNote(List<RuleFinding> list) {
        List<RuleFinding> hits = list.stream()
                .filter(f -> f.getResult() == AuditResultStateEnum.HIT)
                .collect(Collectors.toList());
        List<RuleFinding> source = hits.isEmpty() ? list : hits;
        return source.stream()
                .sorted(Comparator.comparing(f -> f.getRule().getCode()))
                .map(f -> "[" + f.getRule().getCode() + " " + f.getResult().getLabel() + "] " + f.getEvidence())
                .collect(Collectors.joining("；"));
    }

    private String buildConclusion(int hitCount, int naCount, int riskScore, int maxHitRisk) {
        if (hitCount == 0 && naCount == 0) {
            return "全部规则通过，未发现高编高套或低编入组风险。";
        }
        if (hitCount == 0) {
            return "未发现违规，但有 " + naCount + " 条规则因缺少依据未能评估（见「不适用」明细），结论不完整，请补齐数据后复查。";
        }
        String level = RuleCatalogEnum.getRiskLabelOrUnknown(maxHitRisk);
        String tail = naCount == 0 ? "" : "；另有 " + naCount + " 条规则未评估，结论不完整。";
        return "命中 " + hitCount + " 条风险规则，最高风险等级「" + level + "」，风险分 " + riskScore + tail;
    }

    private void fillAuditText(ComplianceAuditVO vo) {
        vo.setRiskLevelText(RuleCatalogEnum.getRiskLabelOrUnknown(vo.getRiskLevel()));
        vo.setAuditTypeText(dictCacheService.getDicDataLabel(DictTypeConst.COMPLIANCE_AUDIT_TYPE, vo.getAuditType()));
    }

    /**
     * 临床码 → 医保贯标码：只有「一对一且已核对」才返回码值，其余返回 null。
     *
     * <p>不在保存阶段抛错是刻意的：编码员允许先存草稿再补对照；
     * 真正拦住上传的是报盘前的 A02 规则（见 {@code CodingEvidenceRule}）。
     */
    private String resolveYbCode(Integer srcKind, String srcCode) {
        if (!TextUtil.hasText(srcCode)) {
            return null;
        }
        // 已存草稿允许 code 未定，落库时能给到确定码就落，给不到留空（报盘前的 A02 规则会拦）
        return icdStdCodeResolver.resolveCode(srcKind, srcCode, null);
    }

    private Set<String> loadEnabledIcdCodes() {
        List<Icd10BriefVO> list = systemFacadeService.listActiveIcd10();
        Set<String> codes = new HashSet<>();
        for (Icd10BriefVO icd : list) {
            if (TextUtil.hasText(icd.getIcdCode())) {
                codes.add(icd.getIcdCode().toUpperCase());
            }
        }
        return codes;
    }

    private SysDrgGroup loadDrgGroup(String drgCode) {
        if (!TextUtil.hasText(drgCode)) {
            return null;
        }
        List<SysDrgGroup> list = sysDrgGroupMapper.selectList(new LambdaQueryWrapper<SysDrgGroup>()
                .eq(SysDrgGroup::getDrgCode, drgCode)
                .eq(SysDrgGroup::getStatus, 1));
        return CollectionUtils.isEmpty(list) ? null : list.get(0);
    }

    private List<BizInsuranceSettlement> loadRecentSettlements(BizInsuranceSettlement settlement) {
        if (settlement.getPatientId() == null) {
            return new ArrayList<>();
        }
        int window = complianceProperties.getReadmitWindowDays();
        LocalDateTime baseline = null;
        if (settlement.getRegistId() != null) {
            RegistBriefVO regist = registFacadeService.findRegist(settlement.getRegistId());
            if (regist != null && regist.getVisitDate() != null) {
                baseline = TimeUtil.dayStart(regist.getVisitDate());
            }
        }
        if (baseline == null) {
            baseline = settlement.getCreateTime() == null ? LocalDateTime.now() : settlement.getCreateTime();
        }
        return settlementEvidenceService.recentSamePatientSettlements(
                settlement.getPatientId(), baseline.minusDays(window), settlement.getId());
    }

    private List<BizSettlementDiagnosis> loadDiagnoses(Long settlementId) {
        return bizSettlementDiagnosisMapper.selectList(new LambdaQueryWrapper<BizSettlementDiagnosis>()
                .eq(BizSettlementDiagnosis::getSettlementId, settlementId)
                .orderByAsc(BizSettlementDiagnosis::getDiagType)
                .orderByAsc(BizSettlementDiagnosis::getSeqNo)
                .orderByAsc(BizSettlementDiagnosis::getId));
    }

    private List<BizSettlementOperation> loadOperations(Long settlementId) {
        return bizSettlementOperationMapper.selectList(new LambdaQueryWrapper<BizSettlementOperation>()
                .eq(BizSettlementOperation::getSettlementId, settlementId)
                .orderByDesc(BizSettlementOperation::getIsMain)
                .orderByAsc(BizSettlementOperation::getSeqNo)
                .orderByAsc(BizSettlementOperation::getId));
    }

    private List<BizComplianceAuditItem> loadAuditItems(Long auditId) {
        return bizComplianceAuditItemMapper.selectList(new LambdaQueryWrapper<BizComplianceAuditItem>()
                .eq(BizComplianceAuditItem::getAuditId, auditId)
                .orderByAsc(BizComplianceAuditItem::getRuleGroup)
                .orderByAsc(BizComplianceAuditItem::getRuleCode)
                .orderByAsc(BizComplianceAuditItem::getId));
    }

    private BizInsuranceSettlement requireSettlement(Long settlementId) {
        // C-非 web 入参：私有兜底被多个入口共用（含 dto/entity 派生的 settlementId 与非 web 调用），Bean Validation 不覆盖，保留
        if (settlementId == null) {
            throw new BusinessException("结算清单ID不能为空");
        }
        BizInsuranceSettlement settlement = bizInsuranceSettlementMapper.selectById(settlementId);
        if (settlement == null) {
            throw new BusinessException("结算清单不存在");
        }
        return settlement;
    }

    private String nextAuditNo() {
        return redisSequenceService.generateComplianceAuditNo();
    }

    private SettlementDiagnosisVO toDiagnosisVO(BizSettlementDiagnosis entity) {
        SettlementDiagnosisVO vo = new SettlementDiagnosisVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setDiagTypeText(entity.getDiagType() == null ? ""
                : (entity.getDiagType() == 1 ? "主要诊断" : "其他诊断"));
        vo.setAdmitConditionText(dictCacheService.getDicDataLabel(DictTypeConst.ADMIT_CONDITION, entity.getAdmitCondition()));
        // 三态中文一律走 getText，禁止在这里拼「通过」
        vo.setEvidenceStatusText(AuditResultStateEnum.getLabel(entity.getEvidenceStatus()));
        // 医保口径：清单与报文都只认医保版码和医保版名称。库里 yb_code 为空（早于对照表落库的行）时按对照表现解析，
        // 解析不出来就如实标未对照，由报盘闸门拦下——绝不拿临床码顶替。
        IcdStdResolveVO std = icdStdCodeResolver.resolve(
                IcdCodeKindEnum.DIAGNOSIS.getCode(), entity.getIcdCode(), entity.getYbCode());
        vo.setYbCode(std.getYbCode());
        vo.setYbName(std.getYbName());
        vo.setStdState(std.getState());
        vo.setStdStateText(std.getStateText());
        return vo;
    }

    private SettlementOperationVO toOperationVO(BizSettlementOperation entity) {
        SettlementOperationVO vo = new SettlementOperationVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setEvidenceStatusText(AuditResultStateEnum.getLabel(entity.getEvidenceStatus()));
        IcdStdResolveVO std = icdStdCodeResolver.resolve(
                IcdCodeKindEnum.OPERATION.getCode(), entity.getOperCode(), entity.getYbCode());
        vo.setYbCode(std.getYbCode());
        vo.setYbName(std.getYbName());
        vo.setStdState(std.getState());
        vo.setStdStateText(std.getStateText());
        return vo;
    }

    private ComplianceAuditItemVO toItemVO(BizComplianceAuditItem entity) {
        ComplianceAuditItemVO vo = new ComplianceAuditItemVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setRuleGroupText(RuleCatalogEnum.groupLabel(entity.getRuleGroup()));
        vo.setResultText(AuditResultStateEnum.getLabel(entity.getResult()));
        vo.setRiskLevelText(RuleCatalogEnum.getRiskLabelOrUnknown(entity.getRiskLevel()));
        return vo;
    }

}