package com.his.inpatient.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 开具出院证明入参。
 */
@Data
public class DischargeCertificateIssueDTO implements Serializable {

    /**
     * 入院ID
     */
    @NotNull(message = "入院ID不能为空")
    private Long admissionId;

    /**
     * 出证类型（1-诊断证明 2-出院证 3-休息证明）
     */
    @NotNull(message = "出证类型不能为空")
    @AllowedValues(values = {"1", "2", "3"}, message = "出证类型取值不合法")
    private Integer certType;

    /**
     * 诊断编码（为空取入院诊断）
     */
    private String diagnosisCode;

    /**
     * 诊断名称（为空取入院诊断）
     */
    private String diagnosisName;

    /**
     * 证明内容 / 补充说明
     */
    private String content;

    /**
     * 建议休息天数（休息证明必填；住院患者一次一般不超过 30 天，特殊病情最长 90 天）
     */
    @Min(value = 1, message = "建议休息天数至少 1 天")
    @Max(value = 90, message = "建议休息天数最长 90 天")
    private Integer restDays;

    /**
     * 用途（请假/保险/报销/其他）
     */
    private String purpose;

    /**
     * 开证医生ID（为空取当前登录人）
     */
    private Long doctorId;

    /**
     * 开证医生姓名（为空取当前登录人）
     */
    private String doctorName;

    /**
     * 补开原证明ID（首次开具为空）
     */
    private Long reissueOf;

    /**
     * 备注
     */
    private String remark;
}