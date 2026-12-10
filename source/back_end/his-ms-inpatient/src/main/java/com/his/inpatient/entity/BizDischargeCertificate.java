package com.his.inpatient.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 出院证明（诊断证明 / 出院证）。
 * <p>一张证明一行；作废不删行（cert_status=2），补开用 reissue_of 指回原证明。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_discharge_certificate")
public class BizDischargeCertificate extends BaseEntity {

    /**
     * 出证编号（MC+yyyyMMdd+4位序号）
     */
    private String certNo;

    /**
     * 出证类型（1-诊断证明 2-出院证 3-休息证明）
     */
    private Integer certType;

    /**
     * 入院ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    /**
     * 患者ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    /**
     * 患者号
     */
    private String patientNo;

    /**
     * 患者姓名（出证时快照）
     */
    private String patientName;

    /**
     * 性别（1-男 2-女 9-未知）
     */
    private Integer gender;

    /**
     * 年龄（出证时快照）
     */
    private Integer age;

    /**
     * 科室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 科室名称（出证时快照）
     */
    private String deptName;

    /**
     * 床号（出证时快照）
     */
    private String bedNo;

    /**
     * 住院号（出证时快照）
     */
    private String admissionNo;

    /**
     * 诊断编码
     */
    private String diagnosisCode;

    /**
     * 诊断名称
     */
    private String diagnosisName;

    /**
     * 证明内容 / 补充说明
     */
    private String content;

    /**
     * 建议休息天数（休息证明）
     */
    private Integer restDays;

    /**
     * 用途
     */
    private String purpose;

    /**
     * 开证医生ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long doctorId;

    /**
     * 开证医生姓名
     */
    private String doctorName;

    /**
     * 开证时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime issueTime;

    /**
     * 打印次数
     */
    private Integer printCount;

    /**
     * 最后打印时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastPrintTime;

    /**
     * 状态（1-有效 2-已作废）
     */
    private Integer certStatus;

    /**
     * 作废原因
     */
    private String voidReason;

    /**
     * 作废人
     */
    private String voidBy;

    /**
     * 作废时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime voidTime;

    /**
     * 补开原证明ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reissueOf;

    /**
     * 备注
     */
    private String remark;

    /**
     * 删除标志（0-正常 1-删除）
     */
    @TableLogic
    private Integer delFlag;
}