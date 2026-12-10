package com.his.inpatient.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 出院办理入参
 */
@Data
public class InpatientDischargeDTO {

    /**
     * 入院ID（必填）
     */
    @NotNull(message = "入院ID不能为空")
    private Long admissionId;

    /**
     * 出院时间（不传取当前时间）
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dischargeTime;

    /**
     * 出院医生ID
     */
    private Long dischargeDoctorId;

    /**
     * 离院方式：1-医嘱离院 2-医嘱转院 3-医嘱转社区 4-非医嘱离院 5-死亡 9-其他（必填）
     */
    @NotNull(message = "离院方式不能为空（病案首页必填项）")
    @AllowedValues(values = {"1", "2", "3", "4", "5", "9"}, message = "离院方式取值不合法")
    private Integer dischargeWay;

    /**
     * 死亡标志（0-否 1-是）
     */
    @AllowedValues(values = {"0", "1"}, message = "死亡标志取值不合法")
    private Integer deathFlag;

    /**
     * 出院诊断（文本）
     */
    private String dischargeDiagnosis;

    /**
     * 出院诊断ICD编码
     */
    private String dischargeDiagnosisCode;

    /**
     * 出院小结 / 出院带药医嘱
     */
    private String dischargeSummary;

    /**
     * 复诊日期（出院指导单，WS/T 500.25 健康指导）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate followupDate;

    /**
     * 饮食指导
     */
    private String dietGuide;

    /**
     * 活动/康复指导
     */
    private String activityGuide;

    /**
     * 用药指导
     */
    private String medicationGuide;

    /**
     * 备注
     */
    private String remark;
}
