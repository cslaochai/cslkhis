package com.his.patient.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 体检结果列表行（只放列表页真实渲染的列）。
 */
@Data
public class CheckupReportVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 体检编号
     */
    private String recordNo;

    /**
     * 体检人姓名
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
     * 体检对象（1-个人 2-团体）
     */
    private Integer personType;

    /**
     * 套餐名称（登记时快照）
     */
    private String packageName;

    /**
     * 体检日期
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate checkupDate;

    /**
     * 项目总数
     */
    private Integer itemCount;

    /**
     * 异常项数（abnormal_flag = 1）
     */
    private Integer abnormalCount;

    /**
     * 待查项数（abnormal_flag = 2）
     */
    private Integer pendingCount;

    /**
     * 总检医师
     */
    private String doctorName;

    /**
     * 报告时间
     */
    private LocalDateTime reportTime;
}