package com.his.clinical.trigger;

import com.his.clinical.service.InfectiousReportService;
import com.his.common.support.SystemOperatorContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 传染病报卡超时限催报的触发器（infectious-report 发送方）。
 * <p>
 * 催报对象是「已开卡、过了 report_deadline 仍停在待审核」的卡，收件人是开卡医师——
 * 审核在公卫科，卡压在待审核说明医师那张卡还没人看，催的是医师补齐/公卫科推进。
 * 与 controller 的手工补跑同一条 service，按天幂等在 service 内做。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InfectiousReportOverdueTrigger {

    private final InfectiousReportService infectiousReportService;

    @Scheduled(cron = "0 30 9 * * ?")
    public void scheduledNotifyOverdue() {
        try {
            SystemOperatorContext.bindSystemTask();
            infectiousReportService.notifyOverdue();
        } catch (Exception e) {
            // 催报是提醒手段，失败只记日志，不能带崩调度线程
            log.error("[传染病报卡] 逾时催报定时任务失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}
