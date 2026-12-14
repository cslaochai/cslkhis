package com.his.pharmacy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 单行验收：明细ID + 本次验收的序列号列表（一个序列号 = 一台设备）
 */
@Data
public class EquipmentAcceptItemDTO {

    /** 设备采购明细ID */
    @NotNull(message = "明细不能为空")
    private Long detailId;

    /** 本次验收序列号（台数由序列号个数决定） */
    @NotEmpty(message = "请录入本次验收的设备序列号")
    private List<@NotBlank(message = "序列号不能为空") String> serialNos;
}