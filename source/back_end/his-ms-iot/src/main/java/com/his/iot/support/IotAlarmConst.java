package com.his.iot.support;

/**
 * 设备告警口径常量。
 * <p>
 * 设备科责任范围是「全院设备资产」，与临床科室的「本科室患者设备」不是同一条广播链路：
 * 临床只关心挂在患者身上的泵/床垫/监护仪，设备科还要关心资产信标出区、设备离线、
 * 定位信号弱、维保到期这类与患者无关的异常，因此单独设一个总台广播 key。
 */
public final class IotAlarmConst {

    private IotAlarmConst() {
    }

    /**
     * 设备与供应室管理员角色编码（sys_role.role_code，对应 role_id 39）。
     * 只有当前生效岗位是这一角色时才订阅总台，兼岗不放开。
     */
    public static final String DEVICE_DEPT_ROLE_CODE = "10049";

    /**
     * 设备科总台广播 key。
     * 科室 ID 全为正数，0 不会与真实科室碰撞；只在 iot 内部使用，不对外暴露成科室参数。
     */
    public static final Long DEVICE_DEPT_BROADCAST_KEY = 0L;

    /**
     * 资产定位标签离线判定（秒）。与前端 STALE_MS=120s 同口径，避免页面显示「离线」而系统不提示。
     */
    public static final long ASSET_STALE_SECONDS = 120;

    /**
     * 其余联网设备离线判定（秒）。输液泵/监护仪 30 秒一条，180 秒足够容忍两三次丢包。
     */
    public static final long DEVICE_STALE_SECONDS = 180;

    /**
     * 离线/弱信号重复提示窗口（分钟）。设备持续离线不再每轮刷屏，30 分钟提醒一次。
     */
    public static final long REPEAT_ALERT_MINUTES = 30;

    /**
     * 定位信号弱阈值（RSSI dBm）。低于该值信标位置可信度不足，设备科需要现场核信号覆盖。
     */
    public static final int SIGNAL_WEAK_RSSI = -85;

    /**
     * 长期未上线豁免（小时）。超过该时长仍无上报的设备按「未接入」处理，不发离线告警，
     * 否则新装未调试设备会把设备科告警列表刷满。
     */
    public static final long NEVER_ONLINE_HOURS = 24;
}
