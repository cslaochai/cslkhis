package com.his.spi.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 按手术申请单带出器械包需求的入参（跨模块端口契约）。
 *
 * <p>由排台定版方（his-ms-operation）填入手术单快照，CSSD 宿主模块据此查术式目录挂的默认器械包。
 * 只带快照不带实体，避免手术模块的 entity 漏进器械包模块。
 */
@Data
public class CssdDemandGenerateDTO implements Serializable {

    /** 手术申请单ID */
    private Long applyId;
    /** 手术申请单号 */
    private String applyNo;
    /** 住院就诊ID */
    private Long admissionId;
    /** 患者ID */
    private Long patientId;
    /** 患者姓名 */
    private String patientName;
    /** 申请科室ID */
    private Long applyDeptId;
    /** 申请科室名称 */
    private String applyDeptName;
    /** 手术间 */
    private String operationRoom;
    /** 计划术式编码（对齐 sys_operation_catalog.item_code） */
    private String plannedOperationCode;
    /** 计划术式名称 */
    private String plannedOperationName;
    /** 计划开始时间 */
    private LocalDateTime plannedStartTime;
}
