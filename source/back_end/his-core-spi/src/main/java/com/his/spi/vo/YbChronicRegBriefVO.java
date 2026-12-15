package com.his.spi.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDate;

/**
 * 医保慢特病备案摘要（跨域只读：给临床侧标注「这个慢病病种医保备案了没有」）。
 */
@Data
public class YbChronicRegBriefVO {

    /**
     * 患者ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    /**
     * 备案单号
     */
    private String regNo;

    /**
     * 病种编码
     */
    private String diseaseCode;

    /**
     * 病种名称
     */
    private String diseaseName;

    /**
     * 病种目录上的 ICD-10 口径（可能是单码 B18.1，也可能是区间 I10-I15）：临床侧按它对档案病种匹配
     */
    private String icdCode;

    /**
     * 备案状态（1-有效 2-已注销 3-已驳回）
     */
    private Integer regStatus;

    /**
     * 待遇生效日
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validStart;

    /**
     * 待遇终止日（null=长期）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate validEnd;

    /**
     * 备案日期
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate registerDate;
}
