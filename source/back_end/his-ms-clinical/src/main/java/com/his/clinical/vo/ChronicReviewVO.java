package com.his.clinical.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 慢病档案复审明细出参（台账「历次复审」只读弹框）。
 *
 * <p>码值 + 文案成对给出：页面直接渲染 label，不在前端复写一遍映射。
 */
@Data
public class ChronicReviewVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String recordNo;

    private String patientName;

    private String diseaseName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewTime;

    private String reviewBy;

    private String reviewDeptName;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validBefore;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validAfter;

    private Integer compliance;
    private String complianceLabel;

    private Integer controlStatus;
    private String controlStatusLabel;

    private Integer adverseFlag;
    private String adverseLabel;

    private Integer planAdjusted;
    private String planAdjustedLabel;

    private Integer conclusion;
    private String conclusionLabel;

    private String remark;
}
