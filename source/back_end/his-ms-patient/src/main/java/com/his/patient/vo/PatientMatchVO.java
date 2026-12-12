package com.his.patient.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 建档查重命中结果（按身份证号匹配到的既有档案）。
 *
 * <p>只回答一件事：这个身份证在库里是不是已经有人了、这个人是谁。
 * 因此只带「用来认人」的字段，不回过敏史、费别、账户等宽字段；
 * 手机号按展示口径脱敏（建档弹窗只是提示，不是编辑回显，不需要明文）。
 */
@Data
public class PatientMatchVO implements Serializable {

    /**
     * 档案ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 患者号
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
     * 年龄（岁）
     */
    private Integer age;

    /**
     * 手机号脱敏值（138****5678）
     */
    private String phoneMasked;

    /**
     * 建档时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /**
     * 最近就诊时间（结诊时回写，为空表示还没就诊过）
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastVisitTime;

    /**
     * 最近就诊科室名
     */
    private String lastVisitDeptName;
}