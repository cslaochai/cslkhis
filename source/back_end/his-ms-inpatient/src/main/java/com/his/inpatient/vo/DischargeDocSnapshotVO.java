package com.his.inpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 出院文书开具时的患者/住院快照（证明与交接单共用）。
 */
@Data
public class DischargeDocSnapshotVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    private String admissionNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    private String patientNo;

    private String patientName;

    private Integer gender;

    private Integer age;

    /**
     * 入院诊断编码（未填证明诊断时兜底）
     */
    private String diagnosisCode;

    /**
     * 入院诊断名称（未填证明诊断时兜底）
     */
    private String diagnosisName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

    private String bedNo;

    private String wardName;

    /**
     * 出院时间（未办理出院时为空）
     */
    private LocalDateTime dischargeTime;
}