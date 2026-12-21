package com.his.inpatient.vo;

import lombok.Data;

/**
 * 床位图下拉的数据源行：一个「科室 × 病区」组合的床位数统计。
 *
 * <p>科室下拉与病区下拉原本各打一条全表聚合（都扫 sys_bed），这里合并成一次分组查询，
 * 两个下发的选项由本行折叠出来：科室合计 = 本科室各病区行之和。
 */
@Data
public class BedScopeCountVO {

    /**
     * 科室ID
     */
    private Long deptId;

    /**
     * 科室名称（无科室档案时回落「科室#ID」）
     */
    private String deptName;

    /**
     * 病区ID
     */
    private Long wardId;

    /**
     * 病区名称（无病区档案时回落「病区#ID」）
     */
    private String wardName;

    /**
     * 床位数
     */
    private Integer total;

    /**
     * 占用床位数（床状态 2-占用）
     */
    private Integer occupied;

    /**
     * 预留床位数（床状态 3-预留）
     */
    private Integer reserved;
}
