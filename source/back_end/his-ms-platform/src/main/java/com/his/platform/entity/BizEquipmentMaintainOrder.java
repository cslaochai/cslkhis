package com.his.platform.entity;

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
 * 设备维保派工单（设备科把一张计划派给某个人/某个厂家去执行）。
 * <p>完工时生成一条维保记录（biz_equipment_maintain）并回写档案最近维保日期，
 * 计划状态同步置已完成——三段事实各自留痕，不做跨表冗余。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_equipment_maintain_order")
public class BizEquipmentMaintainOrder extends BaseEntity {

    /** 工单号（WB + 日期 + 序号） */
    private String orderNo;
    /** 维保计划ID（计划外临时派工为空） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long equipmentId;
    private String equipmentCode;
    private String equipmentName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;
    private String deptName;

    /** 维保类型（1-保养 2-维修 3-巡检） */
    private Integer maintainType;
    /** 责任方（1-原厂保修 2-第三方维保 3-设备科自修） */
    private Integer responsible;

    /** 派单人 */
    private String assignerName;
    /** 执行人 */
    private String handlerName;

    /** 计划日期 */
    private LocalDate planDate;
    /** 完工日期 */
    private LocalDate finishDate;

    /** 工单状态（1-待派工 2-已派工 3-已完成 4-已作废） */
    private Integer status;
    /** 完工生成的维保记录ID */
    private Long maintainId;
    /** 实际费用（元） */
    private BigDecimal cost;
    /** 维保结果（0-异常 1-正常） */
    private Integer maintainResult;
    /** 建单时已逾期天数 */
    private Integer overdueDays;

    @TableLogic
    private Integer delFlag;
}
