package com.his.inpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;

/**
 * 分床时解析出的默认医护（配置层 → 实例层的搬运工，不对外展示）
 */
@Data
public class BedTeamDefaultVO implements Serializable {

    /**
     * 默认主管医师ID（医疗组主诊医师）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long doctorId;

    /**
     * 默认主管医师姓名
     */
    private String doctorName;

    /**
     * 医疗组ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long groupId;

    /**
     * 医疗组名称
     */
    private String groupName;

    /**
     * 默认责任护士ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long nurseId;

    /**
     * 默认责任护士姓名
     */
    private String nurseName;
}