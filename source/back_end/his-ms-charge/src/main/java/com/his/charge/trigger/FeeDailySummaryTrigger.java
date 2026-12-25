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
 * 费用日汇总 T+1 调度：每日低峰重算昨天及最近滚动窗口。
 *
 * <p>滚动窗口用于兜底跨日退款、红冲、支付/医保渠道延迟回调。白天不做全天
 * {@code INSERT ... SELECT}，避免汇总扫描与收费写事务争用费用行锁。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FeeDailySummaryTrigger {

    private final FeeDailySummaryService feeDailySummaryService;

    @Value("${his.fee.summary.enabled:true}")
    private boolean enabled;

    /**
     * 从昨天向前滚动重算的天数。
     */
    @Value("${his.fee.summary.rebuild-days:7}")
    private int rebuildDays;

    /**
     * 默认 02:10：避开 00:10 日结和 01:00 归档高峰。
     */
    @Scheduled(cron = "${his.fee.summary.cron:0 10 2 * * ?}")
    public void nightlyRebuild() {
        if (!enabled) {
            return;
        }
        try {
            SystemOperatorContext.bindSystemTask();
            LocalDate yesterday = LocalDate.now().minusDays(1);
            int days = Math.max(1, rebuildDays);
            int rows = 0;
            for (int i = 0; i < days; i++) {
                rows += feeDailySummaryService.rebuildDay(yesterday.minusDays(i));
            }
            log.info("[费用日汇总] 夜间滚动重算完成，{} 天，汇总 {} 行，截止日期 {}",
                    days, rows, yesterday);
        } catch (Exception e) {
            log.error("[费用日汇总] 夜间重算失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}
