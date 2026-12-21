package com.his.platform.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDate;

/**
 * 员工岗位VO：一个人在一个科室以某个角色执业。
 */
@Data
public class EmployeePostVO {

    /**
     * 角色ID（角色的ID）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long roleId;

    /**
     * 角色编码（角色.role_code），切换时回传给 /auth/switchPost
     */
    private String roleCode;

    /** 角色名称 */
    private String roleName;

    /**
     * 科室ID（科室的ID）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 科室编码（唯一） */
    private String deptCode;

    /**
     * 科室名称
     */
    private String deptName;

    /**
     * 是否主岗位（= 该员工的主科室，一人只有一条）：0-否 1-是
     */
    private Integer isPrimary;

    /**
     * 岗位生效日期（NULL=保存即生效）
     */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate effectiveDate;

    /**
     * 岗位失效日期（NULL=长期有效）
     */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate expireDate;

    /**
     * 岗位状态（派生值，不落列）：1-在职 2-已失效。
     * 到期与否恒等于 expireDate 与今天的比较，存列只会多出一个会漂移的口径。
     */
    private Integer postStatus;

    /**
     * 岗位保存时的排班影响提示（非持久字段，只在保存接口的出参里带）：
     * 被移出的科室、或被提前设了失效日期的科室里，这个人还挂着未来排班。
     * 文本只用于提示操作员去排班页清理，不拦截保存。
     */
    private String scheduleWarning;
}
