package com.his.iot.constant;

/**
 * 物联网/设备模块发起的工作流编码。
 * <p>与 sys_flow_definition.flow_code 逐字一致，改这里必须同步铺底 SQL / 增量 SQL。
 */
public final class IotFlowConst {

    /**
     * 设备租借审批：
     * 设备科审批（设备与供应室管理员 role:10049 或签）→ 结束。
     * 审批动作在统一待办处理，流程终态由 DeviceRentalFlowResultHandler 回写申请单状态。
     */
    public static final String DEVICE_RENTAL = "DEVICE_RENTAL";

    private IotFlowConst() {
    }
}