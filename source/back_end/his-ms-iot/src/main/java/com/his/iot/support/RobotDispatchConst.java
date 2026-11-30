package com.his.iot.support;

/**
 * 机器人调度口径常量（技术阈值，不是码值，不枚举化）。
 */
public final class RobotDispatchConst {

    /** 单车额定载重(kg)：仿真 4 箱 × 3.6kg ≈ 14.4kg，留 15kg 余量。 */
    public static final double NOMINAL_PAYLOAD_KG = 15.0d;

    /** 低电回桩阈值(%)：低于此值必须回桩补能，任何状态都不接单（与设备侧回桩线一致）。 */
    public static final double CHARGE_START_BATTERY = 20d;

    /** 离桩接单阈值(%)：充电中的车充到此值才允许参与派单；设备侧正常会自行转空闲，这里是真机兜底。 */
    public static final double CHARGE_RELEASE_BATTERY = 70d;

    /** 返程余量(%)：接单后跑完这趟回到桩上，至少还要剩这么多，才允许接单。 */
    public static final double RETURN_RESERVE_BATTERY = 15d;

    /** 一趟基准耗电(%)：再按楼层差、载重折算。真机跑出回执后可用 odometerM 回归真实系数。 */
    public static final double TRIP_BASE_COST_PCT = 4d;

    /** 每跨一层楼的耗电(%)：乘梯占一段固定时间，比平地跑贵。 */
    public static final double TRIP_COST_PCT_PER_FLOOR = 0.4d;

    /** 每公斤载重的耗电(%)：轻载与满载的差额，按单车额定 15kg 折算也就 1.5 个点。 */
    public static final double TRIP_COST_PCT_PER_KG = 0.1d;

    /** 单趟耗电估算上限(%)：估过头会把正常的车全拦在门外，宁松勿紧。 */
    public static final double TRIP_MAX_ESTIMATE_PCT = 12d;

    /** 充电速率(%/分钟)：只用于给「还要几分钟可派」估 ETA，与设备侧 75%/h 对齐。 */
    public static final double CHARGE_PCT_PER_MINUTE = 1.25d;

    private RobotDispatchConst() {
    }
}
