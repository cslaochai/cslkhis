package com.his.platform.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 维保计划分页查询。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MaintainPlanPageQueryDTO extends PageParam implements Serializable {

    /** 计划年度（不传查全部年度） */
    private Integer planYear;
    /** 计划月份（1-12，不传查全年） */
    private Integer planMonth;
    /** 使用科室ID */
    private Long deptId;
    /** 计划状态（1-待执行 2-已派工 3-已完成 4-已取消） */
    private Integer status;
    /** 设备名称/编码/科室名模糊 */
    private String keyword;
    /** 只看已过计划日期还没做完的 */
    private Boolean overdueOnly;
}
