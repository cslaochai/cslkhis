package com.his.platform.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/**
 * 权限申请入参（只支持新增：申请单一经提交即进入审批，不做修改，撤回后重发）。
 */
@Data
public class PermApplyUpsertDTO {

    /**
     * 被授权员工ID
     */
    @NotNull(message = "请选择被授权员工")
    private Long employeeId;

    /**
     * 授权科室ID（岗位落点）
     */
    @NotNull(message = "请选择授权科室")
    private Long deptId;

    /**
     * 授权角色ID
     */
    @NotNull(message = "请选择授权角色")
    private Long roleId;

    /**
     * 生效日期
     */
    @NotNull(message = "请选择生效日期")
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate validFrom;

    /**
     * 失效日期（含当日）
     */
    @NotNull(message = "请选择失效日期")
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate validUntil;

    /**
     * 申请理由
     */
    @NotBlank(message = "请填写申请理由")
    private String reason;
}