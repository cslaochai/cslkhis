package com.his.inpatient.trigger;

import com.his.common.support.SystemOperatorContext;
import com.his.inpatient.service.ReferralService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 双向转诊「待确认」超时 → 催转诊协调人的定时触发器（duty-coord 的发送方之一，sql/169、sql629）。
 *
 * <p>每 30 分钟扫一轮只负责「及时发现」；同一张单对同一人 24 小时才提醒一次（service 内判重）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReferralDutyEscalateTrigger {

    private final ReferralService referralService;

    @Scheduled(cron = "0 */30 * * * ?")
    public void scheduledEscalatePending() {
        try {
            SystemOperatorContext.bindSystemTask();
            referralService.escalatePending();
        } catch (Exception e) {
            // 催办不能带崩任何业务线程
            log.error("[双向转诊] 定时催办任务失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}
