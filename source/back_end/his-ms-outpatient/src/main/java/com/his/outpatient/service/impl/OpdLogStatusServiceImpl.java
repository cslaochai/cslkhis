package com.his.outpatient.service.impl;

import com.his.outpatient.mapper.ClincOpdLogMapper;
import com.his.outpatient.service.OpdLogStatusService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/**
 * 就诊状态冗余列同步。真正的口径在 {@code ClincOpdLogMapper.xml#logStatusExpr}，
 * 这里只负责挑入口；查询侧与写入侧 include 同一段 SQL，改口径不用改两处。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OpdLogStatusServiceImpl implements OpdLogStatusService {

    private final ClincOpdLogMapper clincOpdLogMapper;

    @Override
    public void refresh(Long registId) {
        if (registId == null) {
            return;
        }
        clincOpdLogMapper.syncLogStatusByIds(List.of(registId));
    }

    @Override
    public void refreshByBill(Long billId) {
        if (billId == null) {
            return;
        }
        clincOpdLogMapper.syncLogStatusByBill(billId);
    }

    @Override
    public void refreshByVisitDate(LocalDate visitDate) {
        if (visitDate == null) {
            return;
        }
        clincOpdLogMapper.syncLogStatusByVisitDate(visitDate);
    }

    /** 单批写回条数上限：一批只锁这么多行，对账与挂号/签到抢锁的窗口才够小 */
    private static final int RECONCILE_BATCH_SIZE = 500;

    /** 单轮对账最多写回几批，防止异常情况下无限刷（正常窗口内的漂移行是 0） */
    private static final int RECONCILE_MAX_ROUNDS = 20;

    @Override
    public void refreshSinceDays(int days) {
        LocalDate fromDate = LocalDate.now().minusDays(Math.max(1, days));
        // 先读后写：漂移行由普通查询挑出（一致性读，不加锁），再按主键小批量写回。
        // 不能直接 UPDATE ... WHERE visit_date >= ?：窗口有近万行，UPDATE 会对扫描到的行
        // 全部加 next-key 锁并持有到提交，即使一行都不改也会挡住这期间的挂号与签到。
        int written = 0;
        for (int round = 0; round < RECONCILE_MAX_ROUNDS; round++) {
            List<Long> driftIds = clincOpdLogMapper.selectLogStatusDriftIds(fromDate, RECONCILE_BATCH_SIZE);
            if (driftIds.isEmpty()) {
                break;
            }
            written += clincOpdLogMapper.syncLogStatusByIds(driftIds);
            if (driftIds.size() < RECONCILE_BATCH_SIZE) {
                break;
            }
        }
        if (written > 0) {
            log.info("[就诊状态对账] 就诊日 {} 起的行已重算 {} 条", fromDate, written);
        }
    }
}
