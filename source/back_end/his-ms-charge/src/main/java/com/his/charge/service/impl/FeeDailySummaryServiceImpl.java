package com.his.charge.service.impl;

import com.his.charge.mapper.BizFeeDailySummaryMapper;
import com.his.charge.service.FeeDailySummaryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * 费用日汇总维护实现：整段重算，不做增量累加。
 *
 * <p>整段重算而不是 {@code amount = amount + delta}：收费链路有记账、红冲、整单撤销、
 * 结算回写四条写入路径，任何一条漏改增量就是账不平；重算是幂等的，跑十遍结果一样。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeeDailySummaryServiceImpl implements FeeDailySummaryService {

    private final BizFeeDailySummaryMapper mapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int rebuildDay(LocalDate statDate) {
        // 先清后插：若某维度组合当天从有变无（整段红冲），不清就会残留旧值
        mapper.deleteByDate(statDate);
        return mapper.insertDay(statDate);
    }

    @Override
    public int backfill(int maxDays) {
        LocalDate today = LocalDate.now();
        LocalDate last = mapper.maxStatDate();
        LocalDate start = last != null ? last.plusDays(1) : mapper.minFeeDate();
        if (start == null || start.isAfter(today)) {
            return 0;
        }
        int done = 0;
        LocalDate cursor = start;
        while (done < maxDays && !cursor.isAfter(today)) {
            rebuildDay(cursor);
            cursor = cursor.plusDays(1);
            done++;
        }
        return done;
    }

    @Override
    public int backfillAll() {
        LocalDate today = LocalDate.now();
        LocalDate start = mapper.minFeeDate();
        if (start == null) {
            return 0;
        }
        int done = 0;
        LocalDate cursor = start;
        while (!cursor.isAfter(today)) {
            rebuildDay(cursor);
            cursor = cursor.plusDays(1);
            done++;
        }
        log.info("[费用日汇总] 全量补齐 {} 天（{} → {}）", done, start, today);
        return done;
    }
}
