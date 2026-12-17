package com.his.charge.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * DRG 结算费率维护入参（POST /report/drg/weight/rateUpsert）。
 *
 * <p>费率 = 统筹区公布的「元/权重」，写入系统参数 drg.rate，并联动重算 biz_drg_group.pay_standard。
 */
@Data
public class DrgRateUpsertDTO implements Serializable {

    /**
     * 费率（元/权重），必须大于 0
     */
    @NotNull(message = "费率不能为空")
    @DecimalMin(value = "0.01", message = "费率必须大于 0")
    @Digits(integer = 8, fraction = 4, message = "费率最多 8 位整数、4 位小数")
    private BigDecimal rate;
}