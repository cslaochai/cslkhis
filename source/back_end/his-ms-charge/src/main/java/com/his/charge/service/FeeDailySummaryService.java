package com.his.charge.service;

import java.time.LocalDate;

/**
 * 费用日汇总维护。
 */
public interface FeeDailySummaryService {

    /**
     * 重算一天（事务内清空 + 从明细重算），幂等。
     *
     * @return 重算出的汇总行数
     */
    int rebuildDay(LocalDate statDate);

    /**
     * 补齐历史缺口：从汇总表已覆盖的最后一天 + 1 起，最多补 {@code maxDays} 天。
     *
     * @return 实际补齐的天数
     */
    int backfill(int maxDays);

    /**
     * 全量补齐到今天（首次上线/手工回补用），不做天数限制。
     *
     * @return 实际补齐的天数
     */
    int backfillAll();
}
