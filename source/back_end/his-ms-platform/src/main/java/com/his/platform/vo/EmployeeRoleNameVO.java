package com.his.platform.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

/**
 * 员工-角色名称（批量查询用：用户列表一次取回整页员工的岗位角色名，避免逐行查询）
 */
@Data
public class EmployeeRoleNameVO {

    /**
     * 员工ID（sys_employee_post.employee_id）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    /**
     * 角色名称
     */
    private String roleName;
}
