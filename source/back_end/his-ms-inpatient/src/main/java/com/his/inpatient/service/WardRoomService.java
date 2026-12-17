package com.his.inpatient.service;

import com.his.inpatient.dto.WardBedUpsertDTO;
import com.his.inpatient.dto.WardRoomUpsertDTO;
import com.his.inpatient.vo.WardRoomVO;

import java.util.List;

/**
 * 病区病室与床位维护（病区 → 房间 → 床位 三级空间）
 */
public interface WardRoomService {

    /**
     * 病区下的房间树（房间 + 房间内床位）
     */
    List<WardRoomVO> listByWard(Long wardId);

    /**
     * 房间新增/修改，返回房间ID
     */
    Long upsertRoom(WardRoomUpsertDTO dto);

    /**
     * 删除房间（房间下还有床位时不允许）
     */
    void deleteRoom(Long id);

    /**
     * 床位新增/修改，返回床位ID；床号留空时按「房间号-床序」生成
     */
    Long upsertBed(WardBedUpsertDTO dto);

    /**
     * 删除床位（占用/预占中的不允许）
     */
    void deleteBed(Long bedId);
}
