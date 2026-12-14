package com.his.pharmacy.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 设备采购明细出参
 */
@Data
public class PurchaseOrderEquipmentItemVO {

    /** 明细ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 采购订单ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderId;

    /** 设备名称 */
    private String equipmentName;

    /** 品牌 */
    private String brand;

    /** 型号 */
    private String model;

    /** 设备类别 */
    private Integer category;

    /** 采购数量（台） */
    private Integer quantity;

    /** 采购单价(元) */
    private BigDecimal unitPrice;

    /** 金额 */
    private BigDecimal amount;

    /** 已验收台数 */
    private Integer receivedQty;

    /** 拟用科室ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 拟用科室名称 */
    private String deptName;

    /** 保修月数 */
    private Integer warrantyMonths;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}