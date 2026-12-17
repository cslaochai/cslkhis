package com.his.platform.service.impl;


import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.constant.DictTypeConst;
import com.his.common.enums.EquipmentCategoryEnum;
import com.his.common.enums.EquipmentStatusEnum;
import com.his.common.enums.MaintainTypeEnum;
import com.his.common.enums.MeteringTypeEnum;
import com.his.common.enums.QualifiedResultEnum;
import com.his.common.enums.TreatmentRecordStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.platform.dto.*;
import com.his.platform.entity.BizEquipmentMaintain;
import com.his.platform.entity.BizEquipmentMetering;
import com.his.platform.entity.SysEquipment;
import com.his.platform.mapper.BizEquipmentMaintainMapper;
import com.his.platform.mapper.BizEquipmentMeteringMapper;
import com.his.platform.mapper.SysEquipmentMapper;
import com.his.platform.service.DictCacheService;
import com.his.platform.service.EquipmentService;
import com.his.spi.service.IotRobotDeviceService;
import com.his.common.utils.UserUtils;
import com.his.platform.vo.EquipmentVO;
import com.his.platform.vo.MaintainVO;
import com.his.platform.vo.MeteringVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 设备档案/维保/计量服务。
 */
@Service
@RequiredArgsConstructor
public class EquipmentServiceImpl extends ServiceImpl<SysEquipmentMapper, SysEquipment> implements EquipmentService {
    private final SysEquipmentMapper sysEquipmentMapper;

    private final BizEquipmentMaintainMapper bizEquipmentMaintainMapper;

    private final BizEquipmentMeteringMapper bizEquipmentMeteringMapper;

    private final DictCacheService dictCacheService;

    private final IotRobotDeviceService iotRobotDeviceService;

    public IPage<EquipmentVO> listPage(EquipmentPageQueryDTO q) {
        String kw = TextUtil.trim(q.getKeyword());
        LambdaQueryWrapper<SysEquipment> w = new LambdaQueryWrapper<SysEquipment>()
                .eq(q.getCategory() != null, SysEquipment::getCategory, q.getCategory())
                .eq(q.getStatus() != null, SysEquipment::getStatus, q.getStatus())
                .eq(q.getRentable() != null, SysEquipment::getRentable, q.getRentable())
                .and(TextUtil.hasText(kw), x -> x
                        .like(SysEquipment::getEquipmentCode, kw)
                        .or().like(SysEquipment::getEquipmentName, kw)
                        .or().like(SysEquipment::getModel, kw)
                        // 采购验收后设备科手上只有出厂序列号，按序列号必须能直接查到这台机器
                        .or().like(SysEquipment::getSerialNo, kw)
                        .or().like(SysEquipment::getDeptName, kw))
                .orderByDesc(SysEquipment::getId);
        IPage<SysEquipment> page = sysEquipmentMapper.selectPage(new Page<>(q.getPageNum(), q.getPageSize()), w);
        Map<Long, LocalDate> meteringMap = latestMeteringValidMap(
                page.getRecords().stream().map(SysEquipment::getId).toList());
        return page.convert(e -> toVo(e, meteringMap.get(e.getId())));
    }

    public EquipmentVO getDetailById(Long equipmentId) {
        SysEquipment e = requireEquipment(equipmentId);
        EquipmentVO vo = toVo(e, latestMeteringValidMap(List.of(equipmentId)).get(equipmentId));        vo.setRecentMaintains(bizEquipmentMaintainMapper.selectList(new LambdaQueryWrapper<BizEquipmentMaintain>()
                        .eq(BizEquipmentMaintain::getEquipmentId, equipmentId)
                        .orderByDesc(BizEquipmentMaintain::getMaintainDate)
                        .orderByDesc(BizEquipmentMaintain::getId)
                        .last("LIMIT 10"))
                .stream().map(this::toMaintainVo).toList());
        vo.setRecentMeterings(bizEquipmentMeteringMapper.selectList(new LambdaQueryWrapper<BizEquipmentMetering>()
                        .eq(BizEquipmentMetering::getEquipmentId, equipmentId)
                        .orderByDesc(BizEquipmentMetering::getMeteringDate)
                        .orderByDesc(BizEquipmentMetering::getId)
                        .last("LIMIT 10"))
                .stream().map(this::toMeteringVo).toList());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRentable(EquipmentRentableDTO dto) {
        SysEquipment e = requireEquipment(dto.getId());
        e.setRentable(dto.getRentable());
        sysEquipmentMapper.updateById(e);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void equipmentUpsert(EquipmentUpsertDTO dto) {
        String code = TextUtil.trim(dto.getEquipmentCode());
        String name = TextUtil.trim(dto.getEquipmentName());
        // 资产编号全库唯一：同一台设备建两份档案，维保/计量记录会挂到不同行，台账再也对不上实物
        long duplicated = count(new LambdaQueryWrapper<SysEquipment>()
                .eq(SysEquipment::getEquipmentCode, code)
                .ne(dto.getId() != null, SysEquipment::getId, dto.getId()));
        if (duplicated > 0) {
            throw new BusinessException(400, "设备编码已存在：" + code);
        }
        SysEquipment e = dto.getId() == null ? new SysEquipment() : requireEquipment(dto.getId());
        // 资产编号建档后不可改：改编号等于换一台设备，维保/计量历史与物联网接入行都会对不上
        if (dto.getId() != null && !code.equals(e.getEquipmentCode())) {
            throw new BusinessException(400, "设备编码建档后不可修改（原编码 " + e.getEquipmentCode() + "）");
        }
        boolean logistics = EquipmentCategoryEnum.isLogistics(dto.getCategory());

        e.setEquipmentCode(code);
        e.setEquipmentName(name);
        e.setCategory(dto.getCategory());
        e.setDeptId(dto.getDeptId());
        e.setDeptName(TextUtil.trim(dto.getDeptName()));
        e.setBrand(TextUtil.trim(dto.getBrand()));
        e.setModel(TextUtil.trim(dto.getModel()));
        e.setSerialNo(TextUtil.trim(dto.getSerialNo()));
        e.setSupplierId(dto.getSupplierId());
        e.setSupplierName(TextUtil.trim(dto.getSupplierName()));
        e.setPurchaseDate(dto.getPurchaseDate());
        e.setPurchasePrice(dto.getPurchasePrice());
        e.setStatus(dto.getStatus());
        // 机器人不进共享池：共享池是"闲置可借"的医疗设备，车由派单驱动，不对外借
        e.setRentable(logistics ? 0 : (dto.getRentable() == null ? 0 : dto.getRentable()));
        e.setMaintainCycleDays(dto.getMaintainCycleDays());
        if (dto.getLastMaintainDate() != null) {
            e.setLastMaintainDate(dto.getLastMaintainDate());
        }
        e.setRemark(TextUtil.trim(dto.getRemark()));

        if (dto.getId() == null) {
            save(e);
        } else {
            updateById(e);
            // updateById 默认忽略 null：把厂商清空再保存会变成「界面上没了、库里还留着」，
            // 这两列是可选档案，选了才能清，故显式置空
            if (dto.getSupplierId() == null) {
                update(new LambdaUpdateWrapper<SysEquipment>()
                        .eq(SysEquipment::getId, dto.getId())
                        .set(SysEquipment::getSupplierId, null)
                        .set(SysEquipment::getSupplierName, null));
            }
        }
        syncRobotDevice(e, logistics);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(EquipmentStatusDTO dto) {
        SysEquipment e = requireEquipment(dto.getId());
        e.setStatus(dto.getStatus());
        updateById(e);
        syncRobotDevice(e, EquipmentCategoryEnum.isLogistics(e.getCategory()));
    }

    /**
     * 物流设备与接入台账（biz_iot_device）的绑定同步：在用=启用，其余状态=停用；类别改走则解绑停用。
     * 非物流设备不碰接入台账。
     */
    private void syncRobotDevice(SysEquipment e, boolean logistics) {
        if (!logistics) {
            iotRobotDeviceService.detachByEquipmentId(e.getId());
            return;
        }
        iotRobotDeviceService.syncRobot(e.getEquipmentCode(), e.getEquipmentName(), e.getDeptId(), e.getDeptName(),
                EquipmentStatusEnum.isInService(e.getStatus()) ? 1 : 0, e.getId());
    }

    public IPage<MaintainVO> maintainListPage(MaintainPageQueryDTO q) {
        requireEquipment(q.getEquipmentId());
        LambdaQueryWrapper<BizEquipmentMaintain> w = new LambdaQueryWrapper<BizEquipmentMaintain>()
                .eq(BizEquipmentMaintain::getEquipmentId, q.getEquipmentId())
                .eq(q.getMaintainType() != null, BizEquipmentMaintain::getMaintainType, q.getMaintainType())
                .orderByDesc(BizEquipmentMaintain::getMaintainDate)
                .orderByDesc(BizEquipmentMaintain::getId);
        return bizEquipmentMaintainMapper.selectPage(new Page<>(q.getPageNum(), q.getPageSize()), w)
                .convert(this::toMaintainVo);
    }

    // 计量

    @Transactional(rollbackFor = Exception.class)
    public MaintainVO maintainCreate(MaintainCreateDTO dto) {
        // 码值合法性已由 DTO 的 @AllowedValues 把关，这里只管跨字段业务规则
        if (dto.getNextMaintainDate() != null && dto.getNextMaintainDate().isBefore(dto.getMaintainDate())) {
            throw new BusinessException("下次维保日期不能早于本次维保日期");
        }
        SysEquipment e = requireEquipment(dto.getEquipmentId());

        BizEquipmentMaintain m = new BizEquipmentMaintain();
        m.setEquipmentId(e.getId());
        m.setEquipmentCode(e.getEquipmentCode());
        m.setEquipmentName(e.getEquipmentName());
        m.setMaintainType(dto.getMaintainType());
        m.setMaintainDate(dto.getMaintainDate());
        m.setNextMaintainDate(dto.getNextMaintainDate());
        m.setCost(dto.getCost());
        m.setFaultDesc(TextUtil.trim(dto.getFaultDesc()));
        m.setHandleResult(TextUtil.trim(dto.getHandleResult()));
        m.setMaintainResult(dto.getMaintainResult() == null
                ? TreatmentRecordStatusEnum.NORMAL.getCode() : dto.getMaintainResult());
        m.setHandlerName(TextUtil.hasText(dto.getHandlerName()) ? dto.getHandlerName().trim()
                : UserUtils.getCurrentUser().getRealName());
        m.setCreateBy(UserUtils.getCurrentUser().getRealName());
        bizEquipmentMaintainMapper.insert(m);

        // 回写档案最近维保日期（维保闭环的关键动作）；updateTime 由实体 @TableField 自动填充
        e.setLastMaintainDate(dto.getMaintainDate());
        e.setUpdateBy(UserUtils.getCurrentUser().getRealName());
        sysEquipmentMapper.updateById(e);
        return toMaintainVo(m);
    }

    @Transactional(rollbackFor = Exception.class)
    public void maintainDelete(Long id) {
        BizEquipmentMaintain m = bizEquipmentMaintainMapper.selectById(id);
        if (m == null || Objects.equals(m.getDelFlag(), 1)) {
            throw new BusinessException("维保记录不存在或已删除");
        }
        bizEquipmentMaintainMapper.deleteById(id);
        // 按剩余记录重算最近维保日期；无剩余记录时保留原值（不猜史实）
        BizEquipmentMaintain latest = bizEquipmentMaintainMapper.selectList(new LambdaQueryWrapper<BizEquipmentMaintain>()
                        .eq(BizEquipmentMaintain::getEquipmentId, m.getEquipmentId())
                        .orderByDesc(BizEquipmentMaintain::getMaintainDate)
                        .orderByDesc(BizEquipmentMaintain::getId)
                        .last("LIMIT 1"))
                .stream().findFirst().orElse(null);
        if (latest != null) {
            SysEquipment e = sysEquipmentMapper.selectById(m.getEquipmentId());
            if (e != null && !Objects.equals(e.getDelFlag(), 1)
                    && !Objects.equals(e.getLastMaintainDate(), latest.getMaintainDate())) {
                e.setLastMaintainDate(latest.getMaintainDate());
                e.setUpdateBy(UserUtils.getCurrentUser().getRealName());
                sysEquipmentMapper.updateById(e);
            }
        }
    }

    public IPage<MeteringVO> meteringListPage(MeteringPageQueryDTO q) {
        requireEquipment(q.getEquipmentId());
        LambdaQueryWrapper<BizEquipmentMetering> w = new LambdaQueryWrapper<BizEquipmentMetering>()
                .eq(BizEquipmentMetering::getEquipmentId, q.getEquipmentId())
                .eq(q.getMeteringType() != null, BizEquipmentMetering::getMeteringType, q.getMeteringType())
                .orderByDesc(BizEquipmentMetering::getMeteringDate)
                .orderByDesc(BizEquipmentMetering::getId);
        return bizEquipmentMeteringMapper.selectPage(new Page<>(q.getPageNum(), q.getPageSize()), w)
                .convert(this::toMeteringVo);
    }

    // 私有

    @Transactional(rollbackFor = Exception.class)
    public MeteringVO meteringCreate(MeteringCreateDTO dto) {
        if (dto.getValidUntil().isBefore(dto.getMeteringDate())) {
            throw new BusinessException("有效期至不能早于计量日期");
        }
        SysEquipment e = requireEquipment(dto.getEquipmentId());

        BizEquipmentMetering m = new BizEquipmentMetering();
        m.setEquipmentId(e.getId());
        m.setEquipmentCode(e.getEquipmentCode());
        m.setEquipmentName(e.getEquipmentName());
        m.setMeteringType(dto.getMeteringType());
        m.setMeteringDate(dto.getMeteringDate());
        m.setValidUntil(dto.getValidUntil());
        m.setMeteringResult(dto.getMeteringResult() == null
                ? QualifiedResultEnum.OK.getCode() : dto.getMeteringResult());
        m.setCertNo(TextUtil.trim(dto.getCertNo()));
        m.setAgency(TextUtil.trim(dto.getAgency()));
        m.setCreateBy(UserUtils.getCurrentUser().getRealName());
        bizEquipmentMeteringMapper.insert(m);
        return toMeteringVo(m);
    }

    @Transactional(rollbackFor = Exception.class)
    public void meteringDelete(Long id) {
        BizEquipmentMetering m = bizEquipmentMeteringMapper.selectById(id);
        if (m == null || Objects.equals(m.getDelFlag(), 1)) {
            throw new BusinessException("计量记录不存在或已删除");
        }
        bizEquipmentMeteringMapper.deleteById(id);
    }

    private SysEquipment requireEquipment(Long equipmentId) {
        SysEquipment e = sysEquipmentMapper.selectById(equipmentId);
        if (e == null || Objects.equals(e.getDelFlag(), 1)) {
            throw new BusinessException("设备档案不存在（id=" + equipmentId + "）");
        }
        return e;
    }

    /**
     * 设备 → 最近一次计量有效期至
     */
    private Map<Long, LocalDate> latestMeteringValidMap(List<Long> equipmentIds) {
        if (equipmentIds.isEmpty()) {
            return Map.of();
        }
        return bizEquipmentMeteringMapper.selectList(new LambdaQueryWrapper<BizEquipmentMetering>()
                        .in(BizEquipmentMetering::getEquipmentId, equipmentIds)
                        .orderByAsc(BizEquipmentMetering::getValidUntil))
                .stream()
                .collect(Collectors.toMap(BizEquipmentMetering::getEquipmentId,
                        BizEquipmentMetering::getValidUntil, (a, b) -> b.isAfter(a) ? b : a));
    }

    private EquipmentVO toVo(SysEquipment e, LocalDate meteringValidUntil) {
        EquipmentVO vo = new EquipmentVO();
        vo.setId(e.getId());
        vo.setEquipmentCode(e.getEquipmentCode());
        vo.setEquipmentName(e.getEquipmentName());
        vo.setCategory(e.getCategory());
        vo.setCategoryText(dictCacheService.getDicDataLabel(DictTypeConst.EQUIPMENT_CATEGORY, e.getCategory()));
        vo.setDeptId(e.getDeptId());
        vo.setDeptName(e.getDeptName());
        vo.setBrand(e.getBrand());
        vo.setModel(e.getModel());
        vo.setSerialNo(e.getSerialNo());
        vo.setSupplierId(e.getSupplierId());
        vo.setSupplierName(e.getSupplierName());
        vo.setPurchaseDate(e.getPurchaseDate());
        vo.setPurchasePrice(e.getPurchasePrice());
        vo.setStatus(e.getStatus());
        vo.setStatusText(dictCacheService.getDicDataLabel(DictTypeConst.EQUIPMENT_STATUS, e.getStatus()));
        vo.setRentable(e.getRentable());
        vo.setMaintainCycleDays(e.getMaintainCycleDays());
        vo.setLastMaintainDate(e.getLastMaintainDate());
        if (e.getLastMaintainDate() != null && e.getMaintainCycleDays() != null && e.getMaintainCycleDays() > 0) {
            vo.setNextMaintainDate(e.getLastMaintainDate().plusDays(e.getMaintainCycleDays()));
        }
        vo.setMeteringValidUntil(meteringValidUntil);
        vo.setMeteringExpired(meteringValidUntil != null && meteringValidUntil.isBefore(LocalDate.now()));
        vo.setRemark(e.getRemark());
        return vo;
    }

    private MaintainVO toMaintainVo(BizEquipmentMaintain m) {
        MaintainVO vo = new MaintainVO();
        vo.setId(m.getId());
        vo.setEquipmentId(m.getEquipmentId());
        vo.setEquipmentCode(m.getEquipmentCode());
        vo.setEquipmentName(m.getEquipmentName());
        vo.setMaintainType(m.getMaintainType());
        vo.setMaintainTypeText(MaintainTypeEnum.getLabel(m.getMaintainType()));
        vo.setMaintainDate(m.getMaintainDate());
        vo.setNextMaintainDate(m.getNextMaintainDate());
        vo.setCost(m.getCost());
        vo.setFaultDesc(m.getFaultDesc());
        vo.setHandleResult(m.getHandleResult());
        vo.setMaintainResult(m.getMaintainResult());
        vo.setMaintainResultText(TreatmentRecordStatusEnum.getLabel(m.getMaintainResult()));
        vo.setHandlerName(m.getHandlerName());
        vo.setCreateBy(m.getCreateBy());
        vo.setCreateTime(m.getCreateTime());
        return vo;
    }

    private MeteringVO toMeteringVo(BizEquipmentMetering m) {
        MeteringVO vo = new MeteringVO();
        vo.setId(m.getId());
        vo.setEquipmentId(m.getEquipmentId());
        vo.setEquipmentCode(m.getEquipmentCode());
        vo.setEquipmentName(m.getEquipmentName());
        vo.setMeteringType(m.getMeteringType());
        vo.setMeteringTypeText(MeteringTypeEnum.getLabel(m.getMeteringType()));
        vo.setMeteringDate(m.getMeteringDate());
        vo.setValidUntil(m.getValidUntil());
        vo.setExpired(m.getValidUntil() != null && m.getValidUntil().isBefore(LocalDate.now()));
        vo.setMeteringResult(m.getMeteringResult());
        vo.setMeteringResultText(QualifiedResultEnum.getLabel(m.getMeteringResult()));
        vo.setCertNo(m.getCertNo());
        vo.setAgency(m.getAgency());
        vo.setCreateBy(m.getCreateBy());
        vo.setCreateTime(m.getCreateTime());
        return vo;
    }
}