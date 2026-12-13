package com.his.spi.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 分床自动带出医护的入参（配置层 → 患者级关系）
 */
@Data
public class AdmissionTeamBindDTO implements Serializable {

    /**
     * 住院登记ID
     */
    private Long admissionId;

    /**
     * 患者ID
     */
    private Long patientId;

    /**
     * 科室ID
     */
    private Long deptId;

    /**
     * 科室名称（快照）
     */
    private String deptName;

    /**
     * 病区ID
     */
    private Long wardId;

    /**
     * 床位ID
     */
    private Long bedId;

    /**
     * 主管医师ID（一线负责，必填）
     */
    private Long attendingDoctorId;

    /**
     * 主诊组长ID（医疗组主诊医师，可空；与主管医师相同则不重复建立）
     */
    private Long chiefDoctorId;

    /**
     * 责任护士ID（可空）
     */
    private Long chargeNurseId;

    /**
     * 生效时间（一般＝入院时间）
     */
    private LocalDateTime effectiveTime;

    /**
     * 备注（自动带出来源说明）
     */
    private String remark;
}