package com.his.medicaltech.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 门诊输液站「分配座位」入参：已签到但没座的患者补一个座位。
 */
@Data
public class InfusionAssignSeatDTO {

    /**
     * 输液单ID
     */
    @NotNull(message = "输液单不能为空")
    private Long infusionId;

    /**
     * 座位ID
     */
    @NotNull(message = "座位不能为空")
    private Long seatId;
}