package com.his.platform.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 员工资格证书换证记录出参
 */
@Data
public class EmployeeQualificationRenewalVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long qualificationId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    private String certType;

    private String oldCertNo;

    private String newCertNo;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate oldIssueDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate newIssueDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate oldValidUntil;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate newValidUntil;

    private String issueOrg;

    private String remark;

    /**
     * 经办人
     */
    private String operatorName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}