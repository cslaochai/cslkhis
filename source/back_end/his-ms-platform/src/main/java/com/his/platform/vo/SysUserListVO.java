package com.his.platform.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户信息VO（包含员工信息）
 */
@Data
public class SysUserListVO {

    /**
     * 用户ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 用户名（登录账号）
     */
    private String userName;

    /**
     * 真实姓名
     */
    private String realName;

    /**
     * 关联员工ID（sys_user.emp_id）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long empId;

    /**
     * 用户类型（1-系统用户 2-外部用户）
     */
    private Integer userType;

    /**
     * 员工工号（sys_employee.emp_code，非院内用户为空）
     */
    private String empCode;

    /**
     * 性别（1-男 2-女 9-未知）
     */
    private Integer gender;

    /**
     * 主科室名称（sys_employee.dept_name）
     */
    private String deptName;

    /**
     * 职称
     */
    private String title;

    /**
     * 岗位角色名称，多个以「、」连接（sys_employee_post ⋈ sys_role）
     */
    private String roleNames;

    /**
     * 手机号（展示口径，已脱敏；明文不出列表接口）
     */
    private String phoneMasked;

    /**
     * 最后登录时间
     * 按 yyyy-MM-dd HH:mm:ss 格式序列化
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastLoginTime;

    /**
     * 最后登录IP
     */
    private String lastLoginIp;

    /**
     * 登录次数
     */
    private Integer loginCount;

    /**
     * 密码更新时间
     * 按 yyyy-MM-dd HH:mm:ss 格式序列化
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime passwordUpdateTime;

    /**
     * 启用状态 0-禁用 1-启用；
     */
    private Integer status;

    /**
     * 创建时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
