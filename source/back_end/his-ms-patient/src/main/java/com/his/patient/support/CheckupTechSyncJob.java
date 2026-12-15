package com.his.patient.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.patient.entity.BizCheckupRecord;
import com.his.patient.mapper.BizCheckupRecordMapper;
import com.his.patient.service.impl.CheckupTechSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 体检结果拉取兜底：没人在体检页面打开详情时，医技审核完的结果也能自动落回体检。
 *
 * <p>只扫还在检查中/待总检、且挂了医技单的登记，单次最多 200 条，避免长事务。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CheckupTechSyncJob {

    private final BizCheckupRecordMapper bizCheckupRecordMapper;

    private final CheckupTechSyncService checkupTechSyncService;

    @Scheduled(initialDelay = 60_000L, fixedDelay = 30_000L)
    public void syncAuditedTechResults() {
        List<BizCheckupRecord> records = bizCheckupRecordMapper.selectList(new LambdaQueryWrapper<BizCheckupRecord>()
                .in(BizCheckupRecord::getRecordStatus, 1, 2, 3)
                .eq(BizCheckupRecord::getDelFlag, 0)
                .inSql(BizCheckupRecord::getId,
                        "SELECT record_id FROM biz_checkup_result WHERE del_flag = 0 AND tech_record_id > 0")
                .orderByAsc(BizCheckupRecord::getId)
                .last("LIMIT 200"));
        for (BizCheckupRecord record : records) {
            try {
                checkupTechSyncService.syncRecord(record.getId());
            } catch (Exception e) {
                // 单条失败不影响下一轮：医技侧可能正在审核，事务冲突下轮会再拉
                log.warn("[体检] 医技结果同步失败 recordNo={} {}: {}", record.getRecordNo(),
                        e.getClass().getSimpleName(), e.getMessage());
            }
        }
    }
}