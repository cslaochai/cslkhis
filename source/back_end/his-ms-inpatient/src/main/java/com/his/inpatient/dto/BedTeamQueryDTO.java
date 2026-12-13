package com.his.inpatient.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 医护包床对照查询入参（按病区，单病区床位有限，不分页）
 */
@Data
public class BedTeamQueryDTO implements Serializable {

    /**
     * 病区ID
     */
    @NotNull(message = "病区不能为空")
    private Long wardId;

    /**
     * 关键字（床号 / 医疗组 / 责任护士）
     */
    private String keyword;
}