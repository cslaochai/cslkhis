package com.his.spi.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 「出院满 24 小时仍无出院记录」的病案质控登记入参（住院侧 → 质控域）。
 *
 * <p>质控对象是这次住院的<b>病案首页</b>（record_source=INPAT_SUMMARY，record_id=summaryId）：
 * 出院记录整份没建时没有任何文书主键可挂，缺陷属于整份病案。
 * 患者姓名/科室取首页快照，避免质控域再去跨模块查住院表。
 */
@Data
public class QcMissingDischargeRecordDTO implements Serializable {

    /**
     * 入院ID
     */
    private Long admissionId;

    /**
     * 住院号（首页无独立编号，质控单的病历号用住院号）
     */
    private String admissionNo;

    /**
     * 病案首页ID（质控对象主键）
     */
    private Long summaryId;

    /**
     * 患者ID
     */
    private Long patientId;

    /**
     * 患者姓名
     */
    private String patientName;

    /**
     * 科室ID
     */
    private Long deptId;

    /**
     * 科室名称
     */
    private String deptName;

    /**
     * 主管医师ID（首页口径取入院医生）
     */
    private Long doctorId;

    /**
     * 主管医师姓名
     */
    private String doctorName;

    /**
     * 出院时间
     */
    private LocalDateTime dischargeTime;

    /**
     * 出院至今已超时小时数
     */
    private Long overdueHours;
}
