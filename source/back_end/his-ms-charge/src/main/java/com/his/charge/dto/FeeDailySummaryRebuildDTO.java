package com.his.charge.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/**
 * 费用日汇总手动重算入参。
 */
@Data
public class FeeDailySummaryRebuildDTO {

    /**
     * 汇总日期（yyyy-MM-dd）
     */
    @NotNull(message = "汇总日期不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate statDate;
}
