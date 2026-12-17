package com.his.operation.trigger;

import com.his.common.support.SystemOperatorContext;
import com.his.operation.service.OperationApplyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 跨日未完成手术台次超时结清触发器。
 *
 * <p>计划开始时间已过（早于今日零点）仍停在待排期 / 已排期 / 术前核对完成的台次，
 * 每天凌晨自动作废并写明原因（等同手术室当日停台登记）。不做这条兜底，
 * 过期的台次会永远挂在「手术器械清点·待建单」和排台总表里，越积越多。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperationStaleExpireTrigger {

    private final OperationApplyService operationApplyService;

    @Scheduled(cron = "0 20 0 * * ?")
    public void scheduledExpireStale() {
        try {
            SystemOperatorContext.bindSystemTask();
            int closed = operationApplyService.expireStale();
            if (closed > 0) {
                log.info("[手术超时结清] 跨日未完成台次自动作废 {} 条", closed);
            }
        } catch (Exception e) {
            // 定时任务失败只记日志，不能拖住调度线程
            log.error("[手术超时结清] 执行失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}