package com.his.medicaltech.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 门诊输液站「签到接单」入参。
 *
 * <p>护士只选处方与组合组（哪一瓶），患者与药品由服务端按处方重查带出，
 * 不接受前端传患者ID或药名——否则又回到"护士自己开单"的老路。</p>
 */
@Data
public class InfusionSignInDTO {

    /**
     * 来源处方ID
     */
    @NotNull(message = "处方不能为空")
    private Long prescriptionId;

    /**
     * 处方组合组号（空/0 = 整单默认一组）
     */
    private Integer comboGroup;

    /**
     * 座位ID（可空：患者先签到后等座，座位满时不阻塞接单）
     */
    private Long seatId;

    /**
     * 备注
     */
    private String remark;
}