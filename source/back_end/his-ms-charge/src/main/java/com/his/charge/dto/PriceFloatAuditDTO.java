package com.his.charge.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 浮动定价审批入参。
 */
@Data
public class PriceFloatAuditDTO {

    /**
     * 申请单 ID
     */
    @NotNull(message = "申请单不能为空")
    private Long id;

    /**
     * 是否通过：true-通过（回写价格） false-驳回（不动价格）
     */
    @NotNull(message = "审批结论不能为空")
    private Boolean pass;

    /**
     * 审批意见，驳回时必填
     */
    private String opinion;
}