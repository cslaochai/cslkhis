package com.his.iot.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 配送轨迹节点（发起人视角的「快递式」进度）。
 * <p>
 * 节点只由真实事实生成：单据自身的落单/派车/签收时间，以及机器人回传的执行事件（装车、等梯、起送）。
 * 没发生的节点不入列表——不补「预计已到达」这种假进度，用户看到的每一行都对应一条库里的时间。
 */
@Data
public class RobotDispatchTraceVO {

    /** 节点码：SUBMITTED / DISPATCHED / CARGO_LOADED / TASK_START / ELEVATOR_WAIT / TASK_RESUME / CARGO_UNLOAD / SIGNED / ABNORMAL / CANCELLED */
    private String code;

    /** 节点标题 */
    private String label;

    /** 发生时间 */
    private LocalDateTime ts;

    /** 节点说明：机器人原话（已去掉单号前缀）或签收人/异常原因，空串表示无补充 */
    private String note;
}