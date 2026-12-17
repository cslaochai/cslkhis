package com.his.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 设备维保计划（年度计划行：这台设备这一年这一月该做一次保养/计量）。
 * <p>一条计划只回答「什么时候、给谁、让谁去做、预算多少」；派工与执行落到派工单。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_equipment_maintain_plan")
public class BizEquipmentMaintainPlan extends BaseEntity {

    /** 计划年度 */
    private Integer planYear;
    /** 计划月份（1-12） */
    private Integer planMonth;

    /** 设备ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipmentId;
    private String equipmentCode;
    private String equipmentName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;
    private String deptName;

    /** 计划类型（1-保养 2-维修 3-巡检） */
    private Integer maintainType;
    /** 本次计划周期（天） */
    private Integer cycleDays;
    /** 计划执行日期 */
    private LocalDate planDate;
    /** 责任方（1-原厂保修 2-第三方维保 3-自修） */
    private Integer responsible;
    /** 预算费用（元） */
    private BigDecimal budget;
    /** 计划状态（1-待执行 2-已派工 3-已完成 4-已取消） */
    private Integer status;
    /** 最新派工单ID */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long orderId;
    private String remark;

    @TableLogic
    private Integer delFlag;
}
