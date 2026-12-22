package com.his.operation.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 手术申请审批入参（科主任 / 医务科）。
 *
 * <p>层级与结论的码值是枚举 {@code OperationApprovalLevelEnum} / {@code OperationApproveResultEnum} 的第二份副本，
 * 改枚举必须顺手改这里的 values。谁有权级哪一级由 service 按当前岗位判定（注解只管码值合法）。
 */
@Data
public class OperationApproveDTO implements Serializable {

    /** 手术申请ID */
    @NotNull(message = "手术申请ID不能为空")
    private Long applyId;

    /** 审批层级（1-科主任 2-医务科） */
    @NotNull(message = "审批层级不能为空")
    @AllowedValues(values = {"1", "2"}, message = "审批层级不合法")
    private Integer approvalLevel;

    /** 审批结果（1-通过 2-驳回） */
    @NotNull(message = "请选择通过或驳回")
    @AllowedValues(values = {"1", "2"}, message = "审批结果不合法")
    private Integer approveResult;

    /** 审批意见（驳回必填） */
    private String opinion;
}
