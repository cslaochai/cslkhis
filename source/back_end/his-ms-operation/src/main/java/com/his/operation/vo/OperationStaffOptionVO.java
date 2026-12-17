package com.his.operation.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;

/**
 * 排台人员候选（按岗位 + 技术授权收口后的窄出参，不带手机号等敏感字段）。
 */
@Data
public class OperationStaffOptionVO implements Serializable {

    /**
     * 员工ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 员工姓名
     */
    private String empName;

    /**
     * 科室ID（岗位所在科室）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 科室名称
     */
    private String deptName;

    /**
     * 职称
     */
    private String title;
}