package com.his.pharmacy.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 设备采购订单明细
 *
 * 与药品明细的区别：没有批号/生产日期/有效期（设备按台管理），多出序列号验收、拟用科室、保修月数。
 * 一台设备验收后写一行 sys_equipment，明细上的 received_qty 是"已验收台数"的推进量。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_purchase_order_detail_equipment")
public class BizPurchaseOrderEquipmentDetail extends BaseEntity {

    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;

    /** 采购订单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    /** 设备名称 */
    private String equipmentName;

    /** 品牌 */
    private String brand;

    /** 型号 */
    private String model;

    /** 设备类别（码值同 sys_equipment.category） */
    private Integer category;

    /** 采购数量（台） */
    private Integer quantity;

    /** 采购单价(元) */
    private BigDecimal unitPrice;

    /** 金额 = 数量 × 单价（服务端重算） */
    private BigDecimal amount;

    /** 已验收台数 */
    private Integer receivedQty;

    /** 拟用科室ID */
    private Long deptId;

    /** 拟用科室名称 */
    private String deptName;

    /** 保修月数 */
    private Integer warrantyMonths;

    /** 备注 */
    private String remark;
}