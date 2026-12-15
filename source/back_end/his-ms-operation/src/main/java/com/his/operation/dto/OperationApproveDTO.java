package com.his.operation.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 手术申请审批入参（科主任 / 医务科）。
 */
@Data
public class OperationApproveDTO implements Serializable {

    /** 手术申请ID */
    @NotNull(message = "手术申请ID不能为空")
    private Long applyId;

    /** 审批层级（1-科主任 2-医务科） */
    @NotNull(message = "审批层级不能为空")
    @Min(value = 1, message = "审批层级只能是 1-科主任 或 2-医务科")
    @Max(value = 2, message = "审批层级只能是 1-科主任 或 2-医务科")
    private Integer approvalLevel;

    /** 审批结果（1-通过 2-驳回） */
    @NotNull(message = "请选择通过或驳回")
    @Min(value = 1, message = "审批结果不合法")
    @Max(value = 2, message = "审批结果不合法")
    private Integer approveResult;

    /** 审批意见（驳回必填） */
    private String opinion;
}