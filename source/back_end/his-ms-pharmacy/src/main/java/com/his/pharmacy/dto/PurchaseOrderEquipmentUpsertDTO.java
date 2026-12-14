package com.his.pharmacy.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 设备采购订单新增/修改入参（orderId 为空=新增）
 *
 * 与药品采购分开一个入参：两边明细结构差得太远（药品要批号效期，设备要类别/科室/保修），
 * 合并成一个 items 会让所有字段恒有空值。单头共用 biz_purchase_order，靠 biz_type=3 区分。
 */
@Data
public class PurchaseOrderEquipmentUpsertDTO {

    /** 订单ID（null=新增） */
    private Long orderId;

    /** 供应商ID（应为经营范围含 2-器械设备 的供应商） */
    @NotNull(message = "供应商不能为空")
    private Long supplierId;

    /** 下单时间（空则取服务端当前时间） */
    private LocalDateTime orderTime;

    /** 备注 */
    @Size(max = 500, message = "备注最长 500 位")
    private String remark;

    /** 设备明细 */
    @NotEmpty(message = "采购明细不能为空，至少要有一条")
    @Valid
    private List<PurchaseOrderEquipmentItemUpsertDTO> items;
}