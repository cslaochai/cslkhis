package com.his.charge.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.his.charge.entity.DrgSimResult;
import com.his.charge.mapper.DrgSimMapper;
import com.his.charge.vo.DrgSummaryRowVO;
import com.his.common.enums.DrgSimStatusEnum;
import com.his.common.constant.SystemConfigKeyConst;
import com.his.common.util.TextUtil;
import com.his.spi.service.SystemConfigFacadeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 入组结果落库：首页事实 → 分组器 → biz_drg_sim_result 的唯一写入口。
 *
 * <p><b>为什么必须收口到一处</b>：入组现在有三个触发点 —— 人工模拟（模拟页单条/批量）、
 * 出院结算出账、首页保存/定时补跑。三处各写一份 upsert 必然漂移（一处算盈亏、一处不算，
 * 一处标状态、一处不标），同一个病例在模拟页和结算页给出两个组两个钱。
 *
 * <p><b>本类只依赖本模块 mapper 与无跨模块依赖的 support</b>：SPI 适配器
 * （{@code com.his.charge.spi.DrgGroupFacadeServiceImpl}）要能在不拖入编排服务的前提下复用它，
 * 否则一次「首页保存后重跑入组」会把整张 charge 服务图拉进 inpatient 的事务里。
 *
 * <p><b>跳过不给异常</b>：首页未建、主诊断编码为空是常态（编码员还没补录），
 * 返回 {@link Outcome#skipReason()} 由调用方决定是抛业务异常（人工模拟）还是静默跳过（自动链路）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DrgResultWriter {

    /**
     * 首页不存在（未建 / 已删）：住院结算出账时首页可能还没归档，编码链路稍后会补
     */
    public static final String SKIP_NO_SUMMARY = "病案首页不存在";

    /**
     * 主诊断编码为空：分组第一事实缺失，等编码员补录后重跑
     */
    public static final String SKIP_NO_DIAG = "主诊断编码为空";

    private final DrgSimMapper drgSimMapper;
    private final DrgGrouper grouper;
    private final DrgSchemeCache drgSchemeCache;
    private final DrgGroupDiagnosis drgGroupDiagnosis;
    private final SystemConfigFacadeService sysConfigService;

    /**
     * 落库结果：{@code row} 非空即已写出；{@code skipReason} 只在跳过时非空。
     */
    public record Outcome(DrgSimResult row, String skipReason) {

        public boolean written() {
            return row != null;
        }
    }

    /**
     * 按住院 encounterId（= 首页 admission_id）重跑入组。首页未建 / 主诊断空时静默跳过。
     */
    public Outcome writeByEncounter(Long encounterId, String version, String operator) {
        if (encounterId == null) {
            return new Outcome(null, SKIP_NO_SUMMARY);
        }
        DrgSummaryRowVO s = drgSimMapper.selectSummaryByEncounter(encounterId);
        if (s == null) {
            return new Outcome(null, SKIP_NO_SUMMARY);
        }
        return write(s, null, null, version, operator);
    }

    /**
     * 按首页 id 重跑入组，允许用补录的编码覆盖首页当前主诊断（模拟页「补 ICD 再算」用）。
     */
    public Outcome write(Long summaryId, String icdOverride, String icdNameOverride,
                         String version, String operator) {
        if (summaryId == null) {
            return new Outcome(null, SKIP_NO_SUMMARY);
        }
        DrgSummaryRowVO s = drgSimMapper.selectSummary(summaryId);
        if (s == null) {
            return new Outcome(null, SKIP_NO_SUMMARY);
        }
        return write(s, icdOverride, icdNameOverride, version, operator);
    }

    private Outcome write(DrgSummaryRowVO s, String icdOverride, String icdNameOverride,
                          String version, String operator) {
        String icd = TextUtil.hasText(icdOverride) ? icdOverride.trim() : s.getMainDiagnosisCode();
        if (!TextUtil.hasText(icd)) {
            return new Outcome(null, SKIP_NO_DIAG);
        }
        String icdName = TextUtil.hasText(icdNameOverride) ? icdNameOverride.trim() : s.getMainDiagnosisName();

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

        // 入组事实必须是医保贯标码：官方 MDC/ADRG/DRG 集合按贯标码收录，拿临床码比必然判未入组。
        // 顺序 = 首页诊断明细的 yb_code → 医保目录对照（sys_icd_mapping）→ 5 位以下短码归一 → 临床码
        String groupIcd = icd;
        String stdNote = null;
        String yb = TextUtil.trimToEmpty(s.getMainDiagnosisYbCode());
        if (!TextUtil.hasText(yb) && !TextUtil.hasText(icdOverride)) {
            yb = TextUtil.trimToEmpty(drgSimMapper.ybCodeOfDiagCode(icd));
        }
        if (TextUtil.hasText(yb) && !yb.equalsIgnoreCase(icd)) {
            groupIcd = yb;
            stdNote = "按医保贯标码 " + yb + " 入组（临床码 " + icd + "）";
        } else if (shortCode(icd)) {
            // 短码归一：3~5 位缩写码（I50.9 心力衰竭）在 6 位医保目录里查不到，会一律判「未命中任何 MDC」。
            // 只在「同名标准码唯一」时替换，多个候选就照原码走（分组会给出编码口径的说明，不替临床猜亚目）。
            List<String> std = drgSimMapper.standardCodesOfShortCode(icd);
            if (std.size() == 1) {
                groupIcd = std.get(0);
                stdNote = "主诊断 " + icd + " 为院内缩写码，按同名标准码 " + groupIcd + " 入组；请补录到标准码";
            }
        }

        // 版本必须来自显式入参或「医保付费」参数配置，不做任何代码兜底
        String v = TextUtil.hasText(version) ? version.trim() : drgSchemeCache.requireVersion();
        DrgFacts facts = new DrgFacts(groupIcd, mainOpers, otherDiags, otherOpers,
                s.getGender(), s.getAge(), s.getAgeUnit(), s.getBirthWeight());
        DrgGrouper.GroupResult g = grouper.group(facts, v);
        boolean grouped = g.grouped();
        // 支付标准 = 权重 × 费率：组表 pay_standard 只是同一口径的快照，费率改了要立刻体现，
        // 所以组表没落标准时按当前 drg.rate 现算；两者都没有就是 null，不拿 0 减实际费用冒充结余
        BigDecimal pay = g.payStandard() != null ? g.payStandard() : payByRate(g.weight());
        // 支付标准未下发时盈亏算不出来，留 null，不拿 0 减实际费用冒充超支
        BigDecimal profit = grouped && pay != null ? money(pay.subtract(actual)) : null;

        // upsert：每首页每版本一条，重跑覆盖（含软删行复活）
        DrgSimResult r = drgSimMapper.selectOne(new LambdaQueryWrapper<DrgSimResult>()
                .eq(DrgSimResult::getSummaryId, s.getSummaryId())
                .eq(DrgSimResult::getVersion, v)
                .last("LIMIT 1"));
        boolean create = r == null;
        String op = TextUtil.hasText(operator) ? operator : "system";
        if (create) {
            r = new DrgSimResult();
            r.setSummaryId(s.getSummaryId());
            r.setCreateBy(op);
        }
        r.setPatientName(s.getPatientName());
        r.setMainDiagCode(icd);
        r.setMainDiagName(icdName);
        r.setIsSurgery(s.getIsSurgery());
        r.setInpatientDays(s.getInpatientDays());
        r.setDrgCode(g.drgCode());
        r.setDrgName(g.drgName());
        r.setMdcCode(g.mdcCode());
        r.setVersion(v);
        r.setWeight(g.weight());
        r.setPayStandard(pay);
        r.setActualAmount(actual);
        r.setProfitAmount(profit);
        r.setSimStatus(g.ambiguous() ? DrgSimStatusEnum.AMBIGUOUS.getCode()
                : grouped ? DrgSimStatusEnum.GROUPED.getCode() : DrgSimStatusEnum.UNGROUPED.getCode());
        r.setRuleNote(drgGroupDiagnosis.explain(stdNote == null ? g.ruleNote() : stdNote + "。" + g.ruleNote(),
                facts, grouped, g.ambiguous()));
        r.setUpdateBy(op);
        // update_time 必须显式写：本仓没有 MetaObjectHandler，BaseEntity 上的 INSERT_UPDATE 填充不生效，
        // 靠列默认值只会在插入时落值。补跑链路拿 update_time 做冷却判定，不刷新就永远重算同一批前 50 条。
        r.setUpdateTime(LocalDateTime.now());
        if (create) {
            try {
                drgSimMapper.insert(r);
            } catch (DuplicateKeyException e) {
                // 并发 upsert 兜底：uk_summary(summary_id, version) 拦截了同键并发插入，
                // 说明另一事务已建行 —— 改为按 (summary_id, version) 覆盖，与「重跑覆盖」语义一致
                int rows = drgSimMapper.update(r, new LambdaUpdateWrapper<DrgSimResult>()
                        .eq(DrgSimResult::getSummaryId, r.getSummaryId())
                        .eq(DrgSimResult::getVersion, v));
                if (rows == 0) {
                    throw e;
                }
            }
        } else {
            drgSimMapper.updateById(r);
            // 未入组 / 歧义组 / 无量价时这些列必须是 NULL：MP 默认 NOT_NULL 更新策略会跳过 null 字段，
            // 上一轮的组名、权重、支付标准就留在行里，页面出现「0000 未入组却有支付标准、有结余」的假账。
            // 显式 set 一次，把该清的全清掉（这里刻意用 update 而不是 updateById）。
            drgSimMapper.update(null, new LambdaUpdateWrapper<DrgSimResult>()
                    .eq(DrgSimResult::getId, r.getId())
                    .set(DrgSimResult::getDrgCode, g.drgCode())
                    .set(DrgSimResult::getDrgName, g.drgName())
                    .set(DrgSimResult::getMdcCode, g.mdcCode())
                    .set(DrgSimResult::getWeight, g.weight())
                    .set(DrgSimResult::getPayStandard, pay)
                    .set(DrgSimResult::getProfitAmount, profit));
        }
        return new Outcome(r, null);
    }

    /**
     * 权重 × 当期费率（sys_config 的 drg.rate，元/权重）。
     *
     * <p>费率未配置或非法一律返回 null —— 结算金额宁可不显示，也不按零费率算出一个假的 0 元。
     */
    private BigDecimal payByRate(BigDecimal weight) {
        if (weight == null) {
            return null;
        }
        String raw = sysConfigService.getConfigValue(SystemConfigKeyConst.DRG_RATE, null);
        if (!TextUtil.hasText(raw)) {
            return null;
        }
        try {
            BigDecimal rate = new BigDecimal(raw.trim());
            return rate.signum() <= 0 ? null : money(weight.multiply(rate));
        } catch (NumberFormatException e) {
            log.warn("[DRG分组] 费率参数 drg.rate 不是合法数字：{}，本次不计算支付标准", raw);
            return null;
        }
    }

    /**
     * 是否是「位数不足」的缩写码：去掉小数点后 < 6 位（I50.9 / I21.0 / S09.9 都是这种）。
     *
     * <p>6 位是医保 2.0 诊断目录的最短收录位数，5 位及以下一定进不了精确比对。
     */
    private static boolean shortCode(String icd) {
        return icd.replace(".", "").length() < 6;
    }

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
}
