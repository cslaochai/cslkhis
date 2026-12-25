package com.his.outpatient.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 员工区间合计工时（分钟）：排班规则校验的批量聚合投影，替代逐人 SUM 查询。
 *
 * <p>仅 mapper 内部取数用，不直接作为 Controller 出参；无上班行的员工不出行，
 * 调用方按 0 处理。</p>
 */
@Data
public class EmployeeWorkMinutesVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 员工ID
     */
    private Long employeeId;

    /**
     * 区间内上班行工时合计（分钟）
     */
    private Integer workMinutes;
}
