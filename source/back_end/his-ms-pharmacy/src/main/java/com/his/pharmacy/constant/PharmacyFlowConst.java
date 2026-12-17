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

    /**
     * 药品入库审核：药事复核（药剂师 role:10016 / 临床药师 role:10024 或签）→ 结束。
     */
    public static final String DRUG_INBOUND = "DRUG_INBOUND";

    /**
     * 入库单被审批驳回时写入 cancel_reason 的前缀。
     * <p>单据状态只能落 4-已取消（没有「已驳回」档），用前缀区分「审批驳回」与「制单人主动取消」，
     * 页面据此决定是否给「重新提交审批」按钮。改这里必须同步前端 DrugInboundView 的判断。
     */
    public static final String INBOUND_REJECT_REASON_PREFIX = "审批驳回：";

    private PharmacyFlowConst() {
    }
}