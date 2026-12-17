package com.his.clinical.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 发起三级质控流转 DTO
 */
@Data
public class RecordQcFlowStartDTO implements Serializable {

    /**
     * 病历ID
     */
    @NotNull(message = "病历ID不能为空")
    private Long recordId;

    /**
     * 病历来源（OUTPATIENT-门诊病历 INPATIENT-住院文书；为空按门诊病历处理）
     */
    @AllowedValues(values = {"OUTPATIENT", "INPATIENT"}, message = "病历来源取值不合法")
    private String recordSource;

    /**
     * 发起备注（可空）
     */
    private String remark;
}
