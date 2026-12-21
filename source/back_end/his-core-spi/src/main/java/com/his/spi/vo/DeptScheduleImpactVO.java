package com.his.spi.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * 岗位变动影响摘要：某员工在某个排班单元里还挂着多少条尚未发生的排班。
 *
 * <p>只回答「还有几行、从哪天到哪天、其中多少条人已经上了班表」，
 * 排班行的清理与改派仍归排班域自己。
 */
@Data
@NoArgsConstructor
public class DeptScheduleImpactVO {

    /**
     * 排班单元所属科室ID（biz_schedule.dept_id）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 科室名称快照
     */
    private String deptName;

    /**
     * 受影响的排班行数（含已发布）
     */
    private Integer total;

    /**
     * 其中已发布/已变更（人已经上了班表）的行数
     */
    private Integer publishedTotal;

    /**
     * 最早一条的排班日期
     */
    private LocalDate firstDate;

    /**
     * 最晚一条的排班日期
     */
    private LocalDate lastDate;
}
