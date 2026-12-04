package com.his.operation.service;

import com.his.operation.dto.OperationRoomEquipmentSaveDTO;
import com.his.operation.vo.OperationRoomEquipmentVO;

import java.util.List;

/**
 * 手术间装备清单服务。
 */
public interface OperationRoomEquipmentService {

    /**
     * 按手术间列出装备清单（档位升序、品目编号升序）
     */
    List<OperationRoomEquipmentVO> listByRoom(Long roomId);

    /**
     * 整份替换某间房的装备清单，返回写入条数
     */
    int saveBatch(OperationRoomEquipmentSaveDTO dto);
}
