package com.his.workflow.trigger;

import com.his.common.support.SystemOperatorContext;
import com.his.workflow.service.FlowRuntimeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 待办超时催办触发器：每小时扫一次已过 due_time 的待办，推站内信给当前节点审批人。
 * <p>为什么要有它：审批节点虽然配了时限（sys_flow_node.timeout_hours），但没人扫就等于没时限——
 * 之前采购单能挂 44 小时、入库单能挂 27 小时，就是这层缺失。
 * <p>重发间隔 24 小时由服务层控制（biz_flow_task.remind_time + 站内信判重），本类只管按时叫醒。
 * 每 5 分钟扫一次而不是每小时：扫一次是纯索引查询，成本可以忽略，但「挂了 3 小时才提醒」
 * 和「挂了 5 分钟就提醒」在病房里是两件事。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FlowTaskOverdueRemindTrigger {

    private final FlowRuntimeService flowRuntimeService;

    @Scheduled(cron = "0 */5 * * * ?")
    public void scheduledRemindOverdue() {
        try {
            SystemOperatorContext.bindSystemTask();
            int pushed = flowRuntimeService.remindOverdueTasks();
            if (pushed > 0) {
                log.info("[流程催办] 本轮超时提醒送达 {} 条", pushed);
            }
        } catch (Exception e) {
            // 催办不能带崩任何业务线程
            log.error("[流程催办] 定时催办任务失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}
