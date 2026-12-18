package com.his.platform.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 权限申请单：临时授权的「谁申请、谁批的、给谁、给到哪天、为什么」凭证。
 *
 * <p>一行 = 一次临时岗位授权。审批通过时落一条 {@code sys_employee_post}
 * （grant_source=2 临时授权），到期由定时任务按 post_id 下线并回写状态。
 * 回收只删自己落地的那条岗位，人工配置的岗位一行都不动。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_perm_apply")
public class SysPermApply extends BaseEntity {

    /**
     * 申请单号（PA + yyyyMMdd + 6 位当日序号）
     */
    private String applyNo;

    /**
     * 申请类型（1-临时角色授权）
     */
    private Integer applyType;

    /**
     * 被授权员工ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long employeeId;

    /**
     * 被授权员工姓名（申请时快照）
     */
    private String employeeName;

    /**
     * 授权科室ID（岗位落点）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 授权科室名称（申请时快照）
     */
    private String deptName;

    /**
     * 授权角色ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long roleId;

    /**
     * 授权角色名称（申请时快照）
     */
    private String roleName;

    /**
     * 生效日期
     */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate validFrom;

    /**
     * 失效日期（含当日）
     */
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDate validUntil;

    /**
     * 申请理由（岗位职责、覆盖时段、为何不能长期授权）
     */
    private String reason;

    /**
     * 状态（1-待审批 2-已生效 3-已驳回 4-已撤销 5-已到期回收 6-已提前回收）
     */
    private Integer status;

    /**
     * 落地的员工岗位ID：回收按它下线，避免误删人工配置的岗位
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long postId;

    /**
     * 审批人ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long approverId;

    /**
     * 审批人姓名
     */
    private String approverName;

    /**
     * 审批时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime approveTime;

    /**
     * 审批意见
     */
    private String approveRemark;

    /**
     * 到期提醒发送时间（每个申请单只提醒一次）
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime remindTime;

    /**
     * 回收时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime recycleTime;

    /**
     * 逻辑删除标志（0 未删除 1 已删除）
     */
    @TableLogic
    private Integer delFlag;
}