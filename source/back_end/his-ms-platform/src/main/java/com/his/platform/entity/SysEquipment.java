package com.his.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.EqualsAndHashCode;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 设备档案实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_equipment")
public class SysEquipment extends BaseEntity {

    /**
     * 设备编码
     */
    private String equipmentCode;
    /**
     * 设备名称
     */
    private String equipmentName;

    /**
     * 设备类别（字典 his_equipment_category，1~8；8-物流设备）
     */
    private Integer category;

    /**
     * 使用科室ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;
    /**
     * 使用科室名称
     */
    private String deptName;
    /**
     * 品牌
     */
    private String brand;
    /**
     * 型号
     */
    private String model;

    /**
     * 设备序列号（一机一号，采购验收时录入；手建档可空）
     */
    private String serialNo;

    /**
     * 供应商ID（复用全院 sys_supplier；同一家公司既供药品也供设备）
     */
    private Long supplierId;
    /**
     * 供应商名称快照（建档时点，供应商改名不动历史档案）
     */
    private String supplierName;
    /**
     * 购置日期（编辑时可清空，故 updateStrategy=ALWAYS 让 null 也写回库）
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate purchaseDate;
    /**
     * 购置价格(元)（编辑时可清空）
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal purchasePrice;

    /**
     * 来源采购订单ID（采购验收生成台账时写入，手工建档为空）—— 台账反查单据的唯一线索
     */
    private Long purchaseOrderId;
    /**
     * 来源采购明细ID
     */
    private Long purchaseDetailId;

    /**
     * 状态（字典 his_equipment_status）:1-在用 2-停用 3-维修中 4-报废
     */
    private Integer status;

    /**
     * 是否进入设备共享池（0-否 1-是）。只控制可租借，不影响设备台账维保/计量。
     */
    private Integer rentable;

    /**
     * 维保周期(天)（编辑时可清空）
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer maintainCycleDays;
    /**
     * 最近维保日期
     */
    private LocalDate lastMaintainDate;

    /**
     * 保修到期日（编辑时可清空）。到期日之前由原厂承担，之后转第三方维保或自修。
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate warrantyEnd;

    /**
     * 删除标志（0-正常 1-删除）
     */
    @TableLogic
    private Integer delFlag;
    /**
     * 备注
     */
    private String remark;
}
