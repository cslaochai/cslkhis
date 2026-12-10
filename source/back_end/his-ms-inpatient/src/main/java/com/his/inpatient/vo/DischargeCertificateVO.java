package com.his.inpatient.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 出院证明 VO。
 */
@Data
public class DischargeCertificateVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String certNo;

    private Integer certType;

    private String certTypeText;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    private String admissionNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    private String patientNo;

    private String patientName;

    private Integer gender;

    private Integer age;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

    private String bedNo;

    private String diagnosisCode;

    private String diagnosisName;

    private String content;

    private Integer restDays;

    private String purpose;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long doctorId;

    private String doctorName;
    /**
     * 开证医师签名笔迹（base64 PNG dataURL；打印时取，不入库、不进打印快照）
     */
    private String doctorSignature;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime issueTime;

    private Integer printCount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastPrintTime;

    /**
     * 本次打印序号（仅打印接口返回）
     */
    private Integer printNo;

    private Integer certStatus;

    private String certStatusText;

    private String voidReason;

    private String voidBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime voidTime;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long reissueOf;

    private String remark;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}