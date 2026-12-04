package com.his.operation.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 手术间装备清单的单条入参。
 */
@Data
public class OperationRoomEquipmentItemDTO implements Serializable {

    /**
     * WS/T 835 附录 A 品目编号（1~70；医院自建条目可空）
     */
    private Integer itemNo;

    /**
     * 装备品目名称
     */
    @NotBlank(message = "装备品目名称不能为空")
    private String itemName;

    /**
     * 装备品类（如 手术间内基础装备、基础麻醉装备）
     */
    private String itemGroup;

    /**
     * 配置档位（1-A档基础必配 2-B档三级增配 3-C档选配）
     */
    @NotNull(message = "配置档位不能为空")
    @AllowedValues(values = {"1", "2", "3"}, message = "配置档位取值不合法")
    private Integer tier;

    /**
     * 应配数量
     */
    @NotNull(message = "应配数量不能为空")
    @Min(value = 0, message = "应配数量不能为负数")
    @Max(value = 99, message = "应配数量不能超过 99")
    private Integer requiredQty;

    /**
     * 实有设备台账编码（可空；空=台账未按间建档）
     */
    private String equipmentCode;

    /**
     * 备注
     */
    private String remark;
}
