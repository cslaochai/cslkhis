package com.his.operation.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;

/**
 * 手术间装备清单出参（手术间装备弹框表格）。
 */
@Data
public class OperationRoomEquipmentVO implements Serializable {

    /**
     * 主键ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /**
     * 手术间ID
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long roomId;

    /**
     * WS/T 835 附录 A 品目编号
     */
    private Integer itemNo;

    /**
     * 装备品目名称
     */
    private String itemName;

    /**
     * 装备品类
     */
    private String itemGroup;

    /**
     * 配置档位（1-A 2-B 3-C）
     */
    private Integer tier;

    /**
     * 配置档位文本
     */
    private String tierText;

    /**
     * 应配数量
     */
    private Integer requiredQty;

    /**
     * 实有设备台账编码（空=台账未按间建档）
     */
    private String equipmentCode;

    /**
     * 备注
     */
    private String remark;
}
