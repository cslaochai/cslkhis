package com.his.platform.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 权限申请列表行。
 */
@Data
public class PermApplyListVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String applyNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    private String employeeName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long roleId;

    private String roleName;

    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate validFrom;

    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate validUntil;

    /**
     * 距失效还剩几天（已失效为负；无失效日期为 null）
     */
    private Long daysLeft;

    private Integer status;

    /**
     * 状态文案（唯一来源 PermApplyStatusEnum#getLabel）
     */
    private String statusLabel;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}