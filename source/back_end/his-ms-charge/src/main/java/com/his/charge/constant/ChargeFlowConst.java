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

    /**
     * 调价单审批：财务科负责人初审（role:10058）→ 分档网关（审批层级>1 加院领导 role:10029）。
     */
    public static final String PRICE_CHANGE_APPROVAL = "PRICE_CHANGE_APPROVAL";

    /**
     * 市场调节价备案复核：财务科负责人（role:10058）单节点核对成本测算与备案价，通过才允许公示。
     */
    public static final String PRICE_FILING_REVIEW = "PRICE_FILING_REVIEW";

    /**
     * 欠费处置审批：医务科审核（role:10036，核临床合理性与身份）→ 财务科审批（role:10058，核金额与账务口径）。
     * <p>通过后单据落「2-待核销」，由财务科在欠费管控页执行核销，核销额才从欠费口径扣减。
     */
    public static final String ARREARS_DISPOSAL = "ARREARS_DISPOSAL";

    private ChargeFlowConst() {
    }
}