package com.his.platform.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 权限申请审批入参（通过 / 驳回共用）。
 */
@Data
public class PermApplyApproveDTO {

    /**
     * 申请单ID
     */
    @NotNull(message = "申请单ID不能为空")
    private Long id;

    /**
     * 是否通过（true-通过  false-驳回）
     */
    @NotNull(message = "请选择审批结果")
    private Boolean pass;

    /**
     * 审批意见（驳回必填，由 service 判）
     */
    private String remark;
}