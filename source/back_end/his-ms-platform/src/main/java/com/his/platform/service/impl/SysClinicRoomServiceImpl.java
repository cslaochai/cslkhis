package com.his.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.util.TextUtil;
import com.his.platform.dto.ClinicRoomQueryDTO;
import com.his.platform.dto.ClinicRoomUpsertDTO;
import com.his.platform.entity.SysClinicRoom;
import com.his.platform.mapper.SysClinicRoomMapper;
import com.his.platform.service.SysClinicRoomService;
import com.his.platform.vo.ClinicRoomVO;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class SysClinicRoomServiceImpl extends ServiceImpl<SysClinicRoomMapper, SysClinicRoom> implements SysClinicRoomService {

    @Override
    public PageResult<ClinicRoomVO> listPage(ClinicRoomQueryDTO queryDTO) {
        Page<SysClinicRoom> page = baseMapper.selectPage(new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize()),
                buildWrapper(queryDTO));
        List<ClinicRoomVO> voList = page.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), voList);
    }

    @Override
    public List<ClinicRoomVO> listAll(ClinicRoomQueryDTO queryDTO) {
        return baseMapper.selectList(buildWrapper(queryDTO)).stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    public ClinicRoomVO getInfo(Long roomId) {
        return toVO(baseMapper.selectById(roomId));
    }

    @Override
    public String upsert(ClinicRoomUpsertDTO upsertDTO) {
        SysClinicRoom room = new SysClinicRoom();
        BeanUtils.copyProperties(upsertDTO, room);
        if (room.getId() == null) {
            baseMapper.insert(room);
            return "新增成功";
        }
        baseMapper.updateById(room);
        return "修改成功";
    }

    @Override
    public void delete(Long roomId) {
        baseMapper.deleteById(roomId);
    }

    private LambdaQueryWrapper<SysClinicRoom> buildWrapper(ClinicRoomQueryDTO queryDTO) {
        LambdaQueryWrapper<SysClinicRoom> wrapper = new LambdaQueryWrapper<>();
        // 编号是科室内部顺序号（A01、A02…），单按 code 排会把各科室的 A01 混在一起；
        // 先按所属科室再按编号，列表读起来才是「一个科室连着几间」
        wrapper.like(TextUtil.hasText(queryDTO.getName()), SysClinicRoom::getName, queryDTO.getName())
                .eq(queryDTO.getDeptId() != null, SysClinicRoom::getDeptId, queryDTO.getDeptId())
                .eq(queryDTO.getStatus() != null, SysClinicRoom::getStatus, queryDTO.getStatus())
                .orderByAsc(SysClinicRoom::getDeptId)
                .orderByAsc(SysClinicRoom::getCode);
        return wrapper;
    }

    private ClinicRoomVO toVO(SysClinicRoom room) {
        if (room == null) {
            return null;
        }
        ClinicRoomVO vo = new ClinicRoomVO();
        BeanUtils.copyProperties(room, vo);
        return vo;
    }
}
