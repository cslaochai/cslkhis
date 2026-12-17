package com.his.pharmacy.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.util.TextUtil;
import com.his.pharmacy.dto.SysDrugPageQueryDTO;
import com.his.pharmacy.dto.SysDrugSelectDTO;
import com.his.pharmacy.dto.SysDrugUpsertDTO;
import com.his.pharmacy.entity.SysDrug;
import com.his.pharmacy.mapper.SysDrugMapper;
import com.his.pharmacy.service.SysDrugService;
import com.his.pharmacy.vo.SysDrugSelectListVO;
import com.his.pharmacy.vo.SysDrugVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SysDrugServiceImpl extends ServiceImpl<SysDrugMapper, SysDrug> implements SysDrugService {

    private final SysDrugMapper sysDrugMapper;

    @Override
    public PageResult<SysDrugVO> listPage(SysDrugPageQueryDTO queryDTO) {
        LambdaQueryWrapper<SysDrug> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(TextUtil.hasText(queryDTO.getDrugName()), SysDrug::getDrugName, queryDTO.getDrugName())
                .eq(queryDTO.getDrugType() != null, SysDrug::getDrugType, queryDTO.getDrugType())
                .eq(queryDTO.getSpecialFlag() != null, SysDrug::getSpecialFlag, queryDTO.getSpecialFlag())
                .orderByAsc(SysDrug::getDrugCode);

        Page<SysDrug> page = sysDrugMapper.selectPage(new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize()), wrapper);
        List<SysDrugVO> voList = page.getRecords().stream().map(d -> {
            SysDrugVO vo = new SysDrugVO();
            BeanUtils.copyProperties(d, vo);
            return vo;
        }).collect(Collectors.toList());
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), voList);
    }

    @Override
    public List<SysDrugSelectListVO> selectList(SysDrugSelectDTO queryDTO) {
        LambdaQueryWrapper<SysDrug> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(queryDTO.getDrugType() != null, SysDrug::getDrugType, queryDTO.getDrugType())
                .eq(SysDrug::getStatus, 1)
                .orderByAsc(SysDrug::getDrugCode);
        return sysDrugMapper.selectList(wrapper).stream().map(d -> {
            SysDrugSelectListVO vo = new SysDrugSelectListVO();
            BeanUtils.copyProperties(d, vo);
            return vo;
        }).collect(Collectors.toList());
    }

    @Override
    public SysDrugVO getInfo(Long drugId) {
        SysDrug drug = sysDrugMapper.selectById(drugId);
        if (drug == null) {
            throw new com.his.common.exception.BusinessException(400, "药品不存在或已删除");
        }
        SysDrugVO vo = new SysDrugVO();
        BeanUtils.copyProperties(drug, vo);
        return vo;
    }

    @Override
    public void upsert(SysDrugUpsertDTO upsertDTO) {
        // 药品编码唯一：先查后报，避免撞 uk_drug_code 兜成 500
        LambdaQueryWrapper<SysDrug> dup = new LambdaQueryWrapper<>();
        dup.eq(SysDrug::getDrugCode, upsertDTO.getDrugCode().trim())
                .ne(upsertDTO.getId() != null, SysDrug::getId, upsertDTO.getId());
        if (sysDrugMapper.selectCount(dup) > 0) {
            throw new com.his.common.exception.BusinessException(400, "药品编码已存在：" + upsertDTO.getDrugCode().trim());
        }
        SysDrug drug = new SysDrug();
        BeanUtils.copyProperties(upsertDTO, drug);
        drug.setDrugCode(upsertDTO.getDrugCode().trim());
        drug.setDrugName(upsertDTO.getDrugName().trim());
        if (drug.getStatus() == null) {
            drug.setStatus(1);
        }
        if (upsertDTO.getId() == null) {
            sysDrugMapper.insert(drug);
        } else {
            sysDrugMapper.updateById(drug);
        }
    }

    @Override
    public void delete(Long drugId) {
        sysDrugMapper.deleteById(drugId);
    }
}
