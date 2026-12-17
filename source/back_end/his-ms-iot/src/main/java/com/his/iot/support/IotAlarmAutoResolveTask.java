package com.his.iot.support;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.his.common.enums.IotEventHandleStatusEnum;
import com.his.common.enums.IotEventLevelEnum;
import com.his.iot.entity.IotEvent;
import com.his.iot.mapper.IotEventMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 设备告警超时兜底消警（仿真环境）。
 *
 * <p>告警闭环有三条路：设备上报恢复事件（{@code IotAlarmRecovery}）、人工处理、以及这里的超时兜底。
 * 前两条靠真实事件驱动，仿真环境没人值守时告警只会一直挂着——「未处理」越积越多，
 * 活跃告警聚合（{@code IotEventMapper#selectActiveAlarmLevels}）的扫描量跟着涨，台账总览越来越慢。
 *
 * <p>两条规则分开，因为代价完全不同：
 * <ul>
 *   <li>机器人 20 分钟：派车硬约束要求「无未处理 2 级以上告警」，不清就整支车队派不出去，这是功能阻塞；</li>
 *   <li>其余设备 24 小时：不阻塞任何业务，只做「已忽略」归档，行保留在事件中心可查，也保留原始级别。</li>
 * </ul>
 * <p>默认关闭（{@code his.iot.alarm-auto-resolve-enabled=false}）：告警必须由真人登录 HIS 处理，
 * 处理人落的是登录人姓名；仿真环境由 cssimlab 的设备科岗位账号轮询调用 /iot/event/handle 闭环，
 * HIS 不再替人拍板、也不造「系统自动」这种假处理人。打开开关只用于没有仿真接盘的临时环境。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IotAlarmAutoResolveTask {

    /** 机器人超时窗口：与 {@code RobotDispatchServiceImpl} 的派车闸门对齐 */
    private static final int ROBOT_STALE_MINUTES = 20;
    // 仅显式打开开关时才会用到；正常口径不出现「系统」处理人
    private static final String OPERATOR_SYSTEM = "系统自动";

    private final IotEventMapper eventMapper;

    /** 总开关；默认关闭，告警只由真人（或仿真真人账号）走 handle 接口闭环 */
    @Value("${his.iot.alarm-auto-resolve-enabled:false}")
    private boolean enabled;

    /** 非机器人设备的兜底窗口（小时）；<=0 关闭 */
    @Value("${his.iot.alarm-auto-archive-hours:24}")
    private int archiveHours;

    @Scheduled(initialDelay = 120_000, fixedDelay = 300_000)
    public void resolve() {
        if (!enabled) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        resolveRobotAlarms(now);
        archiveStaleOtherAlarms(now);
    }

    private void resolveRobotAlarms(LocalDateTime now) {
        try {
            int rows = eventMapper.update(null, new LambdaUpdateWrapper<IotEvent>()
                    .eq(IotEvent::getDeviceType, "robot")
                    .ge(IotEvent::getLevel, IotEventLevelEnum.WARNING.getCode())
                    .eq(IotEvent::getHandledFlag, IotEventHandleStatusEnum.PENDING.getCode())
                    .lt(IotEvent::getTs, now.minusMinutes(ROBOT_STALE_MINUTES))
                    .set(IotEvent::getHandledFlag, IotEventHandleStatusEnum.HANDLED.getCode())
                    .set(IotEvent::getHandleBy, OPERATOR_SYSTEM)
                    .set(IotEvent::getHandleTime, now)
                    .set(IotEvent::getHandleRemark,
                            "机器人告警超 " + ROBOT_STALE_MINUTES + " 分钟未人工确认，仿真环境自动归档"));
            if (rows > 0) {
                log.warn("机器人历史告警自动消警：{} 条（超过 {} 分钟未处理）", rows, ROBOT_STALE_MINUTES);
            }
        } catch (Exception e) {
            // 定时任务：一条规则失败不能影响下一条
            log.warn("机器人告警自动消警失败：{}", e.getMessage());
        }
    }

    private void archiveStaleOtherAlarms(LocalDateTime now) {
        if (archiveHours <= 0) {
            return;
        }
        try {
            int rows = eventMapper.update(null, new LambdaUpdateWrapper<IotEvent>()
                    .ne(IotEvent::getDeviceType, "robot")
                    .ge(IotEvent::getLevel, IotEventLevelEnum.WARNING.getCode())
                    .eq(IotEvent::getHandledFlag, IotEventHandleStatusEnum.PENDING.getCode())
                    .lt(IotEvent::getTs, now.minusHours(archiveHours))
                    // 归档用「已忽略」而不是「已处理」：没人确认过的事不能记成人已处理，回查时一眼能分出来
                    .set(IotEvent::getHandledFlag, IotEventHandleStatusEnum.IGNORED.getCode())
                    .set(IotEvent::getHandleBy, OPERATOR_SYSTEM)
                    .set(IotEvent::getHandleTime, now)
                    .set(IotEvent::getHandleRemark,
                            "超 " + archiveHours + " 小时未处理，系统超时归档（仿真环境兜底）"));
            if (rows > 0) {
                log.warn("设备历史告警超时归档：{} 条（超过 {} 小时未处理）", rows, archiveHours);
            }
        } catch (Exception e) {
            log.warn("设备告警超时归档失败：{}", e.getMessage());
        }
    }
}