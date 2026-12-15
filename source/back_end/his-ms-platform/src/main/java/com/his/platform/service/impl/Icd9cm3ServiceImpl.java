package com.his.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.enums.EnableStatusEnum;
import com.his.common.enums.IcdCodeStdEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.platform.dto.Icd9cm3PageQueryDTO;
import com.his.platform.dto.Icd9cm3UpsertDTO;
import com.his.platform.entity.SysIcd9cm3;
import com.his.platform.mapper.SysIcd9cm3Mapper;
import com.his.platform.service.Icd9cm3Service;
import com.his.platform.vo.Icd9cm3ListVO;
import com.his.platform.vo.SysIcd9cm3SelectListVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class Icd9cm3ServiceImpl extends ServiceImpl<SysIcd9cm3Mapper, SysIcd9cm3> implements Icd9cm3Service {

    /** 精确/前缀命中池上限：先把「以关键词开头」的捞进来，避免宽池截断挤掉正确编码。 */
    private static final int PREFIX_POOL_LIMIT = 100;

    /** 包含命中池上限：兜住关键词不在名称开头的情况，同时防单字输入全表拉取。 */
    private static final int CONTAINS_POOL_LIMIT = 200;

    @Override
    public List<SysIcd9cm3SelectListVO> selectOptions(String keyword, int limit) {
        int size = limit <= 0 ? 50 : limit;
        if (!TextUtil.hasText(keyword)) {
            return toVoList(list(new LambdaQueryWrapper<SysIcd9cm3>()
                    .eq(SysIcd9cm3::getStatus, EnableStatusEnum.ENABLED.getCode())
                    .orderByAsc(SysIcd9cm3::getSortOrder)
                    .last("LIMIT " + size)));
        }

        String kw = keyword.trim();
        Map<String, SysIcd9cm3> pool = new LinkedHashMap<>();
        for (SysIcd9cm3 row : list(new LambdaQueryWrapper<SysIcd9cm3>()
                .eq(SysIcd9cm3::getStatus, EnableStatusEnum.ENABLED.getCode())
                .and(w -> w.likeRight(SysIcd9cm3::getOpCode, kw)
                        .or().likeRight(SysIcd9cm3::getOpName, kw))
                .orderByAsc(SysIcd9cm3::getSortOrder)
                .last("LIMIT " + PREFIX_POOL_LIMIT))) {
            pool.put(row.getOpCode(), row);
        }
        if (pool.size() < size) {
            for (SysIcd9cm3 row : list(new LambdaQueryWrapper<SysIcd9cm3>()
                    .eq(SysIcd9cm3::getStatus, EnableStatusEnum.ENABLED.getCode())
                    .and(w -> w.like(SysIcd9cm3::getOpCode, kw)
                            .or().like(SysIcd9cm3::getOpName, kw))
                    .orderByAsc(SysIcd9cm3::getSortOrder)
                    .last("LIMIT " + CONTAINS_POOL_LIMIT))) {
                pool.putIfAbsent(row.getOpCode(), row);
            }
        }

        List<SysIcd9cm3> rows = new ArrayList<>(pool.values());
        return toVoList(rows.size() > size ? rows.subList(0, size) : rows);
    }

    @Override
    public IPage<Icd9cm3ListVO> listPage(Icd9cm3PageQueryDTO query) {
        String keyword = TextUtil.hasText(query.getKeyword()) ? query.getKeyword().trim() : null;
        LambdaQueryWrapper<SysIcd9cm3> wrapper = new LambdaQueryWrapper<SysIcd9cm3>()
                .eq(query.getStatus() != null, SysIcd9cm3::getStatus, query.getStatus())
                .eq(query.getCodeStd() != null, SysIcd9cm3::getCodeStd, query.getCodeStd())
                .and(keyword != null, w -> w.like(SysIcd9cm3::getOpCode, keyword)
                        .or().like(SysIcd9cm3::getOpName, keyword))
                // 分页必须补唯一二级键：同一 sort_order 的行翻页时会在两页重复出现
                .orderByAsc(SysIcd9cm3::getSortOrder)
                .orderByAsc(SysIcd9cm3::getOpCode);
        return page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper).convert(this::toListVo);
    }

    @Override
    public Long upsert(Icd9cm3UpsertDTO dto) {
        String opCode = dto.getOpCode().trim();
        String opName = dto.getOpName().trim();
        assertCodeNotDuplicated(opCode, dto.getId());

        SysIcd9cm3 entity;
        if (dto.getId() == null) {
            entity = new SysIcd9cm3();
            entity.setOpCode(opCode);
            entity.setCodeStd(dto.getCodeStd() == null ? IcdCodeStdEnum.LEGACY.getCode() : dto.getCodeStd());
            entity.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
            entity.setStatus(dto.getStatus() == null ? EnableStatusEnum.ENABLED.getCode() : dto.getStatus());
        } else {
            entity = getById(dto.getId());
            if (entity == null) {
                throw new BusinessException("手术操作编码不存在");
            }
            entity.setOpCode(opCode);
            if (dto.getCodeStd() != null) {
                entity.setCodeStd(dto.getCodeStd());
            }
            if (dto.getSortOrder() != null) {
                entity.setSortOrder(dto.getSortOrder());
            }
            if (dto.getStatus() != null) {
                entity.setStatus(dto.getStatus());
            }
        }
        entity.setOpName(opName);
        entity.setOpCategory(dto.getOpCategory());
        entity.setRemark(trimRemark(dto.getRemark()));
        saveOrUpdate(entity);
        return entity.getId();
    }

    @Override
    public void deleteById(Long id) {
        SysIcd9cm3 entity = getById(id);
        if (entity == null) {
            throw new BusinessException("手术操作编码不存在");
        }
        // 唯一键 uk_op_code 不含 del_flag，软删会一直占码，只能物理删
        baseMapper.purgeById(id);
    }

    /**
     * 编码是手术申请单的锚点，重复码会让「按码回查术式」出现两条不同名称
     */
    private void assertCodeNotDuplicated(String opCode, Long excludeId) {
        Long hits = baseMapper.selectCount(new LambdaQueryWrapper<SysIcd9cm3>()
                .eq(SysIcd9cm3::getOpCode, opCode)
                .ne(excludeId != null, SysIcd9cm3::getId, excludeId));
        if (hits != null && hits > 0) {
            throw new BusinessException("手术操作编码已存在，请换一个编码");
        }
    }

    private String trimRemark(String remark) {
        if (remark == null) {
            return null;
        }
        String trimmed = remark.trim();
        return trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed;
    }

    private Icd9cm3ListVO toListVo(SysIcd9cm3 row) {
        Icd9cm3ListVO vo = new Icd9cm3ListVO();
        vo.setId(row.getId());
        vo.setOpCode(row.getOpCode());
        vo.setOpName(row.getOpName());
        vo.setOpCategory(row.getOpCategory());
        vo.setCodeStd(row.getCodeStd());
        vo.setCodeStdText(IcdCodeStdEnum.getLabel(row.getCodeStd()));
        vo.setSortOrder(row.getSortOrder());
        vo.setStatus(row.getStatus());
        vo.setStatusText(EnableStatusEnum.getLabel(row.getStatus()));
        vo.setRemark(row.getRemark());
        vo.setUpdateTime(row.getUpdateTime());
        return vo;
    }

    private List<SysIcd9cm3SelectListVO> toVoList(List<SysIcd9cm3> rows) {
        List<SysIcd9cm3SelectListVO> result = new ArrayList<>(rows.size());
        for (SysIcd9cm3 row : rows) {
            SysIcd9cm3SelectListVO vo = new SysIcd9cm3SelectListVO();
            vo.setOpCode(row.getOpCode());
            vo.setOpName(row.getOpName());
            vo.setCodeStd(row.getCodeStd());
            result.add(vo);
        }
        return result;
    }
}
