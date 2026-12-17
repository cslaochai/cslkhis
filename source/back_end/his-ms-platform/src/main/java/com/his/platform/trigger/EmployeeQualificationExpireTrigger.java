package com.his.platform.trigger;

import com.his.common.support.SystemOperatorContext;
import com.his.platform.service.EmployeeQualificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 员工资格证书到期预警触发器：每日 08:30 扫描临期/已过期证书并通知医务科/护理部。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmployeeQualificationExpireTrigger {

    private final EmployeeQualificationService employeeQualificationService;

    @Scheduled(cron = "0 30 8 * * ?")
    public void scheduledNotifyExpiring() {
        try {
            SystemOperatorContext.bindSystemTask();
            int count = employeeQualificationService.notifyExpiring();
            if (count > 0) {
                log.info("[资格证书预警] 定时扫描完成，本次新预警证书 {} 本", count);
            }
        } catch (Exception e) {
            log.error("[资格证书预警] 定时扫描失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}