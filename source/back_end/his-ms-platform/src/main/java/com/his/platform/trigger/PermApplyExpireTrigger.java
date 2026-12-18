package com.his.platform.trigger;

import com.his.common.support.SystemOperatorContext;
import com.his.platform.service.SysPermApplyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 临时授权到期触发器：每小时回收已到期岗位，每日 08:40 提醒 3 天内到期的授权。
 *
 * <p>为什么按小时回收而不是「当天 0 点一次」：失效日期是按天算的，
 * 0 点一次性回收会让「今天到期」的人在当天全天仍有权限，多出一整天的越权窗口。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PermApplyExpireTrigger {

    private final SysPermApplyService sysPermApplyService;

    /**
     * 每小时第 5 分钟回收：失效日期早于今天的申请单，岗位下线 + 状态回写 + 通知。
     */
    @Scheduled(cron = "0 5 * * * ?")
    public void scheduledRecycle() {
        try {
            SystemOperatorContext.bindSystemTask();
            int count = sysPermApplyService.expireAndRecycle();
            if (count > 0) {
                log.info("[权限回收] 定时回收完成，本次下线临时岗位 {} 个", count);
            }
        } catch (Exception e) {
            log.error("[权限回收] 定时回收失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }

    /**
     * 每日 08:40 提醒：3 天内到期且未提醒过的授权，同时通知申请人与被授权人。
     */
    @Scheduled(cron = "0 40 8 * * ?")
    public void scheduledRemind() {
        try {
            SystemOperatorContext.bindSystemTask();
            int count = sysPermApplyService.remindExpiring();
            if (count > 0) {
                log.info("[权限提醒] 到期提醒完成，本次提醒 {} 张申请单", count);
            }
        } catch (Exception e) {
            log.error("[权限提醒] 到期提醒失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}