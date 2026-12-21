package com.his.spi.service;

import com.his.spi.vo.DeptScheduleImpactVO;

import java.time.LocalDate;

/**
 * 岗位变动影响取数端口（纯读，只依赖宿主模块 mapper）。
 *
 * <p>供员工岗位维护使用：把人从某个科室移出、或把岗位失效日期提前时，回看这个科室里
 * 他还挂着多少条尚未发生的排班，提示操作员去排班页清理。
 *
 * <p>本端口只读、不改排班事实 —— 已提前生成的排班行不会因为岗位保存而消失。
 */
public interface EmployeeScheduleImpactFacadeService {

    /**
     * 该员工在指定科室 from（含）之后仍存在的排班行摘要。
     *
     * @param employeeId 员工ID
     * @param deptId     排班单元所属科室ID（biz_schedule.dept_id）
     * @param from       起始日期（含）；null 取今天
     * @return 该科室下的聚合摘要；没有任何排班行时返回 null
     */
    DeptScheduleImpactVO impactOf(Long employeeId, Long deptId, LocalDate from);
}
