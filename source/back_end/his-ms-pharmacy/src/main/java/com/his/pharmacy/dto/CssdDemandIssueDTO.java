package com.his.pharmacy.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 发放入参：供应室把配好的包发往手术间（人工送、机器人送或气动物流）。
 */
@Data
public class CssdDemandIssueDTO implements Serializable {

    /** 需求单ID */
    @NotNull(message = "需求单不能为空")
    private Long id;

    /** 送达方式（1-人工 2-机器人 3-气动物流） */
    private Integer deliveryType;
}
