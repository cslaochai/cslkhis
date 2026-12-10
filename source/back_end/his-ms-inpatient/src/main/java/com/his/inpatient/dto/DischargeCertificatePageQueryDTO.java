package com.his.inpatient.dto;

import com.his.common.base.PageParam;
import com.his.common.validation.AllowedValues;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 出院证明分页查询。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DischargeCertificatePageQueryDTO extends PageParam implements Serializable {

    /**
     * 入院ID
     */
    private Long admissionId;

    /**
     * 患者ID
     */
    private Long patientId;

    /**
     * 出证类型（1-诊断证明 2-出院证）
     */
    @AllowedValues(values = {"1", "2"}, message = "出证类型取值不合法")
    private Integer certType;

    /**
     * 状态（1-有效 2-已作废）
     */
    @AllowedValues(values = {"1", "2"}, message = "证明状态取值不合法")
    private Integer certStatus;

    /**
     * 患者姓名 / 证明编号模糊
     */
    private String keyword;
}