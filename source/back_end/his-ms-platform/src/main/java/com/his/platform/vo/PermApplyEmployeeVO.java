package com.his.platform.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

/**
 * 权限申请弹框里的员工候选（按申请人的数据范围收口，不开放全院档案）。
 */
@Data
public class PermApplyEmployeeVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String empName;

    /**
     * 主科室ID：申请弹框选人后带出来当默认授权科室
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;
}