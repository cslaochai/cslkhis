package com.his.charge.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 住院预交金扫码充值入参（医院出码、患者扫）。
 *
 * <p>金额由收银员录入（预交金没有「应收多少」可算），所以这里必须传；
 * 出参金额一律回显服务端落地值，前端不得用自己那份继续算余额。
 */
@Data
public class QrPayDepositCreateDTO {

    /**
     * 入院ID
     */
    @NotNull(message = "缺少入院记录")
    private Long admissionId;

    /**
     * 充值金额（元，必须大于 0）
     */
    @NotNull(message = "缺少充值金额")
    @DecimalMin(value = "0.01", message = "充值金额必须大于 0")
    private BigDecimal amount;
}