package com.his.charge.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 价格审批规则（调价单该由谁批）。
 *
 * <p>真实医院不是所有调价都上院长办公会：幅度小的由物价科负责人复核，中等的报分管副院长，
 * 大幅调整或超区间才上价格管理委员会。本表就是这条分级的配置载体——
 * 按价格属性 + 幅度区间配一档，命中即定审批层级，避免把审批人写死在代码里。
 */
@Data
@TableName("sys_price_approval_rule")
public class SysPriceApprovalRule implements Serializable {

    @TableId
    private Long id;

    /**
     * 规则名称
     */
    private String ruleName;

    /**
     * 价格属性：1-政府指导价 2-市场调节价 3-试行价；NULL 表示不限
     */
    private Integer priceType;

    /**
     * 命中上限（幅度绝对值，0.0500 = 5% 以内）：取下限大于该值的第一档
     */
    private BigDecimal maxAbsRate;

    /**
     * 审批层级：1-物价科负责人 2-分管副院长 3-价格管理委员会
     */
    private Integer approvalLevel;

    /**
     * 该层级需要的权限码
     */
    private String approvePermission;

    /**
     * 排序（升序取第一条命中）
     */
    private Integer sortOrder;

    /**
     * 状态：0-停用 1-启用
     */
    private Integer status;

    /**
     * 逻辑删除：0-正常 1-删除
     */
    @TableLogic
    private Integer delFlag;

    private String remark;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}