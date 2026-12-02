package com.his.iot.support;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.his.iot.entity.IotEvent;
import com.his.iot.mapper.IotEventMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 机器人历史告警自动消警（仿真环境兜底）。
 *
 * <p>派车选车的硬约束里有一条「存在未处理且级别≥2 的告警则不可派」，而告警一旦没人点「处理」
 * 就会一直挂着——仿真环境没人值守，跑几小时后 10 台车会攒出几千条历史告警，结果就是
 * 「当前没有可派机器人：10 台告警」，整支车队再也派不出去。
 *
 * <p>这里每 5 分钟把超过 20 分钟仍无人处理的机器人 2 级及以上告警归档，备注写清是系统自动消警，
 * 回查时能区分「人工处理」和「超时兜底」。真机环境要把这条关掉，告警必须人工确认。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RobotAlarmAutoResolveTask {

    private static final int STALE_MINUTES = 20;
    private static final String OPERATOR = "system:autoResolve";

    private final IotEventMapper eventMapper;

    @Scheduled(initialDelay = 120_000, fixedDelay = 300_000)
    public void resolveStaleRobotAlarms() {
        LocalDateTime now = LocalDateTime.now();
        try {
            LambdaUpdateWrapper<IotEvent> uw = new LambdaUpdateWrapper<IotEvent>()
                    .eq(IotEvent::getDeviceType, "robot")
                    .ge(IotEvent::getLevel, 2)
                    .eq(IotEvent::getHandledFlag, 0)
                    .lt(IotEvent::getTs, now.minusMinutes(STALE_MINUTES))
                    .set(IotEvent::getHandledFlag, 1)
                    .set(IotEvent::getHandleBy, OPERATOR)
                    .set(IotEvent::getHandleTime, now)
                    .set(IotEvent::getHandleRemark,
                            "机器人告警超 " + STALE_MINUTES + " 分钟未人工确认，仿真环境自动归档");
            int rows = eventMapper.update(null, uw);
            if (rows > 0) {
                log.warn("机器人历史告警自动消警：{} 条（超过 {} 分钟未处理）", rows, STALE_MINUTES);
            }
        } catch (Exception e) {
            log.warn("机器人告警自动消警失败：{}", e.getMessage());
        }
    }
}
