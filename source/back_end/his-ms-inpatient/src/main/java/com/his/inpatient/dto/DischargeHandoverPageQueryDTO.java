package com.his.inpatient.dto;

import com.his.common.base.PageParam;
import com.his.common.validation.AllowedValues;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 出院交接单分页查询。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DischargeHandoverPageQueryDTO extends PageParam implements Serializable {

    /**
     * 入院ID
     */
    private Long admissionId;

    /**
     * 患者ID
     */
    private Long patientId;

    /**
     * 交接状态（1-待交接 2-已完成）
     */
    @AllowedValues(values = {"1", "2"}, message = "交接状态取值不合法")
    private Integer handoverStatus;

    /**
     * 患者姓名 / 交接单号模糊
     */
    private String keyword;
}