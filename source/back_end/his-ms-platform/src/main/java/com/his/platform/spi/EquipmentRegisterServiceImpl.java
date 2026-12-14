package com.his.platform.spi;

import com.his.common.enums.EquipmentCategoryEnum;
import com.his.common.enums.EquipmentStatusEnum;
import com.his.common.util.TextUtil;
import com.his.platform.entity.SysEquipment;
import com.his.platform.mapper.SysEquipmentMapper;
import com.his.spi.dto.EquipmentRegisterDTO;
import com.his.spi.service.EquipmentRegisterService;
import com.his.spi.service.IotRobotDeviceService;
import com.his.spi.service.RedisSequenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 设备验收建档端口实现：只依赖本模块 mapper 与基础设施端口，不注入平台编排 Service，保持叶子实现
 * （注入 EquipmentServiceImpl 会把平台整张服务图拖进采购模块的调用链）。
 */
@Service
@RequiredArgsConstructor
public class EquipmentRegisterServiceImpl implements EquipmentRegisterService {

    private final SysEquipmentMapper sysEquipmentMapper;
    private final RedisSequenceService redisSequenceService;
    private final IotRobotDeviceService iotRobotDeviceService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long registerFromPurchase(EquipmentRegisterDTO dto) {
        SysEquipment e = new SysEquipment();
        // 台账编码验收时自动生成：设备科手上没有院方资产编码，先给院内流水号，后续可换正式资产编号
        e.setEquipmentCode("EQ" + String.format("%06d", redisSequenceService.next("EQUIPMENT")));
        e.setEquipmentName(TextUtil.trim(dto.getEquipmentName()));
        e.setCategory(dto.getCategory());
        e.setBrand(TextUtil.trim(dto.getBrand()));
        e.setModel(TextUtil.trim(dto.getModel()));
        e.setSerialNo(TextUtil.trim(dto.getSerialNo()));
        e.setDeptId(dto.getDeptId());
        e.setDeptName(TextUtil.trim(dto.getDeptName()));
        e.setSupplierId(dto.getSupplierId());
        e.setSupplierName(TextUtil.trim(dto.getSupplierName()));
        e.setPurchaseDate(dto.getPurchaseDate());
        e.setPurchasePrice(dto.getPurchasePrice());
        e.setPurchaseOrderId(dto.getPurchaseOrderId());
        e.setPurchaseDetailId(dto.getPurchaseDetailId());
        e.setStatus(EquipmentStatusEnum.IN_SERVICE.getCode());
        // 新验收设备不进共享池：共享池是"闲置可借"的，刚到的设备直接进科室使用
        e.setRentable(0);
        e.setRemark(TextUtil.trim(dto.getRemark()));
        sysEquipmentMapper.insert(e);

        // 物流设备（8）同步物联网接入台账，否则派单算法看不到这台车
        if (EquipmentCategoryEnum.isLogistics(e.getCategory())) {
            iotRobotDeviceService.syncRobot(e.getEquipmentCode(), e.getEquipmentName(), e.getDeptId(),
                    e.getDeptName(), 1, e.getId());
        }
        return e.getId();
    }
}