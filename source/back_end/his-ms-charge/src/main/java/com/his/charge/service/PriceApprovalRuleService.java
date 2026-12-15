package com.his.charge.service;

import java.math.BigDecimal;

/**
 * 价格审批规则：把「这单该谁批」从代码里挪到配置表。
 */
public interface PriceApprovalRuleService {

    /**
     * 按价格属性 + 调整幅度命中审批层级。
     *
     * @param priceType 价格属性（1-政府指导价 2-市场调节价 3-试行价），空按政府指导价
     * @param absRate   调整幅度绝对值（0.08 = 8%）
     * @return 审批层级：1-物价科负责人 2-分管副院长 3-价格管理委员会
     */
    int matchLevel(Integer priceType, BigDecimal absRate);

    /**
     * 层级名称，用于单据展示
     */
    String levelLabel(Integer level);
}