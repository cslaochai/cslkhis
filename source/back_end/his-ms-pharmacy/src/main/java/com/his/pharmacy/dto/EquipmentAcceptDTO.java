package com.his.pharmacy.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 设备验收入参：一行明细填若干序列号，一台序列号对应建一台台账
 */
@Data
public class EquipmentAcceptDTO {

    /** 采购订单ID */
    @NotNull(message = "采购订单不能为空")
    private Long orderId;

    /** 本次验收的明细行 */
    @NotEmpty(message = "请至少录入一行验收明细")
    @Valid
    private List<EquipmentAcceptItemDTO> items;
}