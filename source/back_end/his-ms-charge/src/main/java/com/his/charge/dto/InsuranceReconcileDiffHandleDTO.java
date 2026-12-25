package com.his.charge.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 医保对账差异逐笔处理入参。
 */
@Data
public class InsuranceReconcileDiffHandleDTO implements Serializable {

    /**
     * 差异行ID
     */
    @NotNull(message = "差异行ID不能为空")
    private Long id;

    /**
     * 处理结论（1-已补传 2-已冲正 3-无需处理）
     */
    @NotNull(message = "处理结论不能为空")
    @AllowedValues(values = {"1", "2", "3"}, message = "处理结论取值不合法")
    private Integer handleStatus;

    /**
     * 处理说明（无需处理时必填，见 service 业务校验）
     */
    private String handleRemark;
}
