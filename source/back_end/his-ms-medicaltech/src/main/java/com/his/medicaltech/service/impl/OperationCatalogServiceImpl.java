package com.his.medicaltech.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.enums.EnableStatusEnum;
import com.his.common.enums.TechAuthCategoryEnum;
import com.his.common.enums.TechAuthStatusEnum;
import com.his.common.enums.TechLevelEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.medicaltech.dto.OperationCatalogPageQueryDTO;
import com.his.medicaltech.dto.OperationCatalogUpsertDTO;
import com.his.medicaltech.entity.SysEmployeeTechAuth;
import com.his.medicaltech.entity.SysOperationCatalog;
import com.his.medicaltech.mapper.SysEmployeeTechAuthMapper;
import com.his.medicaltech.mapper.SysOperationCatalogMapper;
import com.his.medicaltech.service.OperationCatalogService;
import com.his.medicaltech.vo.OperationCatalogVO;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.DeptBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 手术分级管理目录实现：术式级别的唯一口径来源。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OperationCatalogServiceImpl extends ServiceImpl<SysOperationCatalogMapper, SysOperationCatalog>
        implements OperationCatalogService {

    private static final int NAME_MAX = 128;
    private static final int SCOPE_MAX = 500;

    private final SysOperationCatalogMapper sysOperationCatalogMapper;
    private final SysEmployeeTechAuthMapper sysEmployeeTechAuthMapper;
    private final SystemFacadeService systemFacadeService;

    @Override
    public PageResult<OperationCatalogVO> listPage(OperationCatalogPageQueryDTO query) {
        LambdaQueryWrapper<SysOperationCatalog> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(TextUtil.hasText(query.getItemCode()), SysOperationCatalog::getItemCode,
                        TextUtil.trimToNull(query.getItemCode()))
                .like(TextUtil.hasText(query.getItemName()), SysOperationCatalog::getItemName,
                        TextUtil.trimToNull(query.getItemName()))
                .eq(query.getOperationLevel() != null, SysOperationCatalog::getOperationLevel, query.getOperationLevel())
                .eq(query.getDeptId() != null, SysOperationCatalog::getDeptId, query.getDeptId())
                .eq(query.getIsLimitedTech() != null, SysOperationCatalog::getIsLimitedTech, query.getIsLimitedTech())
                .eq(query.getStatus() != null, SysOperationCatalog::getStatus, query.getStatus())
                // 级别从高到低：医务科日常先看三四级（逐项授权、备案公示都压在这两档）
                .orderByDesc(SysOperationCatalog::getOperationLevel)
                .orderByAsc(SysOperationCatalog::getItemCode);

        Page<SysOperationCatalog> page = sysOperationCatalogMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        List<OperationCatalogVO> records = page.getRecords().stream().map(this::toVO).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public List<OperationCatalogVO> selectList(Integer authCategory, Integer maxLevel, Long deptId, Boolean includeStopped) {
        // 只有手术类别才有「术式明细」这件事：麻醉按级别、介入按目录另管，这里直接给空
        if (authCategory != null && !Objects.equals(TechAuthCategoryEnum.SURGERY.getCode(), authCategory)) {
            return List.of();
        }
        LambdaQueryWrapper<SysOperationCatalog> wrapper = new LambdaQueryWrapper<>();
        wrapper.le(maxLevel != null, SysOperationCatalog::getOperationLevel, maxLevel)
                .eq(!Boolean.TRUE.equals(includeStopped), SysOperationCatalog::getStatus, 1)
                .orderByAsc(SysOperationCatalog::getOperationLevel)
                .orderByAsc(SysOperationCatalog::getItemCode);
        List<SysOperationCatalog> rows = sysOperationCatalogMapper.selectList(wrapper);
        List<OperationCatalogVO> list = new ArrayList<>();
        for (SysOperationCatalog row : rows) {
            if (deptId != null && !scopeCovers(row.getDeptScope(), deptId)) {
                continue;
            }
            list.add(toVO(row));
        }
        return list;
    }

    @Override
    public OperationCatalogVO getById(Long id) {
        return toVO(mustGet(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void upsert(OperationCatalogUpsertDTO dto) {
        String code = TextUtil.trimToNull(dto.getItemCode());
        if (code == null) {
            throw new BusinessException("术式编码不能为空");
        }
        boolean create = dto.getId() == null;
        SysOperationCatalog entity = create ? new SysOperationCatalog() : mustGet(dto.getId());
        SysOperationCatalog sameCode = findByCode(code);
        if (sameCode != null && !Objects.equals(sameCode.getId(), entity.getId())) {
            throw new BusinessException("术式编码 " + code + " 已被「" + sameCode.getItemName()
                    + "」占用，同一编码在目录里只能有一条（授权明细与手术申请单都按编码对齐）");
        }
        if (!create && !Objects.equals(entity.getItemCode(), code)) {
            throw new BusinessException("术式编码是授权明细与历史申请单的对齐键，建好后不允许修改；"
                    + "确需换码请停用旧码后新建一条");
        }

        Integer newLevel = dto.getOperationLevel();
        Integer oldLevel = entity.getOperationLevel();
        if (!create && oldLevel != null && newLevel != null && newLevel > oldLevel) {
            assertNoUnderLevelAuth(entity.getId(), code, newLevel);
        }

        String deptScope = normalizeScope(dto.getDeptScope());
        DeptBriefVO dept = dto.getDeptId() == null ? null : systemFacadeService.findDepartment(dto.getDeptId());
        entity.setItemCode(code);
        entity.setItemName(TextUtil.trimToNull(dto.getItemName()));
        entity.setOperationLevel(newLevel);
        entity.setDeptId(dto.getDeptId());
        entity.setDeptName(dept == null ? null : dept.getDeptName());
        entity.setDeptScope(deptScope);
        entity.setIsLimitedTech(dto.getIsLimitedTech() == null ? 0 : dto.getIsLimitedTech());
        entity.setFilingStatus(dto.getFilingStatus() == null ? 0 : dto.getFilingStatus());
        entity.setPublishStatus(dto.getPublishStatus() == null ? 0 : dto.getPublishStatus());
        entity.setAdjustRound(TextUtil.cutToNull(dto.getAdjustRound(), 16));
        entity.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        entity.setRemark(TextUtil.cutToNull(dto.getRemark(), SCOPE_MAX));
        if (create) {
            sysOperationCatalogMapper.insert(entity);
        } else {
            sysOperationCatalogMapper.updateById(entity);
        }
        log.info("{}手术分级目录 code={} {} 级别={} 可开展科室=[{}]",
                create ? "新增" : "修改", code, entity.getItemName(),
                TechLevelEnum.getLabelOrUnknown(newLevel), TextUtil.hasText(deptScope) ? deptScope : "全院");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, Integer status) {
        SysOperationCatalog entity = mustGet(id);
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException("状态只能是 1-启用 / 0-停用");
        }
        sysOperationCatalogMapper.update(null, new LambdaUpdateWrapper<SysOperationCatalog>()
                .eq(SysOperationCatalog::getId, entity.getId())
                .set(SysOperationCatalog::getStatus, status));
        log.info("手术分级目录{} code={} {}", status == 1 ? "启用" : "停用", entity.getItemCode(), entity.getItemName());
    }

    @Override
    public List<String> codesForDept(Long deptId, Integer maxLevel) {
        return selectList(TechAuthCategoryEnum.SURGERY.getCode(), maxLevel, deptId, false).stream()
                .map(OperationCatalogVO::getItemCode)
                .toList();
    }

    @Override
    public Integer levelOf(String itemCode) {
        SysOperationCatalog row = findEnabledByCode(itemCode);
        return row == null ? null : row.getOperationLevel();
    }

    @Override
    public String nameOf(String itemCode) {
        SysOperationCatalog row = findEnabledByCode(itemCode);
        return row == null ? null : row.getItemName();
    }

    @Override
    public boolean deptAllowed(String itemCode, Long deptId) {
        SysOperationCatalog row = findEnabledByCode(itemCode);
        return row != null && scopeCovers(row.getDeptScope(), deptId);
    }

    @Override
    public String packTemplateIdsOf(String itemCode) {
        SysOperationCatalog row = findEnabledByCode(itemCode);
        return row == null ? null : row.getPackTemplateIds();
    }

    @Override
    public String packTemplateIdsByName(String itemName) {
        String name = TextUtil.trimToNull(itemName);
        if (name == null) {
            return null;
        }
        SysOperationCatalog row = getBaseMapper().selectOne(new LambdaQueryWrapper<SysOperationCatalog>()
                .eq(SysOperationCatalog::getItemName, name)
                .eq(SysOperationCatalog::getStatus, EnableStatusEnum.ENABLED.getCode())
                .last("LIMIT 1"));
        return row == null ? null : row.getPackTemplateIds();
    }

    private SysOperationCatalog findEnabledByCode(String itemCode) {
        String code = TextUtil.trimToNull(itemCode);
        if (code == null) {
            return null;
        }
        LambdaQueryWrapper<SysOperationCatalog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysOperationCatalog::getItemCode, code)
                .eq(SysOperationCatalog::getStatus, 1)
                .last("LIMIT 1");
        return sysOperationCatalogMapper.selectOne(wrapper);
    }

    /**
     * 把术式改到更高级别前，先确认没有「级别不够却已经授了这台」的生效授权。     * <p>不拦的话，改完级别那一刻这些授权就变成越权在做，而台账上看不出问题。
     */
    private void assertNoUnderLevelAuth(Long catalogId, String code, Integer newLevel) {
        LambdaQueryWrapper<SysEmployeeTechAuth> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysEmployeeTechAuth::getAuthCategory, TechAuthCategoryEnum.SURGERY.getCode())
                .eq(SysEmployeeTechAuth::getAuthStatus, TechAuthStatusEnum.GRANTED.getCode())
                .lt(SysEmployeeTechAuth::getTechLevel, newLevel)
                .like(SysEmployeeTechAuth::getItemScope, code);
        List<SysEmployeeTechAuth> rows = sysEmployeeTechAuthMapper.selectList(wrapper);
        List<String> hit = rows.stream()
                .filter(r -> scopeCovers(r.getItemScope(), code))
                .map(r -> r.getEmployeeName() + "（" + TechLevelEnum.getLabelOrUnknown(r.getTechLevel()) + "）")
                .distinct()
                .toList();
        if (!hit.isEmpty()) {
            throw new BusinessException("「" + code + "」提到" + TechLevelEnum.getLabel(newLevel)
                    + "后，这些已生效授权就不够级别了：" + String.join("、", hit)
                    + "。请先在技术授权里收回或调整这些明细，再改级别（目录级别一动，授权就得跟着动）");
        }
    }

    private String normalizeScope(String raw) {
        String text = TextUtil.trimToNull(raw);
        if (text == null) {
            return null;
        }
        Set<String> ids = new LinkedHashSet<>();
        for (String part : text.split(",")) {
            String id = part.trim();
            if (id.isEmpty()) {
                continue;
            }
            if (!id.chars().allMatch(Character::isDigit)) {
                throw new BusinessException("可开展科室列表只能是科室ID，逗号分隔；「" + id + "」不是科室ID");
            }
            ids.add(id);
        }
        String joined = String.join(",", ids);
        if (joined.length() > SCOPE_MAX) {
            throw new BusinessException("可开展科室列表过长（" + joined.length() + " 字符），请拆成多条目录");
        }
        return ids.isEmpty() ? null : joined;
    }

    private SysOperationCatalog findByCode(String code) {
        LambdaQueryWrapper<SysOperationCatalog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysOperationCatalog::getItemCode, code).last("LIMIT 1");
        return sysOperationCatalogMapper.selectOne(wrapper);
    }

    private SysOperationCatalog mustGet(Long id) {
        if (id == null) {
            throw new BusinessException("目录ID不能为空");
        }
        SysOperationCatalog entity = sysOperationCatalogMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException("目录记录不存在或已删除");
        }
        return entity;
    }

    /**
     * 科室是否在「可开展科室」范围内：空=全院通用
     */
    static boolean scopeCovers(String scope, Long deptId) {
        return scopeCovers(scope, deptId == null ? null : String.valueOf(deptId));
    }

    static boolean scopeCovers(String scope, String token) {
        if (!TextUtil.hasText(scope)) {
            return true;
        }
        if (!TextUtil.hasText(token)) {
            return false;
        }
        String value = token.trim();
        return Arrays.stream(scope.split(","))
                .map(String::trim)
                .anyMatch(s -> s.equalsIgnoreCase(value));
    }

    private OperationCatalogVO toVO(SysOperationCatalog entity) {
        OperationCatalogVO vo = new OperationCatalogVO();
        vo.setId(entity.getId());
        vo.setItemCode(entity.getItemCode());
        vo.setItemName(entity.getItemName());
        vo.setOperationLevel(entity.getOperationLevel());
        vo.setOperationLevelText(TechLevelEnum.getLabelOrUnknown(entity.getOperationLevel()) + "手术");
        vo.setDeptId(entity.getDeptId());
        vo.setDeptName(entity.getDeptName());
        vo.setDeptScope(entity.getDeptScope());
        vo.setDeptScopeText(deptScopeText(entity.getDeptScope()));
        vo.setIsLimitedTech(entity.getIsLimitedTech());
        vo.setFilingStatus(entity.getFilingStatus());
        vo.setFilingStatusText(flagText(entity.getFilingStatus(), "已备案", "未备案"));
        vo.setPublishStatus(entity.getPublishStatus());
        vo.setPublishStatusText(flagText(entity.getPublishStatus(), "已公示", "未公示"));
        vo.setAdjustRound(entity.getAdjustRound());
        vo.setStatus(entity.getStatus());
        vo.setStatusText(flagText(entity.getStatus(), "启用", "停用"));
        // 未公示的术式不得授给医师：公示是授权的前置条件
        vo.setAuthorizable(Objects.equals(1, entity.getStatus()) && Objects.equals(1, entity.getPublishStatus()));
        vo.setRemark(entity.getRemark());
        vo.setCreateBy(entity.getCreateBy());
        vo.setCreateTime(entity.getCreateTime());
        vo.setUpdateBy(entity.getUpdateBy());
        vo.setUpdateTime(entity.getUpdateTime());
        return vo;
    }

    private String deptScopeText(String scope) {
        if (!TextUtil.hasText(scope)) {
            return "全院通用";
        }
        List<String> names = new ArrayList<>();
        for (String part : scope.split(",")) {
            String id = part.trim();
            if (id.isEmpty()) {
                continue;
            }
            Long deptId = parseLong(id);
            DeptBriefVO dept = deptId == null ? null : systemFacadeService.findDepartment(deptId);
            names.add(dept == null ? id : dept.getDeptName());
        }
        return String.join("、", names);
    }

    private Long parseLong(String text) {
        try {
            return Long.valueOf(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String flagText(Integer value, String yes, String no) {
        return Objects.equals(1, value) ? yes : no;
    }
}
