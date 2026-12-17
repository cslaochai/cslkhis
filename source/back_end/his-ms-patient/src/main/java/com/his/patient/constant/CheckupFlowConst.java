package com.his.patient.constant;

/**
 * 体检模块发起的工作流编码。
 * <p>与 sys_flow_definition.flow_code 逐字一致，改这里必须同步铺底 SQL / 增量 SQL。
 */
public final class CheckupFlowConst {

    /**
     * 体检套餐定价审批：
     * 物价审核（财务科负责人 role:10058）→ 调价网关（新增套餐 或 让利额 > 100 元加院领导 role:10029）→ 结束。
     * 审批动作在统一待办处理，流程终态由 CheckupPackageFlowResultHandler 回写套餐审核状态。
     */
    public static final String CHECKUP_PACKAGE_PRICE = "CHECKUP_PACKAGE_PRICE";

    /**
     * 让利额（原价合计 − 套餐价）超过该值需加院领导审批（与流程网关 condition_expr 口径一致）。
     */
    public static final String DISCOUNT_AMOUNT_VAR = "discountAmount";

    /**
     * 是否首次提交（从未审批过的新套餐需加院领导审批）。
     */
    public static final String IS_NEW_VAR = "isNew";

    private CheckupFlowConst() {
    }
}