package com.his.operation.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.common.enums.EquipmentTierEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.operation.dto.OperationRoomEquipmentItemDTO;
import com.his.operation.dto.OperationRoomEquipmentSaveDTO;
import com.his.operation.entity.BizOperationRoomEquipment;
import com.his.operation.entity.SysOperationRoom;
import com.his.operation.mapper.BizOperationRoomEquipmentMapper;
import com.his.operation.mapper.SysOperationRoomMapper;
import com.his.operation.service.OperationRoomEquipmentService;
import com.his.operation.vo.OperationRoomEquipmentVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 手术间装备清单服务实现。
 * <p>
 * 写入形态是「按房间整份替换」：清单是配置，不是流水，改一条不该留历史行。
 * 本表无 del_flag，删除一律 purgeByRoom 物理删（唯一键 uk_room_item 不含 del_flag，软删占键）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OperationRoomEquipmentServiceImpl implements OperationRoomEquipmentService {

    /**
     * 品目名称列宽（varchar(100)），超长截断而不是 400：粘贴标准原文时不该整单失败
     */
    private static final int ITEM_NAME_MAX = 100;
    private static final int ITEM_GROUP_MAX = 64;
    private static final int EQUIPMENT_CODE_MAX = 32;

    private final BizOperationRoomEquipmentMapper equipmentMapper;
    private final SysOperationRoomMapper roomMapper;

    @Override
    public List<OperationRoomEquipmentVO> listByRoom(Long roomId) {
        return equipmentMapper.selectList(new LambdaQueryWrapper<BizOperationRoomEquipment>()
                        .eq(BizOperationRoomEquipment::getRoomId, roomId)
                        .orderByAsc(BizOperationRoomEquipment::getTier)
                        .orderByAsc(BizOperationRoomEquipment::getItemNo)
                        .orderByAsc(BizOperationRoomEquipment::getId))
                .stream().map(this::toVO).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int saveBatch(OperationRoomEquipmentSaveDTO dto) {
        Long roomId = dto.getRoomId();
        SysOperationRoom room = roomMapper.selectById(roomId);
        if (room == null) {
            throw new BusinessException("手术间不存在，无法保存装备清单");
        }

        // 同一间房同一品目只能有一条：不拦下来就是唯一键 Duplicate entry 兜成 500
        Set<String> seen = new HashSet<>();
        for (OperationRoomEquipmentItemDTO item : dto.getItems()) {
            String name = truncate(TextUtil.trim(item.getItemName()), ITEM_NAME_MAX);
            if (!seen.add(name)) {
                throw new BusinessException("装备品目「" + name + "」在这间房里重复了，请合并成一条再保存");
            }
        }

        int purged = equipmentMapper.purgeByRoom(roomId);
        int inserted = 0;
        for (OperationRoomEquipmentItemDTO item : dto.getItems()) {
            BizOperationRoomEquipment entity = new BizOperationRoomEquipment();
            entity.setRoomId(roomId);
            entity.setItemNo(item.getItemNo());
            entity.setItemName(truncate(TextUtil.trim(item.getItemName()), ITEM_NAME_MAX));
            entity.setItemGroup(truncate(TextUtil.trim(item.getItemGroup()), ITEM_GROUP_MAX));
            entity.setTier(item.getTier());
            entity.setRequiredQty(item.getRequiredQty());
            entity.setEquipmentCode(truncate(TextUtil.trim(item.getEquipmentCode()), EQUIPMENT_CODE_MAX));
            entity.setRemark(item.getRemark());
            equipmentMapper.insert(entity);
            inserted++;
        }
        log.info("手术间 {}（{}）装备清单已整份替换：清 {} 行，写 {} 行", room.getRoomCode(), room.getRoomName(), purged, inserted);
        return inserted;
    }

    private OperationRoomEquipmentVO toVO(BizOperationRoomEquipment entity) {
        OperationRoomEquipmentVO vo = new OperationRoomEquipmentVO();
        vo.setId(entity.getId());
        vo.setRoomId(entity.getRoomId());
        vo.setItemNo(entity.getItemNo());
        vo.setItemName(entity.getItemName());
        vo.setItemGroup(entity.getItemGroup());
        vo.setTier(entity.getTier());
        vo.setTierText(EquipmentTierEnum.getLabel(entity.getTier()));
        vo.setRequiredQty(entity.getRequiredQty());
        vo.setEquipmentCode(entity.getEquipmentCode());
        vo.setRemark(entity.getRemark());
        return vo;
    }

    /**
     * 截到列宽；null 原样返回（可空列）
     */
    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
