package com.his.outpatient.vo;

import lombok.Data;

import java.util.List;

/**
 * 一周在岗合计：岗位类别 × 日与单元 × 日两套聚合（同源一次扫描算出）。
 */
@Data
public class WeekWorkingVO {

    /**
     * 岗位类别 × 日期 的在岗人次
     */
    private List<StaffTypeDayWorkingVO> staffTypeDays;

    /**
     * 单元（科室 / 病区 / 全院）× 日期 的在岗人次
     */
    private List<UnitDayWorkingVO> unitDays;
}
