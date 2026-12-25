package com.his.operation.entity;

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
 * 手术人员改派留痕 —— 谁把谁换成谁、为什么换、谁操作的。
 *
 * <p>《手术安全核查制度》要求三方（手术医师、麻醉医师、手术室护士）在麻醉前、手术开始前、
 * 离室前逐项核查签名；人员一换，原核查就失效，所以改派必须留痕并在手术单上退回重新核对。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_operation_team_change")
public class BizOperationTeamChange extends BaseEntity {

    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;

    /** 手术申请单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long applyId;

    /** 手术申请单号（快照） */
    private String applyNo;

    /** 变更角色（1-主刀医师 2-助手 3-麻醉医师 4-巡回护士 5-洗手（器械）护士） */
    private Integer roleType;

    /** 原担任人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long oldEmployeeId;

    /** 原担任人姓名（快照） */
    private String oldEmployeeName;

    /** 新担任人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long newEmployeeId;

    /** 新担任人姓名（快照） */
    private String newEmployeeName;

    /** 变更原因 */
    private String reason;

    /**
     * 患者知情同意重新确认（0-未涉及（非术者变更） 1-已重新签署纸质同意书）。
     *
     * <p>术者变更属术式实施主体变化，须重新取得患者或家属书面同意；签字走纸质件随病历归档，
     * 这里只登记「是否已重新签署」，不做电子签。
     */
    private Integer consentReconfirmed;

    /** 操作人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;

    /** 操作人姓名（快照） */
    private String operatorName;

    /** 变更时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime changeTime;
}
