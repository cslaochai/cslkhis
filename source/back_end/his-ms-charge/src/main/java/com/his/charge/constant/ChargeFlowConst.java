package com.his.charge.constant;

/**
 * 收费域发起的工作流编码。
 * <p>与 sys_flow_definition.flow_code 逐字一致，改这里必须同步铺底 SQL / 增量 SQL。
 */
public final class ChargeFlowConst {

    /**
     * 退费申请审批：收费处复核（role:10015）→ 金额网关（>1000 加院领导 role:10029）。
     */
    public static final String REFUND_APPLY = "REFUND_APPLY";

    private ChargeFlowConst() {
    }
}