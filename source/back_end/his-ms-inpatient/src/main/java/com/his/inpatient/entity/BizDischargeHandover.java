package com.his.inpatient.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 出院交接单（护士站与患者/家属办理物品清点、陪送与床位终末处理的留痕）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_discharge_handover")
public class BizDischargeHandover extends BaseEntity {

    /**
     * 交接单号（HO+yyyyMMdd+4位序号）
     */
    private String handoverNo;

    /**
     * 入院ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    /**
     * 患者ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    /**
     * 患者号
     */
    private String patientNo;

    /**
     * 患者姓名（交接时快照）
     */
    private String patientName;

    /**
     * 住院号（交接时快照）
     */
    private String admissionNo;

    /**
     * 科室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 科室名称（交接时快照）
     */
    private String deptName;

    /**
     * 病区名称（交接时快照）
     */
    private String wardName;

    /**
     * 床号（交接时快照）
     */
    private String bedNo;

    /**
     * 出院时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dischargeTime;

    /**
     * 离院类型（1-普通离院 2-转院 3-转社区 4-死亡）
     */
    private Integer handoverType;

    /**
     * 去向（转院/转社区填写接收机构）
     */
    private String destination;

    /**
     * 陪送人姓名
     */
    private String accompanyName;

    /**
     * 陪送人与患者关系
     */
    private String accompanyRelation;

    /**
     * 陪送人电话
     */
    private String accompanyPhone;

    /**
     * 随身物品清点说明
     */
    private String belongings;

    /**
     * 物品已清点确认（0-否 1-是）
     */
    private Integer belongingsConfirmed;

    /**
     * 患者/家属签字
     */
    private String patientSign;

    /**
     * 交接护士ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long nurseId;

    /**
     * 交接护士姓名
     */
    private String nurseName;

    /**
     * 交接时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime handoverTime;

    /**
     * 床位终末处理（0-未处理 1-已通知 2-已终末消毒）
     */
    private Integer bedCleanStatus;

    /**
     * 交接状态（1-待交接 2-已完成）
     */
    private Integer handoverStatus;

    /**
     * 备注
     */
    private String remark;

    /**
     * 删除标志（0-正常 1-删除）
     */
    @TableLogic
    private Integer delFlag;
}