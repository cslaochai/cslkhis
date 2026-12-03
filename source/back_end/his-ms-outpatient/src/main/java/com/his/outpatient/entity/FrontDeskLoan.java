package com.his.outpatient.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 导诊台便民物品借还记录（轮椅/平车/拐杖/雨伞/充电宝/小件寄存）。
 *
 * <p>借出登记、归还核销；「超期」由 status=借出中 且 due_time 已过现算，不落状态。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_frontdesk_loan")
public class FrontDeskLoan extends BaseEntity {

    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;

    /** 物品类别（1-轮椅 2-平车 3-拐杖 4-雨伞 5-充电宝 6-小件寄存 9-其他） */
    private Integer itemType;

    /** 物品名称/编号（如：3 号轮椅） */
    private String itemName;

    /** 借用人姓名 */
    private String borrowerName;

    /** 借用人手机号（展示时脱敏） */
    private String borrowerPhone;

    /** 借用人证件号（展示时脱敏） */
    private String borrowerCertNo;

    /** 押金金额（元，0 表示免押） */
    private BigDecimal depositAmount;

    /** 借出时间 */
    private LocalDateTime borrowTime;

    /** 应归还时间 */
    private LocalDateTime dueTime;

    /** 实际归还时间 */
    private LocalDateTime returnTime;

    /** 消毒人 */
    private String disinfectBy;

    /** 消毒时间 */
    private LocalDateTime disinfectTime;

    /** 状态（1-借出中 2-已归还） */
    private Integer status;

    /** 经办人（姓名快照） */
    private String operatorName;

    /** 备注 */
    private String remark;
}
