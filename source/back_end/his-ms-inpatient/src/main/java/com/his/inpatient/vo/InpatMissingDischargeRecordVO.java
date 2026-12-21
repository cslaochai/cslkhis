package com.his.inpatient.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 「出院满 24 小时仍无出院记录」催办候选行。
 *
 * <p>与 {@link InpatOverdueDraftVO} 的区别：那份是「文书已建但挂草稿」，
 * 这份是「文书压根没建」，两者收件人相同但处置动作不同，因此各自一条待办码。
 */
@Data
public class InpatMissingDischargeRecordVO implements Serializable {

    /**
     * 入院ID（待办判重与闭环键）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    /**
     * 住院号
     */
    private String admissionNo;

    /**
     * 病案首页ID（质控对象主键）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long summaryId;

    /**
     * 患者ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    /**
     * 患者姓名
     */
    private String patientName;

    /**
     * 科室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 科室名称
     */
    private String deptName;

    /**
     * 主管医师ID（首页口径取入院医生）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long doctorId;

    /**
     * 主管医师姓名
     */
    private String doctorName;

    /**
     * 出院时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dischargeTime;

    /**
     * 出院至今小时数（服务层按规范时限判超时多少）
     */
    private Long overdueHours;
}
