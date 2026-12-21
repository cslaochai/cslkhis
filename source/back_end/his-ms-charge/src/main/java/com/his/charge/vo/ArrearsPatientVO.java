package com.his.charge.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 在院欠费患者榜 VO。
 */
@Data
public class ArrearsPatientVO {

    /**
     * 入院ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    private String admissionNo;

    /**
     * 患者ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;
    /**
     * 患者编号
     */
    private String patientNo;
    /**
     * 患者姓名
     */
    private String patientName;
    /**
     * 性别（1-男 2-女 9-未知）
     */
    private Integer gender;
    /**
     * 年龄
     */
    private Integer age;
    /**
     * 费别（患者档案参保类型原文：自费/城镇职工医保/城乡居民医保/公费医疗/商业医疗保险）
     */
    private String insuranceType;
    /**
     * 科室名称
     */
    private String deptName;
    /**
     * 病区名称
     */
    private String wardName;
    /**
     * 床位号
     */
    private String bedNo;
    /**
     * 主治医生（入院医生）
     */
    private String doctorName;
    /**
     * 诊断
     */
    private String diagnosis;
    /**
     * 入院时间
     */
    private LocalDateTime admitTime;
    /**
     * 已住院天数（在院按当前时间、已出院按出院时间算，入院当天计 1 天）
     */
    private Integer inpatientDays;

    /**
     * 已发生费用（L1 记账行应收净额，红冲负行一起算）
     */
    private BigDecimal chargedAmount;

    /**
     * 欠费额 = max(0, 已发生 − 已收)，已收 = 账单上直接收的钱
     */
    private BigDecimal arrearsAmount;

    /**
     * 绿色通道（胸痛中心/卒中中心/创伤中心）：非空即该患者在本院走绿色通道，不停费、不催缴
     */
    private String greenChannel;
}
