package com.his.operation.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 我的手术台次：主刀 / 助手 / 麻醉 / 巡回 / 洗手五类身份共用一行台次。
 *
 * <p>窄接口：给「我今天站哪台、站什么岗、上一台谁交给我、下一台我交给谁」，
 * 外加卡片就地操作所需的状态开关（canPreopCheck/canStart/canFinish）与主刀 id；
 * 审批意见、病案回写状态等管理字段仍在手术排期详情里，不在这里展开。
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
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedStartTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime plannedEndTime;
    private String plannedTimeText;

    private String plannedOperationName;
    private String plannedOperationCode;
    private Integer operationLevel;
    private String operationLevelText;
    private Integer anesthesiaType;
    private String anesthesiaTypeText;

    /** 急诊标记：未定版的急诊单也允许术前核对（与手术排期 decorate 同口径） */
    private Integer isEmergency;
    /** 排台阶段（0 未排期 / 1 占位 / 2 定版），术前核对要求定版 */
    private Integer scheduleStage;
    /** 实际开台时间：非空表示已开台，开台按钮据此收起（开台不改状态） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime operationStartTime;

    /** 卡片就地操作的状态型开关（权限仍由前端 hasPerm 叠加，后端写接口各自再鉴权） */
    private Boolean canPreopCheck;
    private Boolean canStart;
    private Boolean canFinish;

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

    // 人员 id 主要用于服务端判定 myRoles；主刀 id 同时出参，供三方核查弹框默认选中本场手术医师。
    // 其余 id 不出参（卡片只给姓名，麻醉/护士签名在核查弹框里按当轮在场人选择）。
    @JsonSerialize(using = ToStringSerializer.class)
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
