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
}
