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

    @Override
    public void refreshSinceDays(int days) {
        LocalDate fromDate = LocalDate.now().minusDays(Math.max(1, days));
        int rows = clincOpdLogMapper.syncLogStatusSince(fromDate);
        if (rows > 0) {
            log.info("[就诊状态对账] 就诊日 {} 起的行已重算 {} 条", fromDate, rows);
        }
    }
}
