package com.his.inpatient.trigger;

import com.his.common.support.SystemOperatorContext;
import com.his.inpatient.service.InpatientLeaveService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 住院请假逾期未销假催办触发器：每 5 分钟扫一次「已离院但过了预计返回时间仍未回院登记」的单。
 *
 * <p>系统判定的是「超时未登记回院」，不是患者实际位置——是否真的未归由护理岗床旁/电话核实。
 * 节流与收件人收口在服务层（同护士同单 2 小时一次）；多实例调度互斥由启动层
 * {@code ScheduledJobLockAspect} 统一加 Redis 锁，本类不单独处理。本类不能带崩业务线程。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InpatientLeaveOverdueTrigger {

    private final InpatientLeaveService inpatientLeaveService;

    @Scheduled(cron = "0 */5 * * * ?")
    public void scheduledScanOverdue() {
        try {
            SystemOperatorContext.bindSystemTask();
            int pushed = inpatientLeaveService.scanOverdueLeaves();
            if (pushed > 0) {
                log.info("[请假逾期] 本轮送达核实待办 {} 条", pushed);
            }
        } catch (Exception e) {
            log.error("[请假逾期] 定时扫描失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}
