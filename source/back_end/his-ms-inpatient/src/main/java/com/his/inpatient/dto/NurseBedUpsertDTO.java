package com.his.inpatient.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 责任护士包床入参（一次给若干张床指定同一护士、同一班次）
 */
@Data
public class NurseBedUpsertDTO implements Serializable {

    /**
     * 病区ID
     */
    @NotNull(message = "病区不能为空")
    private Long wardId;

    /**
     * 床位ID列表
     */
    @NotEmpty(message = "请选择床位")
    private List<Long> bedIds;

    /**
     * 责任护士ID
     */
    @NotNull(message = "责任护士不能为空")
    private Long nurseId;

    /**
     * 班次（0-不限 1-白班 2-夜班）
     */
    @AllowedValues(values = {"0", "1", "2"}, message = "班次取值不合法")
    private Integer shift;

    /**
     * 备注
     */
    private String remark;
}