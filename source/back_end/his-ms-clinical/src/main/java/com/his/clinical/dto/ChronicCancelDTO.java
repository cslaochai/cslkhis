package com.his.clinical.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 慢病档案作废入参。
 *
 * <p>作废是「这条档案不该存在」的管理动作，必须写清为什么 ——
 * 与终止长处方一致，作废也要能事后追溯（误建档/重复建档/诊断录错/患者死亡）。
 */
@Data
public class ChronicCancelDTO {

    @NotNull(message = "档案ID不能为空")
    private Long recordId;

    @NotBlank(message = "请填写作废原因")
    private String reason;
}
