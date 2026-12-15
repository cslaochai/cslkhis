package com.his.outpatient.trigger;

import com.his.common.support.SystemOperatorContext;
import com.his.outpatient.service.EmergencyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 急诊班次自动承接：医生到点下班，患者不该跟着他"下班"。
 *
 * <p>与 {@link EmergencyWaitEscalateTrigger} 分开两个类：那边是"催人"（超时升级），
 * 这边是"改归属"（换责任人 + 落交班单）。一类会写库改事实、一类只发提醒，
 * 混在一个 cron 里排查「为什么责任医生变了」时得多看一半代码。
 *
 * <p>频率取 5 分钟：班次边界（08:00 / 16:00 / 00:00）最迟 5 分钟内完成承接，
 * 且承接条件本身幂等（接完的行不再满足"不在岗"），重复跑没有副作用。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmergencyShiftTakeOverTrigger {

    private final EmergencyService emergencyService;

    @Scheduled(cron = "30 */5 * * * ?")
    public void scheduledTakeOverByShift() {
        try {
            SystemOperatorContext.bindSystemTask();
            int moved = emergencyService.autoTakeOverByShift();
            if (moved > 0) {
                log.info("[急诊交班] 本轮班次自动承接 {} 人", moved);
            }
        } catch (Exception e) {
            // 定时任务失败只记日志：承接是补位动作，绝不能把业务线程带下去
            log.error("[急诊交班] 班次自动承接定时任务失败：{}", e.getMessage(), e);
        } finally {
            SystemOperatorContext.clear();
        }
    }
}
