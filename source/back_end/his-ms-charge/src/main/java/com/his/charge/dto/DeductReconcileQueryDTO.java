package com.his.charge.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * 医保扣款与院内事前预警对账查询。
 */
@Data
public class DeductReconcileQueryDTO implements Serializable {

    /**
     * 通知日期起（含）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;

    /**
     * 通知日期止（含）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;
}
