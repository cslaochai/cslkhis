package com.his.platform.vo;

import lombok.Data;

/**
 * 生成年度维保计划的结果。
 */
@Data
public class MaintainPlanGenerateVO {

    /** 计划年度 */
    private Integer planYear;
    /** 纳入排期的在用设备台数 */
    private Integer equipmentCount;
    /** 新生成计划行数 */
    private Integer generated;
    /** 跳过行数（同月已有计划） */
    private Integer skipped;
    /** 重建时物理清掉的历史待执行行数 */
    private Integer purged;
}
