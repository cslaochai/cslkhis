package com.his.inpatient.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 病室（病房）：病区下的空间单元，床位挂在它下面。
 *
 * <p>只承载空间（房间号、类型、排序、启停）。门牌上的「责任医师 / 责任护士」不是房间属性，
 * 而是把房间内在院患者的患者级管床关系（biz_attending_relation / biz_charge_nurse_relation）
 * 汇总出来的展示口径 —— 责任跟患者走，患者换人、医护轮转都不需要改房间。
 */
@Data
@TableName("sys_ward_room")
public class SysWardRoom implements Serializable {

    /**
     * 病室ID
     */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 病区ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long wardId;

    /**
     * 科室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 房间号（病区内唯一，如 101）
     */
    private String roomNo;

    /**
     * 房间名称（可空，如「东侧三人间」）
     */
    private String roomName;

    /**
     * 房间类型（1-单人间 2-双人间 3-三人间 4-四人间及以上 5-隔离间）
     */
    private Integer roomType;

    /**
     * 房间排序号（病区内展示顺序）
     */
    private Integer sortNo;

    /**
     * 状态（0-停用 1-启用）
     */
    private Integer status;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建人
     */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /**
     * 创建时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新人
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /**
     * 更新时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 删除标志（0-正常 1-删除）
     */
    @TableLogic
    private Integer delFlag;

    /**
     * 创建人 ID（登录用户 id）
     */
    @TableField(fill = FieldFill.INSERT)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long createById;

    /**
     * 更新人 ID（登录用户 id）
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long updateById;
}
