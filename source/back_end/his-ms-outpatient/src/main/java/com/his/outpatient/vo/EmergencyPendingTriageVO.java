package com.his.outpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 待分诊列表出参 —— 已挂急诊号、还没在分诊台定级的人。
 * <p>真实急诊流程是「先挂急诊号 → 分诊台测体征定分级 → 候诊」：挂号页/窗口挂出的急诊号
 * （regist_type=3）在分诊前不该出现在候诊墙上（没有分级就没有红黄绿区），
 * 分诊台必须先看到这批人，护士点开补体征、定分级即完成分诊。
 */
@Data
public class EmergencyPendingTriageVO {

    /** 挂号单ID（分诊登记按它复用，避免二次挂号） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long registId;

    /** 挂号单号 */
    private String registNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    private String patientNo;

    private String patientName;

    /** 性别（1-男 2-女 9-未知） */
    private Integer gender;

    private Integer age;

    private String phone;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

    /** 挂号时已指定的医生（通常为空，由分诊派单） */
    private String doctorName;

    /** 挂号时间 */
    private LocalDateTime registTime;

    /** 挂号至今等待分钟数（分诊台按等待倒排，等最久的先分诊） */
    private Long waitMinutes;
}
