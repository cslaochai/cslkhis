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
 * 员工资格证书到期预警发送记录：按「证书 × 预警阶段 × 有效期」幂等，换证后有效期变化可再次触发。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_employee_qualification_notify")
public class SysEmployeeQualificationNotify extends BaseEntity {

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
     * 预警阶段（1-临期 2-已过期）
     */
    private Integer stage;

    /**
     * 发送时的证书有效期至
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validUntil;

    /**
     * 接收范围（MEDICAL-医务科 NURSING-护理部）
     */
    private String receiverScope;
}