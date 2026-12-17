package com.his.platform.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 员工资格证书换证记录：换证前旧证信息 + 换证后新证信息一次留痕，只增不改。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_employee_qualification_renewal")
public class SysEmployeeQualificationRenewal extends BaseEntity {

    /**
     * 资格证书ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long qualificationId;

    /**
     * 员工ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    /**
     * 证书类型（字典 his_emp_cert_type）
     */
    private String certType;

    /**
     * 原证书编号
     */
    private String oldCertNo;

    /**
     * 新证书编号
     */
    private String newCertNo;

    /**
     * 原发证日期
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate oldIssueDate;

    /**
     * 新发证日期
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate newIssueDate;

    /**
     * 原有效期至（null=原长期有效）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate oldValidUntil;

    /**
     * 新有效期至（null=长期有效）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate newValidUntil;

    /**
     * 发证机关（字典 his_emp_cert_org）
     */
    private String issueOrg;

    /**
     * 换证备注
     */
    private String remark;
}