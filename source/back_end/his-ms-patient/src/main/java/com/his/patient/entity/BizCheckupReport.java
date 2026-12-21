package com.his.patient.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 体检报告（总检 → 终审两级签发）。
 *
 * <p>与体检登记一对一：登记 3 只代表结果齐了，报告能否出具看本表状态。
 * 已签发的 PDF 与签名元数据留在本表，退回重出只升 version，不覆盖历史结论。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_checkup_report")
public class BizCheckupReport extends BaseEntity {

    @TableLogic
    private Integer delFlag;

    /** 报告编号（CV + 日期 + 序号，唯一） */
    private String reportNo;

    /** 体检登记ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long recordId;

    /** 体检编号（快照） */
    private String recordNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    private String patientName;

    private Integer gender;

    private Integer age;

    private String packageName;

    private LocalDate checkupDate;

    /** 0-草稿 1-待审核 2-已签发 3-已退回 */
    private Integer reportStatus;

    private String conclusion;

    private String suggestion;

    /** 异常项目汇总（签发时快照） */
    private String abnormalSummary;

    /** 防疫/传染病项目阳性汇总 */
    private String infectiousSummary;

    /** 总检医师（提交人） */
    private String writeBy;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long writeById;

    private LocalDateTime writeTime;

    /** 终审医师（审核签发人） */
    private String auditBy;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long auditById;

    private LocalDateTime auditTime;

    private String auditOpinion;

    private LocalDateTime issueTime;

    private String pdfPath;

    private String pdfHash;

    private String pdfSign;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long pdfCertId;

    private LocalDateTime pdfSignedTime;

    private Integer version;

    private String remark;
}