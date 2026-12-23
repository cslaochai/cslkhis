package com.his.charge.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 医保事前审核结果明细（3101/3102 volainfo 逐条落库）
 *
 * <p>与局端 mif_precheck_result 同口径：局端记「我发了什么规则、命中了什么」，
 * 院内记「哪张账单、哪个项目被提示、窗口怎么处理」，两侧按 rule_code + biz_no 对账。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_yb_precheck_result")
public class BizYbPrecheckResult extends BaseEntity {

    /** 3101/3102 交易流水号 */
    private String tradeNo;

    /** 审核环节（1-事前开单/预结算 2-事中结算后明细审核） */
    private Integer stage;

    /** 业务键（门诊=账单号 住院=就医登记号） */
    private String bizNo;

    /** 账单号 */
    private String billNo;

    /** 就诊类型（1-门诊 2-住院） */
    private Integer encounterType;

    /** 患者ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    /** 患者姓名（快照） */
    private String patientName;

    /** 局端规则编码（PRECHK_*） */
    private String ruleCode;

    /** 规则名称 */
    private String ruleName;

    /** 项目医保编码 */
    private String itemCode;

    /** 项目名称 */
    private String itemName;

    /** 局端提示原文 */
    private String promptText;

    /** 涉及金额（元） */
    private BigDecimal involveAmount;

    /** 处理状态（0-未处理 1-已确认 2-已忽略） */
    private Integer handleStatus;

    /** 处理人 */
    private String handleBy;

    /** 处理时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime handleTime;

    /** 命中时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime hitTime;

    /** 逻辑删除标志（0-正常 1-删除） */
    @TableLogic
    private Integer delFlag;

    /** 备注 */
    private String remark;
}
