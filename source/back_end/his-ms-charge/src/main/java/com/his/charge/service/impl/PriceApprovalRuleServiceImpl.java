package com.his.charge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.charge.entity.SysPriceApprovalRule;
import com.his.charge.mapper.SysPriceApprovalRuleMapper;
import com.his.charge.service.PriceApprovalRuleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * 价格审批规则实现。
 *
 * <p>匹配方式：取该价格属性下（含「不限」通配）幅度上限最小且能覆盖当前幅度的一档；
 * 一档都不命中说明幅度超出常规授权，一律按最高层级（价格管理委员会）走——
 * 缺配置时宁可升级审批，也不能因为没配规则就把大额调价放过去。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PriceApprovalRuleServiceImpl implements PriceApprovalRuleService {

    private static final int DEFAULT_PRICE_TYPE = 1;

    private final SysPriceApprovalRuleMapper ruleMapper;

    @Override
    public int matchLevel(Integer priceType, BigDecimal absRate) {
        int type = Objects.isNull(priceType) ? DEFAULT_PRICE_TYPE : priceType;
        BigDecimal rate = Objects.isNull(absRate) ? BigDecimal.ZERO : absRate;

        LambdaQueryWrapper<SysPriceApprovalRule> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysPriceApprovalRule::getStatus, 1)
                .and(w -> w.eq(SysPriceApprovalRule::getPriceType, type)
                        .or().isNull(SysPriceApprovalRule::getPriceType))
                .ge(SysPriceApprovalRule::getMaxAbsRate, rate)
                .orderByAsc(SysPriceApprovalRule::getMaxAbsRate)
                .orderByAsc(SysPriceApprovalRule::getSortOrder);
        List<SysPriceApprovalRule> rules = ruleMapper.selectList(wrapper);
        if (rules.isEmpty()) {
            log.warn("价格审批规则缺配置：priceType={}, 幅度={}，按最高层级处理", type, rate);
            return 3;
        }
        Integer level = rules.get(0).getApprovalLevel();
        return Objects.isNull(level) ? 3 : level;
    }

    @Override
    public String levelLabel(Integer level) {
        if (Objects.isNull(level)) {
            return "";
        }
        return switch (level) {
            case 1 -> "财务科负责人审批";
            case 2 -> "财务科负责人初审 + 院领导审批";
            case 3 -> "财务科负责人初审 + 院领导审批";
            default -> "未知(" + level + ")";
        };
    }
}