package com.his.spi.service;

import com.his.spi.dto.EquipmentRegisterDTO;

/**
 * 设备验收建档端口（跨模块）
 *
 * 采购域只负责"买了什么"，设备域负责"台账长什么样"：编码生成、在用状态、物流设备与物联网接入台账的绑定
 * 都留在宿主模块，采购侧不碰 sys_equipment。
 */
public interface EquipmentRegisterService {

    /**
     * 按验收结果建一台设备档案（一台一行，序列号一机一号）
     *
     * @return 新建台账的设备ID
     */
    Long registerFromPurchase(EquipmentRegisterDTO dto);
}