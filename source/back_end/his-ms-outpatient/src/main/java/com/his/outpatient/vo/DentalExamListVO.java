package com.his.outpatient.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 口腔牙位检查单列表出参：只放列表要渲染的列，牙位明细走详情接口。
 */
@Data
public class DentalExamListVO implements Serializable {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String examNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    private String patientNo;

    private String patientName;

    private String deptName;

    private Integer dentition;

    private String dentitionLabel;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime examTime;

    private String doctorName;

    private Integer status;

    private String statusLabel;

    /**
     * 异常牙数：列表一眼看出这张图有没有问题
     */
    private Integer abnormalCount;

    private String remark;
}
