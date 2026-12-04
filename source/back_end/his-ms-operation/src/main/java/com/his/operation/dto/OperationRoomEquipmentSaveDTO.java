package com.his.operation.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 手术间装备清单整体保存入参（按房间整份替换，不做行级增量）。
 */
@Data
public class OperationRoomEquipmentSaveDTO implements Serializable {

    /**
     * 手术间ID
     */
    @NotNull(message = "手术间ID不能为空")
    private Long roomId;

    /**
     * 清单条目（整份替换；传空清单走「清空」由前端显式确认，不做静默清空）
     */
    @NotEmpty(message = "装备清单至少要有一项")
    @Valid
    private List<OperationRoomEquipmentItemDTO> items;
}
