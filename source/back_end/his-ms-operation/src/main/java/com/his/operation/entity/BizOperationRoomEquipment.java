package com.his.operation.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 手术间装备清单（清单是「这间房按标准应配什么」，不是台账实物）。
 * <p>
 * 品目与档位口径来自 WS/T 835—2024 附录 A；应配数量来自该标准第 6 章
 * （如每个手术间麻醉机 1 台、注射泵 2 台，三级医院 ≥3 台）。
 * equipment_code 是「实有那一台」的台账编码，为空即表示台账尚未按间建档——差额就是配置缺口。
 * <p>
 * ⚠ 本表唯一键 uk_room_item 不含 del_flag，整体替换/删除一律物理删（见 mapper purgeByRoom）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_operation_room_equipment")
public class BizOperationRoomEquipment extends BaseEntity {

    /**
     * 手术间ID（sys_operation_room.id）
     */
    private Long roomId;

    /**
     * WS/T 835 附录 A 品目编号（1~70；医院自建条目为空）
     */
    private Integer itemNo;

    /**
     * 装备品目名称
     */
    private String itemName;

    /**
     * 装备品类（如 手术间内基础装备、基础麻醉装备）
     */
    private String itemGroup;

    /**
     * 配置档位（1-A档基础必配 2-B档三级增配 3-C档选配）
     */
    private Integer tier;

    /**
     * 应配数量
     */
    private Integer requiredQty;

    /**
     * 实有设备台账编码（sys_equipment.equipment_code；空=台账未按间建档）
     */
    private String equipmentCode;

    /**
     * 备注
     */
    private String remark;
}
