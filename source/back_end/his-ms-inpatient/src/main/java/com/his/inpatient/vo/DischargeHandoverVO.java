package com.his.inpatient.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 出院交接单 VO。
 */
@Data
public class DischargeHandoverVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String handoverNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    private String admissionNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    private String patientNo;

    private String patientName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

    private String wardName;

    private String bedNo;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dischargeTime;

    private Integer handoverType;

    private String handoverTypeText;

    private String destination;

    private String accompanyName;

    private String accompanyRelation;

    private String accompanyPhone;

    private String belongings;

    private Integer belongingsConfirmed;

    private String patientSign;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long nurseId;

    private String nurseName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime handoverTime;

    private Integer bedCleanStatus;

    private String bedCleanStatusText;

    private Integer handoverStatus;

    private String handoverStatusText;

    private String remark;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}