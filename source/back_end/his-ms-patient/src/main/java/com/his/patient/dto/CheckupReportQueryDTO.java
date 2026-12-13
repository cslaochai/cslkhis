package com.his.patient.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.his.common.base.PageParam;
import jakarta.validation.constraints.AssertTrue;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 体检结果（已出报告）查询入参。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CheckupReportQueryDTO extends PageParam {

    /**
     * 关键字：体检人姓名 / 体检编号
     */
    private String keyword;

    /**
     * 体检日期起（含）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateBegin;

    /**
     * 体检日期止（含）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateEnd;

    /**
     * 仅看有异常/待查的报告（true 时只留存在 result 标志非 0 的报告）
     */
    private Boolean abnormalOnly;

    /**
     * 体检日期区间合法性：起不得晚于止。
     */
    @AssertTrue(message = "体检日期起始不能晚于结束")
    public boolean isDateRangeValid() {
        if (dateBegin == null || dateEnd == null) {
            return true;
        }
        return !dateBegin.isAfter(dateEnd);
    }
}