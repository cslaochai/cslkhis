package com.his.clinical.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 临床路径不入径登记 VO。
 */
@Data
public class PathwayNoEnrollVO implements Serializable {

    /**
     * 主键ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 入院ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    /** 入院单号 */
    private String admissionNo;

    /** 患者ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    /** 患者编号 */
    private String patientNo;

    /** 患者姓名 */
    private String patientName;

    /** 入院科室ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 入院科室名称 */
    private String deptName;

    /** 入院诊断 */
    private String diagnosis;

    /** 不入径原因类型（1-不符合准入标准 2-患者拒绝 3-合并症/禁忌 4-费用/经济原因 5-其他） */
    private Integer reasonType;

    /** 原因说明 */
    private String reason;

    /** 登记人姓名 */
    private String recorderName;

    /** 登记时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime recordTime;
}