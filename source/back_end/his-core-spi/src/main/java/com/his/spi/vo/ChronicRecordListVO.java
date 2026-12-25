package com.his.spi.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 慢病建档行出参（患者端「我的慢病档案」与建档列表共用）。
 */
@Data
public class ChronicRecordListVO {

    /**
     * 主键
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 档案编号
     */
    private String recordNo;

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
     * 患者姓名
     */
    private String patientName;

    /**
     * 慢病编码（ICD-10）
     */
    private String diseaseCode;

    /**
     * 慢病名称
     */
    private String diseaseName;

    /**
     * 认定医生ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long doctorId;

    /**
     * 认定医生姓名
     */
    private String doctorName;

    /**
     * 认定科室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 认定科室名称
     */
    private String deptName;

    /**
     * 认定状态（0-待认定 1-已认定 2-已取消）
     */
    private Integer confirmStatus;

    /**
     * 认定时间
     */
    private LocalDateTime confirmTime;

    /**
     * 有效期起始日
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validFrom;

    /**
     * 有效期截止日（到期未复审即失去长处方资格；null 视为不限期）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validTo;

    /**
     * 累计复审次数
     */
    private Integer reviewCount;

    /**
     * 最近一次复审时间
     */
    private LocalDateTime lastReviewTime;

    /**
     * 长处方终止标志（0-正常 1-已终止；终止后再次开具按首次管理）
     */
    private Integer longRxStopFlag;

    /**
     * 终止长处方时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime longRxStopTime;

    /**
     * 终止长处方原因
     */
    private String longRxStopReason;

    /**
     * 终止长处方操作人姓名
     */
    private String longRxStopBy;

    /**
     * 作废原因
     */
    private String cancelReason;

    /**
     * 作废操作人姓名
     */
    private String cancelBy;

    /**
     * 作废时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime cancelTime;

    /**
     * 备注
     */
    private String remark;

    /**
     * 医保慢特病备案展示态（1-有效 2-已注销 3-已驳回 4-已过期；null=未备案）
     */
    private Integer ybRegStatus;

    /**
     * 医保备案单号
     */
    private String ybRegNo;

    /**
     * 医保待遇终止日（null=长期）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate ybValidEnd;

    /**
     * 创建时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
