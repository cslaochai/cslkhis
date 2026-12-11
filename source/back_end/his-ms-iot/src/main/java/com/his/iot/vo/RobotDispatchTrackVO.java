package com.his.iot.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 发起人视角的配送单追踪卡。
 * <p>
 * 与调度台的 {@link RobotDispatchOrderVO} 分开：站点端叫车只需要「我的单走到哪了」——
 * 状态、车在哪、排队第几、还要多久、什么时候签收，不需要派单人/行程回执这类调度字段。
 */
@Data
public class RobotDispatchTrackVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String orderNo;

    /** 状态：1-待调度 2-已派单 3-配送中 4-已签收 5-已取消 6-异常 */
    private Integer status;
    private String statusLabel;

    private Integer priority;
    private String priorityLabel;

    private String goodsType;
    private String goodsName;
    private Integer boxCount;
    private Double loadKg;

    private String fromStation;
    private String toStation;
    private Integer toFloor;

    private String robotNo;
    private String robotName;

    /** 机器人实时运行状态（遥测原文）：IDLE / DELIVERING / WAITING_ELEVATOR / SIGNING / CHARGING… */
    private String robotState;
    private String robotStateLabel;

    /** 机器人当前位置（遥测 location，如「12F 内科病区走廊」） */
    private String robotLocation;

    /** 机器人电量(%) */
    private Double robotBattery;

    /** 待调度时的排队位次（1 = 下一张就派它）；已派车及之后的单为空 */
    private Integer queuePosition;

    /** 等待/异常原因（现算的整句，给人看）：排队第 2 位 · 车队暂无空闲车，出队后自动接单 */
    private String waitNote;

    /** 已用时(秒)：在途从落单算到现在，已结束取全程用时 */
    private Integer elapsedSec;

    /** 同路线历史平均全程(秒)，样本不足 3 张时为空（前端不展示，不猜 ETA） */
    private Integer referenceSec;

    private String signer;

    private LocalDateTime createTime;
    private LocalDateTime dispatchTime;
    private LocalDateTime completeTime;

    /** 执行轨迹，按时间升序，只含已发生的节点 */
    private List<RobotDispatchTraceVO> trace;
}