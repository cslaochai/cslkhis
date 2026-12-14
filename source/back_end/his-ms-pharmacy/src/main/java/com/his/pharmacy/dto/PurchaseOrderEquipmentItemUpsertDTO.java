package com.his.pharmacy.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 设备采购明细入参（单行一台型号，数量为台数）
 */
@Data
public class PurchaseOrderEquipmentItemUpsertDTO {

    /** 设备名称 */
    @NotBlank(message = "设备名称不能为空")
    @Size(max = 200, message = "设备名称最长 200 位")
    private String equipmentName;

    /** 品牌 */
    @Size(max = 100, message = "品牌最长 100 位")
    private String brand;

    /** 型号 */
    @Size(max = 100, message = "型号最长 100 位")
    private String model;

    /** 设备类别（1~10，码值见 EquipmentCategoryEnum） */
    @NotNull(message = "设备类别不能为空")
    private Integer category;

    /** 采购数量（台） */
    @NotNull(message = "采购数量不能为空")
    @Min(value = 1, message = "采购数量至少 1 台")
    private Integer quantity;

    /** 采购单价(元) */
    @NotNull(message = "采购单价不能为空")
    @DecimalMin(value = "0", message = "采购单价不能为负")
    private BigDecimal unitPrice;

    /** 拟用科室ID */
    private Long deptId;

    /** 拟用科室名称 */
    @Size(max = 100, message = "科室名称最长 100 位")
    private String deptName;

    /** 保修月数 */
    @Min(value = 0, message = "保修月数不能为负")
    private Integer warrantyMonths;

    /** 备注 */
    @Size(max = 500, message = "备注最长 500 位")
    private String remark;
}