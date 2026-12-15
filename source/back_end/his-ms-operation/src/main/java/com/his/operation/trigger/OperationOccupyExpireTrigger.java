package com.his.operation.trigger;

import com.his.common.support.SystemOperatorContext;
import com.his.operation.service.OperationApplyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 手术占位超时释放触发器。
 *
 * <p>排台只是"占住"间与时段，24 小时内审批与定版没走完就得把资源还给别人——
 * 否则一条做不了的单能永久霸占手术间，排台总表上看不出来、实际排不进去。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OperationOccupyExpireTrigger {

    private final OperationApplyService operationApplyService;

    @Scheduled(cron = "0 7 * * * ?")
    public void scheduledReleaseExpired() {
        try {
            SystemOperatorContext.bindSystemTask();
            int released = operationApplyService.expireOccupied();
            if (released > 0) {
                log.info("[手术占位] 超时释放 {} 条", released);
            }
        } catch (Exception e) {
            // 定时任务失败只记日志，不能拖住调度线程
            log.error("[手术占位] 超时释放失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}