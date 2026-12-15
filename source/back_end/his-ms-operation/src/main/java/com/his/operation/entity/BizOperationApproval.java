package com.his.operation.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 手术申请审批留痕（一条审批动作一行，主单只存最后结论）。
 *
 * <p>科主任与医务科各一行，驳回也留痕——「谁在什么时候以什么理由放行/卡住」只能从这里回答。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_operation_approval")
public class BizOperationApproval extends BaseEntity {

    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;

    /** 手术申请ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long applyId;

    /** 手术申请单号 */
    private String applyNo;

    /** 审批层级（1-科主任 2-医务科） */
    private Integer approvalLevel;

    /** 审批结果（1-通过 2-驳回） */
    private Integer approveResult;

    /** 审批意见（驳回必填） */
    private String opinion;

    /** 审批人ID（员工ID） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long approverId;

    /** 审批人姓名 */
    private String approverName;

    /** 审批时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime approveTime;
}