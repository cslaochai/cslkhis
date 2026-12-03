package com.his.spi.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 分诊加号入参。
 * <p>
 * 加号 = 在当日已排班次上追加一个号源并建挂号单：号源 +1 与挂号单 -1 相抵，
 * 患者拿到的是正常挂号单，费用仍到挂号收费窗口缴（分诊台不收款）。
 */
@Data
public class AppointAddNumberDTO implements Serializable {

    /**
     * 患者主键ID
     */
    @NotNull(message = "请选择患者")
    private Long patientId;

    /**
     * 当日出诊班次ID（biz_clinic_source）
     */
    @NotNull(message = "请选择号源")
    private Long scheduleId;

    /**
     * 时间片段ID（可选；传了按段占号）
     */
    private Long slotId;

    /**
     * 加号原因（医生同意加号的依据，写进挂号备注与号源变更留痕）
     */
    @NotBlank(message = "请填写加号原因")
    private String reason;
}
