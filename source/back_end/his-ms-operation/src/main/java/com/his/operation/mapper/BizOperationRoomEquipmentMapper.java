package com.his.operation.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.operation.entity.BizOperationRoomEquipment;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 手术间装备清单 Mapper。
 */
@Mapper
public interface BizOperationRoomEquipmentMapper extends BaseMapper<BizOperationRoomEquipment> {

    /**
     * 物理删除某间房的整份清单（撞的是 uk_room_item：软删占键，清单是整体替换写入）
     */
    @Delete("DELETE FROM biz_operation_room_equipment WHERE room_id = #{roomId}")
    int purgeByRoom(@Param("roomId") Long roomId);
}
