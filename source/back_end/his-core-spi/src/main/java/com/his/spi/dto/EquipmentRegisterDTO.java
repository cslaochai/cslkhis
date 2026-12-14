package com.his.spi.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 采购验收建档入参（跨模块：采购域 → 设备台账域）
 *
 * 只承载"一台设备"的档案事实，不含采购单的金额/数量口径；批次与库存概念在设备域不存在。
 */
@Data
public class EquipmentRegisterDTO implements Serializable {

    /** 设备名称 */
    private String equipmentName;

    /** 品牌 */
    private String brand;

    /** 型号 */
    private String model;

    /** 设备类别（码值同 sys_equipment.category） */
    private Integer category;

    /** 设备序列号（一机一号，验收时录入） */
    private String serialNo;

    /** 使用科室ID */
    private Long deptId;

    /** 使用科室名称 */
    private String deptName;

    /** 供应商ID */
    private Long supplierId;

    /** 供应商名称（按验收时点快照） */
    private String supplierName;

    /** 购置单价(元) */
    private BigDecimal purchasePrice;

    /** 购置日期（验收日期） */
    private LocalDate purchaseDate;

    /** 来源采购订单ID */
    private Long purchaseOrderId;

    /** 来源采购明细ID */
    private Long purchaseDetailId;

    /** 备注 */
    private String remark;
}