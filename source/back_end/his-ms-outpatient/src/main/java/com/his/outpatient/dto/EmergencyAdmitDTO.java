package com.his.outpatient.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 急诊转住院入参：一次动作完成「入院登记（途径=急诊）+ 急诊记录终态」
 */
@Data
public class EmergencyAdmitDTO {

    /**
     * 急诊记录ID
     */
    @NotNull(message = "急诊记录不能为空")
    @JsonSerialize(using = com.fasterxml.jackson.databind.ser.std.ToStringSerializer.class)
    private Long id;

    /**
     * 入院病区ID
     */
    @NotNull(message = "入院病区不能为空")
    @JsonSerialize(using = com.fasterxml.jackson.databind.ser.std.ToStringSerializer.class)
    private Long wardId;

    /**
     * 入院床位ID（可为空：急诊经常没有现成空床，先办入院，床位由病区/床位中心分床；
     * 传了则必须是该病区的空闲床）
     */
    @JsonSerialize(using = com.fasterxml.jackson.databind.ser.std.ToStringSerializer.class)
    private Long bedId;

    /**
     * 入院医生ID（不传取急诊接诊医生，再取当前登录人）
     */
    @JsonSerialize(using = com.fasterxml.jackson.databind.ser.std.ToStringSerializer.class)
    private Long admitDoctorId;

    /**
     * 入院诊断（不传取急诊初步诊断）
     */
    private String diagnosis;

    /**
     * 入院时间（不传取当前时间）。
     *
     * <p>急诊转住院时，患者往往已经在抢救室/留观区处置过一段时间才办登记；
     * 另外仿真与补录场景需要把入院时间回填到真实时点，否则住院天数、床日费全从「登记这一刻」算起。
     * 只接受不晚于当前时间的值。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime admitTime;
}
