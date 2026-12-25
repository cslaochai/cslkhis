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
}
