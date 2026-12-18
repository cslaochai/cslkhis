package com.his.operation.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 我的手术台次：主刀 / 助手 / 麻醉 / 巡回 / 洗手五类身份共用一行台次。
 *
 * <p>窄接口：只给「我今天站哪台、站什么岗、上一台谁交给我、下一台我交给谁」，
 * 不含审批意见、病案回写状态等管理字段（那些在手术排期的详情里）。
 */
@Data
public class OperationMyCaseVO implements Serializable {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String applyNo;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;
    private String admissionNo;
    private String patientName;
    private Integer gender;
    private String genderText;
    private Integer age;
    private String applyWardName;
    private String applyBedNo;

    private String operationRoom;
    private LocalDateTime plannedStartTime;
    private LocalDateTime plannedEndTime;
    private String plannedTimeText;

    private String plannedOperationName;
    private Integer operationLevel;
    private String operationLevelText;
    private Integer anesthesiaType;
    private String anesthesiaTypeText;

    private String surgeonName;
    private String assistantName;
    private String anesthetistName;
    private String circulatingNurseName;
    private String scrubNurseName;

    private Integer operationStatus;
    private String operationStatusText;
    private String preopCheckItems;
    private String preopCheckItemsText;

    /** 我在这台的身份，可能不止一个（如既做助手又顶巡回） */
    private List<String> myRoles;
    /** 上一台由谁交给我（同手术间、时间相邻） */
    private String prevHandoverText;
    /** 我这台交给谁（同手术间、时间相邻） */
    private String nextHandoverText;

    // 以下五个只用于服务端判定 myRoles，不出接口（出参只给结果身份，不给人员 id）
    @JsonIgnore
    private Long surgeonId;
    @JsonIgnore
    private String assistantIds;
    @JsonIgnore
    private Long anesthetistId;
    @JsonIgnore
    private Long circulatingNurseId;
    @JsonIgnore
    private Long scrubNurseId;
}
