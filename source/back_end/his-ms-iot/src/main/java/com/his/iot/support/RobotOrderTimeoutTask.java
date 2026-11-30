package com.his.iot.support;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.his.iot.entity.IotRobotDispatchOrder;
import com.his.iot.mapper.IotRobotDispatchOrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 配送单超时兜底。
 *
 * <p>派单是机器人唯一的驱动方式，但只要单子停在「已派单」或「配送中」，HIS 就一直把那台车
 * 当成忙碌，车再也接不到新任务。仿真进程重启、调试断点、机器休眠都会留下这种孤儿单——
 * 以前只能手工改库，这里补两条自动规则：
 *
 * <ol>
 *   <li>已派单（2）超过 30 分钟没收到 TASK_START 回执 → 置异常（6），释放 robot_no；</li>
 *   <li>配送中（3）超过 30 分钟没有任何进展 → 置异常（6），释放 robot_no。</li>
 * </ol>
 *
 * <p>为什么阈值是 30 分钟：一趟配送最长约 13 分钟（装货 28s + 走廊 135m + 电梯排队
 * 最长 5 分钟 + 乘梯 + 逐箱签收），30 分钟足够覆盖最坏情况；连 30 分钟都没有任何回执，
 * 基本可以断定机器人没收到指令或已掉线。异常单不再自动重派，交给需求发生器继续造新单。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RobotOrderTimeoutTask {

    /** 1 待调度 / 2 已派单 / 3 配送中 / 6 异常，与 biz_robot_dispatch_order.status 口径一致。 */
    private static final int STATUS_ASSIGNED = 2;
    private static final int STATUS_DELIVERING = 3;
    private static final int STATUS_ABNORMAL = 6;

    private static final String OPERATOR = "system:robotTimeout";
    private static final int ASSIGN_TIMEOUT_MINUTES = 30;
    private static final int TRANSIT_TIMEOUT_MINUTES = 30;

    private final IotRobotDispatchOrderMapper orderMapper;

    @Scheduled(initialDelay = 60_000, fixedDelay = 60_000)
    public void guard() {
        LocalDateTime now = LocalDateTime.now();
        releaseUnacked(now);
        releaseStaleTransit(now);
    }

    /** 已派单长时间无回执：车大概率没收到指令，释放出来给别的单。 */
    private void releaseUnacked(LocalDateTime now) {
        try {
            LambdaUpdateWrapper<IotRobotDispatchOrder> uw = new LambdaUpdateWrapper<IotRobotDispatchOrder>()
                    .eq(IotRobotDispatchOrder::getStatus, STATUS_ASSIGNED)
                    .lt(IotRobotDispatchOrder::getUpdateTime, now.minusMinutes(ASSIGN_TIMEOUT_MINUTES))
                    .set(IotRobotDispatchOrder::getStatus, STATUS_ABNORMAL)
                    .set(IotRobotDispatchOrder::getRobotNo, null)
                    .set(IotRobotDispatchOrder::getCancelReason, "派单超时未回执，系统释放车辆")
                    .set(IotRobotDispatchOrder::getCompleteTime, now)
                    .set(IotRobotDispatchOrder::getUpdateBy, OPERATOR)
                    .set(IotRobotDispatchOrder::getUpdateTime, now)
                    .setSql("remark = concat(ifnull(remark, ''), ' | 已派单 " + ASSIGN_TIMEOUT_MINUTES + " 分钟无回执，系统转异常')");
            int rows = orderMapper.update(null, uw);
            if (rows > 0) {
                log.warn("派单超时兜底：{} 张已派单无回执任务转异常，车辆已释放", rows);
            }
        } catch (Exception e) {
            log.warn("派单超时兜底执行失败：{}", e.getMessage());
        }
    }

    /** 配送中长时间没有任何进展：按在途丢失处理。 */
    private void releaseStaleTransit(LocalDateTime now) {
        try {
            LambdaUpdateWrapper<IotRobotDispatchOrder> uw = new LambdaUpdateWrapper<IotRobotDispatchOrder>()
                    .eq(IotRobotDispatchOrder::getStatus, STATUS_DELIVERING)
                    .lt(IotRobotDispatchOrder::getUpdateTime, now.minusMinutes(TRANSIT_TIMEOUT_MINUTES))
                    .set(IotRobotDispatchOrder::getStatus, STATUS_ABNORMAL)
                    .set(IotRobotDispatchOrder::getRobotNo, null)
                    .set(IotRobotDispatchOrder::getCancelReason, "在途超时，系统关闭")
                    .set(IotRobotDispatchOrder::getCompleteTime, now)
                    .set(IotRobotDispatchOrder::getUpdateBy, OPERATOR)
                    .set(IotRobotDispatchOrder::getUpdateTime, now)
                    .setSql("remark = concat(ifnull(remark, ''), ' | 在途 " + TRANSIT_TIMEOUT_MINUTES + " 分钟无进展，系统转异常')");
            int rows = orderMapper.update(null, uw);
            if (rows > 0) {
                log.warn("在途超时兜底：{} 张配送中任务转异常，车辆已释放", rows);
            }
        } catch (Exception e) {
            log.warn("在途超时兜底执行失败：{}", e.getMessage());
        }
    }
}
