package com.his.platform.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/**
 * 员工离职/退休办理入参。
 *
 * <p>与账号停用分开：本流程会停用账号、吊销有效签名证书并通知医务科备案；
 * 单纯停用账号不走这里，也不会动证书。
 */
@Data
public class EmployeeLeaveDTO {

    /**
     * 员工ID
     */
    @NotNull(message = "员工ID不能为空")
    private Long id;

    /**
     * 任职状态（2-离职 3-退休）
     */
    @NotNull(message = "离职类型不能为空")
    @AllowedValues(values = {"2", "3"}, message = "离职类型只能是 2-离职 或 3-退休")
    private Integer employmentStatus;

    /**
     * 离职（退休）日期
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate leaveDate;

    /**
     * 离职（退休）原因
     */
    @NotBlank(message = "离职原因不能为空")
    private String leaveReason;
}
