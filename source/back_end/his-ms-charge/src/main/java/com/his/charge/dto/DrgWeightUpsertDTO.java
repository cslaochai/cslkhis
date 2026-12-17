package com.his.charge.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * DRG 组权重维护入参（POST /report/drg/weight/weightUpsert）。
 *
 * <p>只维护权重本身：支付标准 = 权重 × 统筹区费率（drg.rate），由服务端重算后回写，
 * 不接受前端直接传金额。
 */
@Data
public class DrgWeightUpsertDTO implements Serializable {

    /**
     * DRG 组主键（biz_drg_group.id）
     */
    @NotNull(message = "DRG 组主键不能为空")
    private Long id;

    /**
     * 权重（RW），列 decimal(10,4)，必须大于 0
     */
    @NotNull(message = "权重不能为空")
    @DecimalMin(value = "0.0001", message = "权重必须大于 0")
    @Digits(integer = 6, fraction = 4, message = "权重最多 6 位整数、4 位小数")
    private BigDecimal weight;
}