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
 * 体检结果的医技回填「兜底对账」，不是主路径。
 *
 * <p>主路径：医技审核落库 → 推 {@code TechResultPublishedDTO} → {@link CheckupTechResultListener} 当场回填。
 * 这里只捞「推送丢了」的少数单：挂了医技单但结果值仍为空（进程重启、监听异常、历史遗留）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CheckupTechSyncJob {

    private final BizCheckupRecordMapper bizCheckupRecordMapper;

    private final CheckupTechSyncService checkupTechSyncService;

    /**
     * 每 5 分钟对一次账，单轮最多 200 张，日志只打一条汇总。
     */
    @Scheduled(initialDelay = 300_000L, fixedDelay = 300_000L)
    public void reconcileMissingResults() {
        List<BizCheckupRecord> records = bizCheckupRecordMapper.selectList(new LambdaQueryWrapper<BizCheckupRecord>()
                .in(BizCheckupRecord::getRecordStatus, 1, 2, 3)
                .eq(BizCheckupRecord::getDelFlag, 0)
                .inSql(BizCheckupRecord::getId,
                        "SELECT record_id FROM biz_checkup_result WHERE del_flag = 0 AND tech_record_id > 0"
                                + " AND (result_value IS NULL OR result_value = '')")
                .orderByAsc(BizCheckupRecord::getId)
                .last("LIMIT 200"));
        if (records.isEmpty()) {
            return;
        }
        int filled = 0;
        for (BizCheckupRecord record : records) {
            try {
                if (checkupTechSyncService.syncRecord(record.getId())) {
                    filled++;
                }
            } catch (Exception e) {
                // 单条失败不影响下一轮：医技侧可能正在审核，事务冲突下次再对
                log.warn("[体检对账] 同步失败 recordNo={} {}: {}", record.getRecordNo(),
                        e.getClass().getSimpleName(), e.getMessage());
            }
        }
        log.info("[体检对账] 待补 {} 张，本轮补齐 {} 张", records.size(), filled);
    }
}
