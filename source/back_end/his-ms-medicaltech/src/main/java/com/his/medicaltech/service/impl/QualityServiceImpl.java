package com.his.medicaltech.service.impl;

import com.his.common.base.PageResult;
import com.his.common.exception.BusinessException;
import com.his.common.util.DateFormats;
import com.his.common.util.TextUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.his.medicaltech.dto.QualityIssuePageQueryDTO;
import com.his.common.enums.QualityDimension;
import com.his.common.enums.QualityRule;
import com.his.common.enums.ClinicalRuleErrorLevelEnum;
import com.his.medicaltech.mapper.QualityMapper;
import com.his.medicaltech.service.QualityService;
import com.his.medicaltech.vo.*;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * 数据质量报表实现（P5.3）。
 */
@Slf4j
@Service
// 规则注册表缺项属于启动自检，必须 fail fast
@Lazy(false)
@RequiredArgsConstructor
public class QualityServiceImpl implements QualityService {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    /**
     * 明细快照总行数上限：正常量级（当前 23 条规则合计 1.4 万行）远低于此，只有数据严重跑偏才会顶到。
     * 刻意不按「单条规则」设限——那样明细总数会小于总览报的问题数，同一张报表两个数字自相矛盾。
     */
    private static final int MAX_ISSUE_ROWS = 200000;
    /** 明细落表分批大小：一次 12000 行会顶到 max_allowed_packet */
    private static final int ISSUE_BATCH_SIZE = 500;
    private final QualityMapper qualityMapper;
    /**
     * 规则 → 明细查询。启动时构建并自检
     */
    private Map<QualityRule, Supplier<List<QualityIssueVO>>> registry;

    // 对外接口

    @PostConstruct
    void initRegistry() {
        Map<QualityRule, Supplier<List<QualityIssueVO>>> m = new EnumMap<>(QualityRule.class);
        m.put(QualityRule.PT_IDENTITY_MISS, qualityMapper::rulePtIdentityMiss);
        m.put(QualityRule.IPR_ADMIT_DOC_MISS, qualityMapper::ruleIprAdmitDocMiss);
        m.put(QualityRule.ADM_DISCHARGE_DOC_MISS, qualityMapper::ruleAdmDischargeDocMiss);
        m.put(QualityRule.RX_DETAIL_MISS, qualityMapper::ruleRxDetailMiss);
        m.put(QualityRule.LAB_APPLY_REC_MISS, qualityMapper::ruleLabApplyRecMiss);
        m.put(QualityRule.MR_DIAG_CODE_MISS, qualityMapper::ruleMrDiagCodeMiss);
        m.put(QualityRule.CHARGE_DISCOUNT_ALLOC_MISS, qualityMapper::ruleChargeDiscountAllocMiss);
        m.put(QualityRule.ALLERGY_DUAL_MISS, qualityMapper::ruleAllergyDualMiss);
        m.put(QualityRule.CHARGE_SUM_MISMATCH, qualityMapper::ruleChargeSumMismatch);
        m.put(QualityRule.CRITICAL_OVERDUE_HANDLE, qualityMapper::ruleCriticalOverdueHandle);
        m.put(QualityRule.CRITICAL_NOTIFY_MISS, qualityMapper::ruleCriticalNotifyMiss);
        m.put(QualityRule.ADM_DOC_LATE, qualityMapper::ruleAdmDocLate);
        m.put(QualityRule.DISCHARGE_ARCHIVE_LATE, qualityMapper::ruleDischargeArchiveLate);
        m.put(QualityRule.LAB_AUDIT_LATE, qualityMapper::ruleLabAuditLate);
        m.put(QualityRule.IPR_KEY_DOC_DUP, qualityMapper::ruleIprKeyDocDup);
        m.put(QualityRule.LAB_RESULT_DUP, qualityMapper::ruleLabResultDup);
        m.put(QualityRule.PT_IDCARD_DUP, qualityMapper::rulePtIdcardDup);
        m.put(QualityRule.REGIST_DUP_SAME_DAY, qualityMapper::ruleRegistDupSameDay);
        m.put(QualityRule.GENDER_IDCARD_CONFLICT, qualityMapper::ruleGenderIdcardConflict);
        m.put(QualityRule.IDCARD_FORMAT_INVALID, qualityMapper::ruleIdcardFormatInvalid);
        m.put(QualityRule.CODE_VALUE_INVALID, qualityMapper::ruleCodeValueInvalid);
        m.put(QualityRule.DATE_REVERSE, qualityMapper::ruleDateReverse);
        m.put(QualityRule.AMOUNT_INVALID, qualityMapper::ruleAmountInvalid);

        if (m.size() != QualityRule.values().length) {
            List<String> missing = Arrays.stream(QualityRule.values())
                    .filter(r -> !m.containsKey(r))
                    .map(QualityRule::getCode)
                    .toList();
            throw new IllegalStateException("数据质量规则注册不完整：枚举 " + QualityRule.values().length
                    + " 条，实现 " + m.size() + " 条，缺少 " + missing);
        }
        this.registry = Collections.unmodifiableMap(m);
        log.info("======数据质量规则注册完成，共 {} 条======", m.size());
    }

    /**
     * 重算全部规则的分母 / 命中并覆盖快照，返回写入的规则条数。
     *
     * <p>耗时 20s 量级（要扫全库大表），只走定时任务与首屏兜底，不给前端按钮直连。
     */
    @Override
    public int refreshStat() {
        long begin = System.currentTimeMillis();
        List<QualityRuleTotalVO> rows = qualityMapper.selectRuleTotals();
        if (rows.isEmpty()) {
            throw new BusinessException("数据质量统计未返回任何规则，快照未更新");
        }
        LocalDateTime statTime = LocalDateTime.now();
        qualityMapper.upsertRuleStat(rows, statTime);
        int issueCount = refreshIssueStat(statTime);
        log.info("======数据质量规则统计重算完成：{} 条规则 / {} 条明细，耗时 {}ms======",
                rows.size(), issueCount, System.currentTimeMillis() - begin);
        return rows.size();
    }

    @Override
    public boolean statSnapshotReady() {
        return !qualityMapper.selectRuleStat().isEmpty() && qualityMapper.countIssueStat() > 0;
    }

    /**
     * 明细快照整表覆盖：23 条规则的明细各自都要全表扫 source 表，只能在重算里跑，接口直连就是 58s
     */
    private int refreshIssueStat(LocalDateTime statTime) {
        List<QualityIssueVO> all = new ArrayList<>();
        for (QualityRule rule : QualityRule.values()) {
            List<QualityIssueVO> rows = loadIssues(rule);
            if (!rows.isEmpty() && all.size() + rows.size() > MAX_ISSUE_ROWS) {
                log.warn("数据质量明细已累计 {} 条，顶到总上限 {}，规则 {} 的 {} 条明细本次未落表",
                        all.size(), MAX_ISSUE_ROWS, rule.getCode(), rows.size());
                continue;
            }
            for (QualityIssueVO v : rows) {
                decorate(v, rule, 0L);
                all.add(v);
            }
        }
        qualityMapper.deleteIssueStat();
        for (int i = 0; i < all.size(); i += ISSUE_BATCH_SIZE) {
            qualityMapper.insertIssues(all.subList(i, Math.min(i + ISSUE_BATCH_SIZE, all.size())), statTime);
        }
        return all.size();
    }

    @Override
    public QualitySummaryVO getSummary() {
        Map<String, QualityRuleTotalVO> totals = loadTotals();
        List<QualityRuleVO> allRules = ruleVOs(totals);

        QualitySummaryVO summary = new QualitySummaryVO();
        // 报出快照截止时刻，不是查询时刻：数字是上次重算的结果，标成"现在"会让人以为刚算过
        LocalDateTime statTime = totals.values().stream()
                .map(QualityRuleTotalVO::getStatTime)
                .filter(Objects::nonNull)
                .max(LocalDateTime::compareTo)
                .orElse(LocalDateTime.now());
        summary.setGeneratedAt(statTime.format(DateFormats.DATETIME));
        summary.setRuleCount(allRules.size());
        summary.setCheckedTotal(sum(allRules, QualityRuleVO::getCheckedTotal));
        summary.setIssueCount(sum(allRules, QualityRuleVO::getIssueCount));
        summary.setPassRate(rate(summary.getCheckedTotal(), summary.getIssueCount()));
        summary.setCleanRuleCount((int) allRules.stream().filter(r -> !Boolean.TRUE.equals(r.getHasIssue())).count());
        summary.setDirtyRuleCount((int) allRules.stream().filter(r -> Boolean.TRUE.equals(r.getHasIssue())).count());
        summary.setEmptyRuleCount((int) allRules.stream().filter(r -> Boolean.TRUE.equals(r.getEmpty())).count());
        summary.setHighIssueCount(allRules.stream()
                .filter(r -> r.getSeverity() != null && r.getSeverity() == ClinicalRuleErrorLevelEnum.BLOCK.getCode())
                .mapToLong(r -> r.getIssueCount() == null ? 0 : r.getIssueCount())
                .sum());

        List<QualityDimensionVO> dims = new ArrayList<>();
        for (QualityDimension d : QualityDimension.values()) {
            List<QualityRuleVO> rules = allRules.stream()
                    .filter(r -> d.name().equals(r.getDimension()))
                    .collect(Collectors.toList());
            QualityDimensionVO dv = new QualityDimensionVO();
            dv.setDimension(d.name());
            dv.setDimensionText(d.getLabel());
            dv.setDescription(d.getDescription());
            dv.setRuleCount(rules.size());
            dv.setRules(rules);
            long checked = sum(rules, QualityRuleVO::getCheckedTotal);
            long issues = sum(rules, QualityRuleVO::getIssueCount);
            dv.setCheckedTotal(checked);
            dv.setIssueCount(issues);
            dv.setPassRate(rate(checked, issues));
            dv.setDirtyRuleCount((int) rules.stream().filter(r -> Boolean.TRUE.equals(r.getHasIssue())).count());
            dims.add(dv);
        }
        summary.setDimensions(dims);

        summary.setTopRules(allRules.stream()
                .filter(r -> r.getIssueCount() != null && r.getIssueCount() > 0)
                .sorted(Comparator.comparingLong((QualityRuleVO r) -> r.getIssueCount()).reversed())
                .limit(5)
                .collect(Collectors.toList()));
        return summary;
    }

    @Override
    public List<QualityRuleVO> getRuleList(String dimension) {
        if (TextUtil.hasText(dimension) && QualityDimension.fromCode(dimension) == null) {
            throw new BusinessException("未知的数据质量维度：" + dimension);
        }
        Map<String, QualityRuleTotalVO> totals = loadTotals();
        List<QualityRuleVO> list = ruleVOs(totals);
        if (!TextUtil.hasText(dimension)) {
            return list;
        }
        QualityDimension d = QualityDimension.fromCode(dimension);
        return list.stream().filter(r -> d.name().equals(r.getDimension())).collect(Collectors.toList());
    }

    @Override
    public List<QualityDimensionSelectListVO> dimensionDict() {
        List<QualityDimensionSelectListVO> list = new ArrayList<>();
        for (QualityDimension d : QualityDimension.values()) {
            QualityDimensionSelectListVO item = new QualityDimensionSelectListVO();
            item.setCode(d.name());
            item.setText(d.getLabel());
            item.setDescription(d.getDescription());
            item.setRuleCount((int) Arrays.stream(QualityRule.values()).filter(r -> r.getDimension() == d).count());
            list.add(item);
        }
        return list;
    }

    // 内部
    @Override
    public PageResult<QualityIssueVO> listIssuePage(QualityIssuePageQueryDTO dto) {
        if (TextUtil.hasText(dto.getRuleCode()) && QualityRule.fromCode(dto.getRuleCode()) == null) {
            throw new BusinessException("未知的数据质量规则：" + dto.getRuleCode());
        }
        if (TextUtil.hasText(dto.getDimension()) && QualityDimension.fromCode(dto.getDimension()) == null) {
            throw new BusinessException("未知的数据质量维度：" + dto.getDimension());
        }

        // 读明细快照做 SQL 分页：原先按 23 条规则逐条全量查再内存过滤排序，实测 58s
        Map<String, QualityRuleTotalVO> totals = loadTotals();
        IPage<QualityIssueVO> page = new Page<>(dto.getPageNum(), dto.getPageSize());
        IPage<QualityIssueVO> result = qualityMapper.selectIssuePage(page, dto);
        for (QualityIssueVO v : result.getRecords()) {
            QualityRule rule = QualityRule.fromCode(v.getRuleCode());
            if (rule != null) {
                decorate(v, rule, checkedOf(totals, rule.getCode()));
            }
        }
        return PageResult.of(result.getTotal(), dto.getPageNum(), dto.getPageSize(),
                result.getPages(), result.getRecords());
    }

    /**
     * 取全部分母 / 命中，并做双向自检（少了规则、多了未定义规则都要炸）
     *
     * <p>读的是定时预聚合快照 biz_quality_rule_stat：这 23 条规则要扫 biz_patient 29.4 万行、
     * biz_fee_record 44 万行，整条同步跑 20s 以上，挂在接口里必然请求超时。
     */
    private Map<String, QualityRuleTotalVO> loadTotals() {
        List<QualityRuleTotalVO> rows = qualityMapper.selectRuleStat();
        if (rows.isEmpty()) {
            // 快照表还没被定时任务填过（首次部署）：同步重算一次兜住首屏，之后都读快照
            refreshStat();
            rows = qualityMapper.selectRuleStat();
        }
        Map<String, QualityRuleTotalVO> map = new HashMap<>();
        for (QualityRuleTotalVO t : rows) {
            map.put(t.getRuleCode(), t);
        }
        for (QualityRule r : QualityRule.values()) {
            if (!map.containsKey(r.getCode())) {
                throw new BusinessException("规则 " + r.getCode() + " 未返回分母，报表数字不可信，已中止");
            }
        }
        for (String code : map.keySet()) {
            if (QualityRule.fromCode(code) == null) {
                throw new BusinessException("分母查询返回了未定义的规则码：" + code);
            }
        }
        return map;
    }

    private List<QualityIssueVO> loadIssues(QualityRule rule) {
        Supplier<List<QualityIssueVO>> supplier = registry.get(rule);
        if (supplier == null) {
            throw new BusinessException("规则 " + rule.getCode() + " 没有对应的取数实现");
        }
        List<QualityIssueVO> rows = supplier.get();
        return rows == null ? List.of() : rows;
    }

    /**
     * 把规则元信息与分母补进明细行，让每一条问题都能独立读懂
     */
    private void decorate(QualityIssueVO v, QualityRule rule, long checked) {
        v.setRuleCode(rule.getCode());
        v.setRuleName(rule.getName());
        v.setDimension(rule.getDimension().name());
        v.setDimensionText(rule.getDimension().getLabel());
        v.setSeverity(rule.getSeverity().getCode());
        v.setSeverityText(ClinicalRuleErrorLevelEnum.getLabel(rule.getSeverity().getCode()));
        v.setSuggestion(rule.getSuggestion());
        v.setCheckedTotal(checked);
        if (!TextUtil.hasText(v.getTableName())) {
            v.setTableName(rule.getTableName());
        }
    }

    private List<QualityRuleVO> ruleVOs(Map<String, QualityRuleTotalVO> totals) {
        return Arrays.stream(QualityRule.values())
                .map(r -> toRuleVO(r, totals.get(r.getCode())))
                .collect(Collectors.toList());
    }

    private QualityRuleVO toRuleVO(QualityRule r, QualityRuleTotalVO t) {
        long checked = t == null || t.getCheckedTotal() == null ? 0 : t.getCheckedTotal();
        long hit = t == null || t.getHitTotal() == null ? 0 : t.getHitTotal();
        QualityRuleVO vo = new QualityRuleVO();
        vo.setRuleCode(r.getCode());
        vo.setRuleName(r.getName());
        vo.setDimension(r.getDimension().name());
        vo.setDimensionText(r.getDimension().getLabel());
        vo.setSeverity(r.getSeverity().getCode());
        vo.setSeverityText(ClinicalRuleErrorLevelEnum.getLabel(r.getSeverity().getCode()));
        vo.setTableName(r.getTableName());
        vo.setCheckedDesc(r.getCheckedDesc());
        vo.setSuggestion(r.getSuggestion());
        vo.setBasis(r.getBasis());
        vo.setCheckedTotal(checked);
        vo.setIssueCount(hit);
        vo.setEmpty(checked == 0);
        vo.setHasIssue(hit > 0);
        vo.setPassRate(rate(checked, hit));
        return vo;
    }

    private long checkedOf(Map<String, QualityRuleTotalVO> totals, String code) {
        QualityRuleTotalVO t = totals.get(code);
        return t == null || t.getCheckedTotal() == null ? 0 : t.getCheckedTotal();
    }

    /**
     * 合规率 %：分母为 0 时返回 null（不是 0，也不是 100 —— 那是"没查"，不是"干净"）
     */
    private BigDecimal rate(Long checked, Long issues) {
        if (checked == null || checked <= 0) {
            return null;
        }
        long bad = issues == null ? 0 : issues;
        return BigDecimal.valueOf(Math.max(0, checked - bad))
                .multiply(HUNDRED)
                .divide(BigDecimal.valueOf(checked), 1, RoundingMode.HALF_UP);
    }

    private long sum(List<QualityRuleVO> rules, java.util.function.Function<QualityRuleVO, Long> getter) {
        return rules.stream().map(getter).filter(java.util.Objects::nonNull).mapToLong(Long::longValue).sum();
    }
}
