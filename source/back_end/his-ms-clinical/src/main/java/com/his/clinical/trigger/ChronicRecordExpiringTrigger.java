package com.his.clinical.trigger;

import com.his.clinical.service.ChronicRecordService;
import com.his.common.support.SystemOperatorContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 慢病档案到期复审提醒触发器（chronic-review 发送方）。
 *
 * <p>只催「即将到期」：有效期内不打扰；过期档案不再催（催也没法续，只能重新认定）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChronicRecordExpiringTrigger {

    /**
     * 提前提醒天数：留足一个月的复诊/复审窗口
     */
    private static final int NOTICE_DAYS_AHEAD = 30;

    private final ChronicRecordService chronicRecordService;

    @Scheduled(cron = "0 30 8 * * ?")
    public void scheduledNotifyExpiring() {
        try {
            SystemOperatorContext.bindSystemTask();
            int sent = chronicRecordService.notifyExpiringArchives(NOTICE_DAYS_AHEAD);
            if (sent > 0) {
                log.info("[慢病] 到期复审提醒已发 {} 条", sent);
            }
        } catch (Exception e) {
            // 定时任务失败只记日志：提醒是催办手段，不能影响任何业务线程
            log.error("[慢病] 到期复审提醒定时任务失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}
