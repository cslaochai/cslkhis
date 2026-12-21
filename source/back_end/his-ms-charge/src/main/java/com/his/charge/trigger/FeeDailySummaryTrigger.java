package com.his.charge.trigger;

import com.his.charge.service.FeeDailySummaryService;
import com.his.common.support.SystemOperatorContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 费用日汇总维护调度：每 2 分钟重算「今天 + 昨天」，顺便补齐历史缺口。
 *
 * <p><b>为什么只重算这两天</b>：收费只可能落在今天；昨天用来兜跨天边界
 * （23:58 记的账，00:00 那轮重算时可能还没提交完）。更早的日期不会再变。
 *
 * <p><b>为什么要把历史补齐</b>：本表是新加的，冷启动时里面是空的，而看板要查近 30 日。
 * 每轮最多补 {@code backfill-days} 天，避免启动时长时间占 IO，几轮之后自动补齐，
 * 补齐后这段逻辑变成空转。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FeeDailySummaryTrigger {

    private final FeeDailySummaryService feeDailySummaryService;

    /**
     * 开关。压测需要完整明细口径时可置 false。
     */
    @Value("${his.fee.summary.enabled:true}")
    private boolean enabled;

    /**
     * 每轮最多补多少天历史（冷启动用）。
     *
     * <p>默认 20 天：87 天的存量补齐在 5 轮内完成（约 12 分钟），每轮约 26 秒，
     * 不会长时间占住 IO。补齐后本轮次变成空转。
     */
    @Value("${his.fee.summary.backfill-days:20}")
    private int backfillDays;

    /**
     * 每 2 分钟一轮：先补历史缺口，再重算今天和昨天。
     *
     * <p>initialDelay 30 秒，等应用跑完启动自检再开始，别和启动预热抢 IO。
     */
    @Scheduled(initialDelay = 30000L, fixedDelay = 120000L)
    public void rebuild() {
        if (!enabled) {
            return;
        }
        try {
            SystemOperatorContext.bindSystemTask();
            int filled = feeDailySummaryService.backfill(backfillDays);
            LocalDate today = LocalDate.now();
            feeDailySummaryService.rebuildDay(today);
            feeDailySummaryService.rebuildDay(today.minusDays(1));
            if (filled > 0) {
                log.info("[费用日汇总] 本轮补齐 {} 天，已重算今天({})与昨天", filled, today);
            }
        } catch (Exception e) {
            // 汇总失败不能带崩定时线程，下一轮继续
            log.error("[费用日汇总] 重算失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}
