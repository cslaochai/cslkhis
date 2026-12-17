package com.his.clinical.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * 入径登记入参（enrollUpsert：id 为空新增，非空仅允许在径状态改入径日期）。
 */
@Data
public class EnrollUpsertDTO implements Serializable {

    private Long id;

    /**
     * 入院ID
     */
    @NotNull(message = "入院ID不能为空")
    private Long admissionId;

    /**
     * 模板ID
     */
    @NotNull(message = "路径模板不能为空")
    private Long pathwayId;

    /**
     * 入径日期
     */
    @NotNull(message = "入径日期不能为空")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate enrollDate;

    /**
     * 知情同意签署（0-未签 1-已签；入径前须告知患者并签署知情同意书）
     */
    @NotNull(message = "请确认已告知患者并签署临床路径知情同意书")
    @AllowedValues(values = {"0", "1"}, message = "知情同意签署取值不合法")
    private Integer consentSigned;

    /**
     * 入径来源（1-医生站 2-质控代录；不传默认医生站）
     */
    @AllowedValues(values = {"1", "2"}, message = "入径来源取值不合法")
    private Integer enrollSource;

    /**
     * 备注
     */
    @Size(max = 512, message = "备注最长 512")
    private String remark;
}