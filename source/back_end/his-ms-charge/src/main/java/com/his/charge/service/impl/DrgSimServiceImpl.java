package com.his.charge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.charge.dto.DrgSimDTO;
import com.his.charge.entity.DrgSimResult;
import com.his.common.enums.DrgSimStatusEnum;
import com.his.charge.mapper.DrgSimMapper;
import com.his.charge.service.DrgSimService;
import com.his.charge.support.DrgFacts;
import com.his.charge.support.DrgGroupDiagnosis;
import com.his.charge.support.DrgGrouper;
import com.his.charge.support.DrgScheme;
import com.his.charge.support.DrgSchemeCache;
import com.his.charge.vo.DrgDiagPrefixVO;
import com.his.charge.vo.DrgSchemeDataHealthVO;
import com.his.charge.vo.DrgSimVO;
import com.his.charge.vo.DrgSummaryListRowVO;
import com.his.charge.vo.DrgSummaryRowVO;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * DRG 分组模拟服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DrgSimServiceImpl extends ServiceImpl<DrgSimMapper, DrgSimResult> implements DrgSimService {

    private final DrgSimMapper drgSimMapper;
    private final DrgGrouper grouper;
    private final DrgSchemeCache drgSchemeCache;
    private final DrgGroupDiagnosis drgGroupDiagnosis;

    /**
     * 金额归一到两位小数；没有值就是 null，不兜 0。
     *
     * <p>权重与支付标准一律不走「兜 0」：官方方案包只下发目录结构，这两列在组表里就是空的，
     * 兜成 0.00 等于把「统筹区还没定标准」显示成「标准是 0 元」，跟着算出的
     * 「超支 = 全部实际费用」是一句编出来的话。null 原样落库，页面渲染成 —。
     */
    private static BigDecimal money(BigDecimal v) {
        return v == null ? null : v.setScale(2, RoundingMode.HALF_UP);
    }

    @Transactional(rollbackFor = Exception.class)
    public DrgSimVO.SimResult simulate(DrgSimDTO.Simulate dto) {
        DrgSummaryRowVO s = drgSimMapper.selectSummary(dto.getSummaryId());
        if (s == null) {
            throw new BusinessException("病案首页不存在");
        }
        String icd = TextUtil.hasText(dto.getIcdCode()) ? dto.getIcdCode().trim() : s.getMainDiagnosisCode();
        String icdName = TextUtil.hasText(dto.getIcdName()) ? dto.getIcdName().trim() : s.getMainDiagnosisName();
        if (!TextUtil.hasText(icd)) {
            throw new BusinessException("该首页主诊断编码为空，请先补录 ICD 编码再模拟");
        }
        // 分组事实全量取自首页明细：主手术可有多条，其他手术（QTSS）与联合手术判定有关，不能只取第一条
        List<String> mainOpers = List.of();
        List<String> otherOpers = List.of();
        List<String> otherDiags = List.of();
        if (s.getAdmissionId() != null) {
            mainOpers = drgSimMapper.selectMainOperCodes(s.getAdmissionId());
            otherOpers = drgSimMapper.selectOtherOperCodes(s.getAdmissionId());
            otherDiags = drgSimMapper.selectOtherDiagCodes(s.getAdmissionId());
        }
        BigDecimal actual = money(s.getActualAmount());

        // 版本必须来自显式入参或"医保付费"参数配置，不做任何代码兜底
        String version = TextUtil.hasText(dto.getVersion()) ? dto.getVersion().trim() : drgSchemeCache.requireVersion();
        DrgFacts facts = new DrgFacts(icd, mainOpers, otherDiags, otherOpers,
                s.getGender(), s.getAge(), s.getAgeUnit(), s.getBirthWeight());
        DrgGrouper.GroupResult g = grouper.group(facts, version);
        boolean grouped = g.grouped();
        BigDecimal pay = g.payStandard();
        // 支付标准未下发时盈亏算不出来，留 null，不拿 0 减实际费用冒充超支
        BigDecimal profit = grouped && pay != null ? money(pay.subtract(actual)) : null;

        // upsert：每首页每版本一条，重跑覆盖（含软删行复活）
        DrgSimResult r = drgSimMapper.selectOne(new LambdaQueryWrapper<DrgSimResult>()
                .eq(DrgSimResult::getSummaryId, dto.getSummaryId())
                .eq(DrgSimResult::getVersion, version)
                .last("LIMIT 1"));
        boolean create = r == null;
        if (create) {
            r = new DrgSimResult();
            r.setSummaryId(dto.getSummaryId());
            r.setCreateBy(UserUtils.getCurrentUser().getRealName());
        }
        r.setPatientName(s.getPatientName());
        r.setMainDiagCode(icd);
        r.setMainDiagName(icdName);
        r.setIsSurgery(s.getIsSurgery());
        r.setInpatientDays(s.getInpatientDays());
        r.setDrgCode(g.drgCode());
        r.setDrgName(g.drgName());
        r.setMdcCode(g.mdcCode());
        r.setVersion(version);
        r.setWeight(g.weight());
        r.setPayStandard(pay);
        r.setActualAmount(actual);
        r.setProfitAmount(profit);
        r.setSimStatus(g.ambiguous() ? DrgSimStatusEnum.AMBIGUOUS.getCode()
                : grouped ? DrgSimStatusEnum.GROUPED.getCode() : DrgSimStatusEnum.UNGROUPED.getCode());
        r.setRuleNote(drgGroupDiagnosis.explain(g.ruleNote(), facts, g.grouped(), g.ambiguous()));
        r.setUpdateBy(UserUtils.getCurrentUser().getRealName());
        if (create) {
            try {
                drgSimMapper.insert(r);
            } catch (DuplicateKeyException e) {
                // 并发 upsert 兜底：uk_summary(summary_id, version) 拦截了同键并发插入，
                // 说明另一事务已建行 —— 改为按 (summary_id, version) 覆盖，与「重跑覆盖」语义一致
                int rows = drgSimMapper.update(r, new LambdaUpdateWrapper<DrgSimResult>()
                        .eq(DrgSimResult::getSummaryId, r.getSummaryId())
                        .eq(DrgSimResult::getVersion, version));
                if (rows == 0) {
                    throw e;
                }
            }
        } else {
            drgSimMapper.updateById(r);
        }
        return toSimVo(r);
    }

    /**
     * 批量模拟：入参为空取最近 50 条；主诊断编码为空的行跳过并在结果中标注
     */
    @Transactional(rollbackFor = Exception.class)
    public DrgSimVO.SummaryListVO simulateBatch(DrgSimDTO.SimulateBatch dto) {
        List<Long> ids = dto.getSummaryIds();
        List<DrgSummaryRowVO> summaries;
        if (ids != null && !ids.isEmpty()) {
            summaries = new ArrayList<>();
            for (Long id : ids) {
                DrgSummaryRowVO s = drgSimMapper.selectSummary(id);
                if (s == null) {
                    throw new BusinessException("病案首页不存在：" + id);
                }
                summaries.add(s);
            }
        } else {
            summaries = drgSimMapper.selectSummaries(50);
        }
        int skipped = 0;
        for (DrgSummaryRowVO s : summaries) {
            if (!TextUtil.hasText(s.getMainDiagnosisCode())) {
                skipped++;
                continue;
            }
            DrgSimDTO.Simulate one = new DrgSimDTO.Simulate();
            one.setSummaryId(s.getSummaryId());
            one.setVersion(dto.getVersion());
            simulate(one);
        }
        return summaryList(null, dto.getVersion(), skipped);
    }

    public IPage<DrgSimVO.ResultRow> resultPage(DrgSimDTO.ResultQuery dto) {
        LambdaQueryWrapper<DrgSimResult> qw = new LambdaQueryWrapper<DrgSimResult>()
                .eq(dto.getSimStatus() != null, DrgSimResult::getSimStatus, dto.getSimStatus())
                .eq(TextUtil.hasText(dto.getVersion()), DrgSimResult::getVersion, dto.getVersion())
                .and(TextUtil.hasText(dto.getKeyword()), w -> w
                        .like(DrgSimResult::getPatientName, TextUtil.trimToEmpty(dto.getKeyword()))
                        .or().like(DrgSimResult::getDrgCode, TextUtil.trimToEmpty(dto.getKeyword())))
                .orderByDesc(DrgSimResult::getUpdateTime)
                .orderByDesc(DrgSimResult::getId);
        IPage<DrgSimResult> page = drgSimMapper.selectPage(Page.of(dto.getPageNum(), dto.getPageSize()), qw);
        return page.convert(this::toRow);
    }

    /**
     * 可模拟首页列表 + 汇总统计
     */
    public DrgSimVO.SummaryListVO summaryList(Integer limit, String version, Integer extraSkipped) {
        String v = TextUtil.hasText(version) ? version.trim() : drgSchemeCache.getDefaultVersion();
        List<DrgSummaryListRowVO> rows = drgSimMapper.summaryList(limit == null ? 50 : limit, v);
        List<DrgSimVO.SummaryRow> list = rows.stream().map(m -> {
            DrgSimVO.SummaryRow r = new DrgSimVO.SummaryRow();
            r.setSummaryId(m.getSummaryId());
            r.setPatientName(m.getPatientName());
            r.setDeptName(m.getDeptName());
            r.setDischargeTime(m.getDischargeTime());
            r.setMainDiagCode(m.getMainDiagnosisCode());
            r.setMainDiagName(m.getMainDiagnosisName());
            r.setIsSurgery(m.getIsSurgery());
            r.setSimDrgCode(m.getDrgCode());
            r.setSimProfit(money(m.getProfitAmount()));
            return r;
        }).collect(Collectors.toList());

        // 统计只算当前版本（结果按版本隔离），否则切到 2.0 时汇总卡会把 3.0 的计数也并进来
        List<DrgSimResult> all = drgSimMapper.selectList(new LambdaQueryWrapper<DrgSimResult>()
                .eq(DrgSimResult::getDelFlag, 0)
                .eq(DrgSimResult::getVersion, v));
        DrgSimVO.SimStat stat = new DrgSimVO.SimStat();
        stat.setTotal((long) all.size());
        stat.setGrouped(all.stream().filter(x -> DrgSimStatusEnum.GROUPED.is(x.getSimStatus())).count());
        stat.setUngrouped(all.stream().filter(x -> DrgSimStatusEnum.UNGROUPED.is(x.getSimStatus())).count());
        stat.setAmbiguous(all.stream().filter(x -> DrgSimStatusEnum.AMBIGUOUS.is(x.getSimStatus())).count());
        stat.setTotalProfit(all.stream()
                .filter(x -> x.getProfitAmount() != null && x.getProfitAmount().signum() > 0)
                .map(DrgSimResult::getProfitAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP));
        stat.setTotalOverrun(all.stream()
                .filter(x -> x.getProfitAmount() != null && x.getProfitAmount().signum() < 0)
                .map(DrgSimResult::getProfitAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add).abs().setScale(2, RoundingMode.HALF_UP));
        stat.setTotal(stat.getTotal() + (extraSkipped == null ? 0 : extraSkipped));
        DrgSimVO.SummaryListVO vo = new DrgSimVO.SummaryListVO();
        vo.setRows(list);
        vo.setStat(stat);
        return vo;
    }

    /**
     * 细分组目录列表：与分组器可返回的组号一一对应，所以官方表里名字为空的「其他手术」歧义档与末组也照列
     * （名称列留空，编码员按编码认）。
     *
     * <p>权重与支付标准原样透出（官方包未含，值为 null），页面渲染成 —。
     */
    public List<DrgSimVO.GroupRow> groupList(String version) {
        String v = TextUtil.hasText(version) ? version.trim() : drgSchemeCache.getDefaultVersion();
        // 未配置版本时不兜底，返回空目录而不是悄悄列某个版本
        if (!TextUtil.hasText(v)) {
            return List.of();
        }
        return drgSimMapper.groupList(v).stream()
                .map(m -> {
                    DrgSimVO.GroupRow r = new DrgSimVO.GroupRow();
                    r.setId(m.getId());
                    r.setDrgCode(m.getDrgCode());
                    r.setDrgName(m.getDrgName());
                    r.setMdcCode(m.getMdcCode());
                    r.setAdrgCode(m.getAdrgCode());
                    r.setRowKind(m.getRowKind());
                    r.setWeight(m.getWeight());
                    r.setPayStandard(m.getPayStandard());
                    r.setSource(m.getSource());
                    r.setVersion(m.getVersion());
                    r.setStatus(m.getStatus());
                    return r;
                }).collect(Collectors.toList());
    }

    /**
     * 方案健康检查：把「方案能不能用于正式结算」所需的证据一次返回给页面。
     *
     * <p>complete 只表示规模与引用集合齐全；verified 另算，2.0 规模能对上但规则仍是院内推导。
     */
    public DrgSimVO.SchemeHealth schemeHealth(String version) {
        String v = TextUtil.hasText(version) ? version.trim() : drgSchemeCache.getDefaultVersion();
        // 未配置版本时直接给出告警，不兜底成某个版本去查目录
        if (!TextUtil.hasText(v)) {
            DrgSimVO.SchemeHealth blank = new DrgSimVO.SchemeHealth();
            blank.setComplete(false);
            blank.setVerified(false);
            blank.setWarnings(List.of("未配置 DRG 分组方案版本，请在「系统管理 → 参数设置 → 医保付费」选择后再入组"));
            return blank;
        }
        DrgScheme scheme = drgSchemeCache.get(v);
        DrgScheme.Header h = scheme.header();
        DrgSimVO.SchemeHealth vo = new DrgSimVO.SchemeHealth();
        vo.setVersion(v);
        vo.setSchemeCode(h.schemeCode());
        vo.setSchemeName(h.schemeName());
        vo.setRuleSource(h.ruleSource());
        vo.setVerified(h.verified());
        vo.setExpectedMdc(h.expectedMdc());
        vo.setExpectedAdrg(h.expectedAdrg());
        vo.setExpectedDrg(h.expectedDrg());
        vo.setActualMdc(scheme.mdcs().size());
        vo.setActualAdrg(scheme.realAdrgCount());
        vo.setActualDrg(scheme.realDrgCount());
        vo.setMissingRefs(new ArrayList<>(scheme.missingRefs()));
        vo.setComplete(scheme.complete());

        List<String> warnings = new ArrayList<>();
        if (!scheme.missingRefs().isEmpty()) {
            warnings.add("规则引用了库内不存在的码集合 " + String.join("、", scheme.missingRefs())
                    + "，对应组永远不会命中");
        }
        if (h.expectedMdc() != null && h.expectedMdc() != scheme.mdcs().size()) {
            warnings.add("MDC 数量与方案头不一致：库内 " + scheme.mdcs().size() + "，官方 " + h.expectedMdc());
        }
        if (h.expectedAdrg() != null && h.expectedAdrg() != scheme.realAdrgCount()) {
            warnings.add("ADRG 真组数量与方案头不一致：库内 " + scheme.realAdrgCount() + "，官方 " + h.expectedAdrg());
        }
        if (h.expectedDrg() != null && h.expectedDrg() != scheme.realDrgCount()) {
            warnings.add("DRG 真组数量与方案头不一致：库内 " + scheme.realDrgCount() + "，官方 " + h.expectedDrg());
        }
        if (h.ruleSource() != null && !"OFFICIAL".equalsIgnoreCase(h.ruleSource())) {
            warnings.add("规则来源为 " + h.ruleSource() + "（按官方方案院内推导），上线后建议抽样与医保官方分组器回归比对");
        }
        if (!h.verified()) {
            warnings.add("方案未标记为已复核（verified=0）：院内预判可用，最终以医保结算结果为准");
        }

        // 目录本身的可运行性：启用行数、层级一致性、CC/MCC 排除组引用
        DrgSchemeDataHealthVO dh = drgSimMapper.dataHealth(v);
        if (dh != null) {
            if (dh.getMdcEnabled() == null || dh.getMdcEnabled() == 0) {
                warnings.add("该版本无任何启用的 MDC（status=1），全部病例都会判为未入组");
            }
            if (dh.getAdrgEnabled() == null || dh.getAdrgEnabled() == 0) {
                warnings.add("该版本无任何启用的 ADRG（status=1），MDC 命中后也无法细分");
            }
            if (dh.getGroupEnabled() == null || dh.getGroupEnabled() == 0) {
                warnings.add("该版本无任何启用的 DRG 细分组（status=1），无法产出最终组码");
            }
            if (dh.getSetEnabled() == null || dh.getSetEnabled() == 0) {
                warnings.add("该版本无任何启用的码集合（status=1），规则里的 in/not in 全部判假");
            }
            if (dh.getGroupMdcMismatch() != null && dh.getGroupMdcMismatch() > 0) {
                warnings.add("组表 mdc_code 与其所属 ADRG 的 mdc_code 不一致 " + dh.getGroupMdcMismatch()
                        + " 条，按 MDC 筛选/展示会出现错位");
            }
            if (dh.getMissingExclSets() != null && dh.getMissingExclSets() > 0) {
                warnings.add("CC/MCC 目录引用了 " + dh.getMissingExclSets()
                        + " 个码集合中不存在的排除组，合并症排除会失效");
            }
        }
        vo.setWarnings(warnings);
        return vo;
    }

    /**
     * 重载指定版本的方案快照：丢弃 → 立即装载一次 → 把装载结果当健康检查回给调用方。
     *
     * <p>不这样做的话，丢弃只是把内存里的旧快照删掉，下一个入组请求才重建：改坏了的规则会先被真实病例命中，
     * 运维只能在事后看日志。这里把装载前置到运维动作上，装载期的缺失集合/数量不符当场就看得见。
     */
    @Override
    public DrgSimVO.SchemeHealth refreshScheme(String version) {
        String v = TextUtil.hasText(version) ? version.trim() : drgSchemeCache.requireVersion();
        long start = System.currentTimeMillis();
        drgSchemeCache.evict(v);
        drgSchemeCache.get(v);
        log.info("[DRG方案] 版本 {} 快照已重载，耗时 {} ms", v, System.currentTimeMillis() - start);
        return schemeHealth(v);
    }

    /**
     * 实时聚合 MDC 主诊断集合的 ICD-10 前3位前缀分布。
     *
     * <p>DI 集合命名规则：{@code DI_{MDC后缀}00}，如 MDCB → DI_B00、MDCP → DI_P00。
     * MDCA 是「先期分组」，它不靠主诊断集合判断，库内没有 DI_A00，直接返回空列表。
     */
    @Override
    public List<DrgDiagPrefixVO> mdcDiagPrefixes(String version, String mdcCode) {
        if (!TextUtil.hasText(version) || !TextUtil.hasText(mdcCode)) {
            return List.of();
        }
        String suffix = mdcCode.startsWith("MDC") ? mdcCode.substring(3) : mdcCode;
        String setCode = "DI_" + suffix + "00";
        if (baseMapper.diagPrefixExists(version, setCode) == 0) {
            return List.of();
        }
        return baseMapper.diagPrefixes(version, setCode);
    }

    /**
     * 结算链路专用：通过 encounterId 触发 DRG 分组。
     *
     * <p>静默跳过的三种情况：
     * <ol>
     *   <li>encounterId 为空（防御式：结算链路 encounterId 理论上必填，但有人调错了别炸）</li>
     *   <li>找不到首页（住院出院结算完成时首页可能还没归档，病历归档链路稍后会再触发一次）</li>
     *   <li>首页主诊断编码为空（编码员还没补录，返回 null 让结算正常走完，页面上显示「未分组」）</li>
     * </ol>
     * 上述三种情况都返回 null，绝不抛异常 —— 出院结算是医院核心流程，分组是可选增强。
     */
    @Override
    public DrgSimVO.SimResult simulateByEncounter(Long encounterId, String version) {
        if (encounterId == null) {
            return null;
        }
        DrgSummaryRowVO s = drgSimMapper.selectSummaryByEncounter(encounterId);
        if (s == null) {
            log.info("[DRG分组] encounterId={} 首页尚未创建，跳过分组", encounterId);
            return null;
        }
        if (!TextUtil.hasText(s.getMainDiagnosisCode())) {
            log.info("[DRG分组] encounterId={} (summaryId={}) 主诊断编码为空，跳过分组，等编码员补录后手动触发",
                    encounterId, s.getSummaryId());
            return null;
        }
        DrgSimDTO.Simulate dto = new DrgSimDTO.Simulate();
        dto.setSummaryId(s.getSummaryId());
        dto.setVersion(version);
        return simulate(dto);
    }

    private DrgSimVO.SimResult toSimVo(DrgSimResult r) {
        DrgSimVO.SimResult vo = new DrgSimVO.SimResult();
        vo.setSummaryId(r.getSummaryId());
        vo.setPatientName(r.getPatientName());
        vo.setMainDiagCode(r.getMainDiagCode());
        vo.setMainDiagName(r.getMainDiagName());
        vo.setSurgery(r.getIsSurgery() != null && r.getIsSurgery() == 1);
        vo.setInpatientDays(r.getInpatientDays());
        vo.setDrgCode(r.getDrgCode());
        vo.setDrgName(r.getDrgName());
        vo.setMdcCode(r.getMdcCode());
        vo.setVersion(r.getVersion());
        vo.setWeight(r.getWeight());
        vo.setPayStandard(r.getPayStandard());
        vo.setActualAmount(r.getActualAmount());
        vo.setProfitAmount(r.getProfitAmount());
        vo.setSimStatus(r.getSimStatus());
        vo.setRuleNote(r.getRuleNote());
        return vo;
    }

    private DrgSimVO.ResultRow toRow(DrgSimResult r) {
        DrgSimVO.ResultRow vo = new DrgSimVO.ResultRow();
        vo.setId(r.getId());
        vo.setSummaryId(r.getSummaryId());
        vo.setPatientName(r.getPatientName());
        vo.setMainDiagCode(r.getMainDiagCode());
        vo.setMainDiagName(r.getMainDiagName());
        vo.setIsSurgery(r.getIsSurgery());
        vo.setInpatientDays(r.getInpatientDays());
        vo.setDrgCode(r.getDrgCode());
        vo.setDrgName(r.getDrgName());
        vo.setVersion(r.getVersion());
        vo.setWeight(r.getWeight());
        vo.setPayStandard(r.getPayStandard());
        vo.setActualAmount(r.getActualAmount());
        vo.setProfitAmount(r.getProfitAmount());
        vo.setSimStatus(r.getSimStatus());
        vo.setRuleNote(r.getRuleNote());
        vo.setUpdateTime(r.getUpdateTime());
        return vo;
    }
}
