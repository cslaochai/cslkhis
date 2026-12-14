package com.his.pharmacy.constant;

/**
 * 药房侧发起的工作流编码。
 * <p>与 sys_flow_definition.flow_code 逐字一致，改这里必须同步铺底 SQL / 增量 SQL。
 */
public final class PharmacyFlowConst {

    /**
     * 采购订单审批（药品 / 耗材 / 设备共用一个流程）：
     * 科室审批（role:10037）→ 金额网关（>5 万加院领导 role:10029）。
     */
    public static final String PURCHASE_ORDER = "PURCHASE_ORDER";

    private PharmacyFlowConst() {
    }
}