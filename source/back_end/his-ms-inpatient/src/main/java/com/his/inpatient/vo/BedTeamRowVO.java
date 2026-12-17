package com.his.inpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;

/**
 * 医护包床对照行：一张床 + 归属医疗组 + 责任护士（不限/白班/夜班三套）
 */
@Data
public class BedTeamRowVO implements Serializable {

    /**
     * 床位ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bedId;

    /**
     * 床位号
     */
    private String bedNo;

    /**
     * 房间号（病室；空=床位还没挂到房间）
     */
    private String roomNo;

    /**
     * 病区ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long wardId;

    /**
     * 病区名称
     */
    private String wardName;

    /**
     * 科室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 科室名称
     */
    private String deptName;

    /**
     * 床位状态（0-维修 1-空闲 2-占用 3-锁定）
     */
    private Integer bedStatus;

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
     * 主诊医师ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long chiefDoctorId;

    /**
     * 主诊医师姓名
     */
    private String chiefDoctorName;

    /**
     * 责任护士ID（班次=不限）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long nurseId;

    /**
     * 责任护士姓名（班次=不限）
     */
    private String nurseName;

    /**
     * 白班责任护士ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long dayNurseId;

    /**
     * 白班责任护士姓名
     */
    private String dayNurseName;

    /**
     * 夜班责任护士ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long nightNurseId;

    /**
     * 夜班责任护士姓名
     */
    private String nightNurseName;
}