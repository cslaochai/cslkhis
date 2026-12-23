package com.his.clinical.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDate;

/**
 * 公卫上报 · 慢病应报候选（门诊病历里命中慢病口径、且尚未建过上报行的那一条）。
 * <p>
 * 只读视图：不进业务表，只用于「慢病发现」弹框的候选列表。候选转上报由
 * {@code PublicHealthReportService#batchSubmitCandidate} 按 recordId 回查病历后生成。
 */
@Data
public class PublicHealthCandidateVO {

    /**
     * 门诊病历 ID（生成上报时的关联键）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long recordId;

    /**
     * 病历号
     */
    private String recordNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    private String patientNo;

    private String patientName;

    private Integer gender;

    private Integer age;

    /**
     * 就诊日期
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate visitDate;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 就诊科室（一份病历写在诊断发生地）
     */
    private String deptName;

    /**
     * 接诊医生（慢病建档责任人）
     */
    private String doctorName;

    /**
     * 诊断名称
     */
    private String diagnosis;

    /**
     * 诊断编码（ICD-10，可能为复合码）
     */
    private String diagnosisCode;

    /**
     * 命中哪条慢病口径（高血压 / 2型糖尿病 / 1型糖尿病），服务端按编码前缀回填
     */
    private String diseaseLabel;
}
