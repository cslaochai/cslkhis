package com.his.charge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.charge.dto.DrgRateUpsertDTO;
import com.his.charge.dto.DrgWeightPageQueryDTO;
import com.his.charge.dto.DrgWeightUpsertDTO;
import com.his.charge.entity.SysDrgGroup;
import com.his.charge.mapper.SysDrgGroupMapper;
import com.his.charge.service.DrgWeightService;
import com.his.charge.support.DrgSchemeCache;
import com.his.charge.vo.DrgCoverageVO;
import com.his.charge.vo.DrgRateVO;
import com.his.charge.vo.DrgWeightVO;
import com.his.common.base.PageResult;
import com.his.common.constant.SystemConfigKeyConst;
import com.his.common.entity.CurrentUser;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.spi.service.SystemConfigFacadeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * DRG 权重与费率维护服务实现。
 *
 * <p>口径：
 * <ul>
 *   <li>权重（RW）由国家/省医保局 DRG 分组方案下发，院内医保办（医保结算员）按统筹区落地到 biz_drg_group.weight；</li>
 *   <li>费率（元/权重）由统筹区医保局发布，存系统参数 drg.rate；</li>
 *   <li>病组支付标准 = 权重 × 费率。结算时按 权重 × 当期费率 现算，pay_standard 只是同一口径的回写快照，
 *       改权重或改费率都即时重算，避免页面显示与结算结果两张皮。</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class DrgWeightServiceImpl extends ServiceImpl<SysDrgGroupMapper, SysDrgGroup> implements DrgWeightService {

    private final DrgSchemeCache drgSchemeCache;
    private final SystemConfigFacadeService sysConfigService;

    @Override
    public PageResult<DrgWeightVO> listPage(DrgWeightPageQueryDTO queryDTO) {
        String version = TextUtil.hasText(queryDTO.getVersion())
                ? queryDTO.getVersion().trim() : drgSchemeCache.getDefaultVersion();
        if (!TextUtil.hasText(version)) {
            return PageResult.of(0L, queryDTO.getPageNum(), queryDTO.getPageSize(), 0L, List.of());
        }
        LambdaQueryWrapper<SysDrgGroup> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDrgGroup::getVersion, version)
                .eq(queryDTO.getRowKind() != null, SysDrgGroup::getRowKind, queryDTO.getRowKind());
        String kw = TextUtil.trimToNull(queryDTO.getKeyword());
        if (kw != null) {
            wrapper.and(w -> w.like(SysDrgGroup::getDrgCode, kw)
                    .or().like(SysDrgGroup::getDrgName, kw)
                    .or().like(SysDrgGroup::getAdrgCode, kw)
                    .or().like(SysDrgGroup::getMdcCode, kw));
        }
        wrapper.orderByAsc(SysDrgGroup::getAdrgCode)
                .orderByAsc(SysDrgGroup::getSortNo)
                .orderByAsc(SysDrgGroup::getDrgCode);

        Page<SysDrgGroup> paged = page(new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize()), wrapper);
        List<DrgWeightVO> records = paged.getRecords().stream().map(this::toVO).toList();
        return PageResult.of(paged.getTotal(), paged.getCurrent(), paged.getSize(), paged.getPages(), records);
    }

    @Override
    public DrgRateVO getRate() {
        String raw = sysConfigService.getConfigValue(SystemConfigKeyConst.DRG_RATE, null);
        DrgRateVO vo = new DrgRateVO();
        vo.setRate(raw == null ? "" : raw.trim());
        vo.setConfigured(parsePositiveRate(raw) != null);
        return vo;
    }

    @Override
    public DrgCoverageVO coverage(String version) {
        DrgCoverageVO vo = new DrgCoverageVO();
        String v = TextUtil.hasText(version) ? version.trim() : drgSchemeCache.getDefaultVersion();
        vo.setVersion(v);
        vo.setTotalGroups(0L);
        vo.setWeightedGroups(0L);
        vo.setMissingWeight(0L);
        String raw = sysConfigService.getConfigValue(SystemConfigKeyConst.DRG_RATE, null);
        vo.setRate(raw == null ? "" : raw.trim());
        vo.setRateConfigured(parsePositiveRate(raw) != null);
        // 未配置版本时不兜底查某个版本：返回 0/0，页面按「版本未配置」提示
        if (!TextUtil.hasText(v)) {
            return vo;
        }
        DrgCoverageVO counted = baseMapper.coverageOf(v);
        if (counted != null) {
            long total = counted.getTotalGroups() == null ? 0L : counted.getTotalGroups();
            long weighted = counted.getWeightedGroups() == null ? 0L : counted.getWeightedGroups();
            vo.setTotalGroups(total);
            vo.setWeightedGroups(weighted);
            vo.setMissingWeight(total - weighted);
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateWeight(DrgWeightUpsertDTO dto) {
        SysDrgGroup group = getById(dto.getId());
        if (group == null) {
            throw new BusinessException("DRG 组不存在或已删除");
        }
        if (group.getRowKind() != null && group.getRowKind() != 0) {
            throw new BusinessException("QY 歧义组 / 未入组占位行不维护权重");
        }
        if (group.getStatus() == null || group.getStatus() != 1) {
            throw new BusinessException("该 DRG 组已停用，不能维护权重");
        }
        BigDecimal rate = parsePositiveRate(sysConfigService.getConfigValue(SystemConfigKeyConst.DRG_RATE, null));
        BigDecimal weight = dto.getWeight().setScale(4, RoundingMode.HALF_UP);
        group.setWeight(weight);
        group.setPayStandard(rate == null ? null : weight.multiply(rate).setScale(2, RoundingMode.HALF_UP));
        updateById(group);
        drgSchemeCache.evict(group.getVersion());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRate(DrgRateUpsertDTO dto) {
        BigDecimal rate = dto.getRate().stripTrailingZeros();
        sysConfigService.setConfigValue(SystemConfigKeyConst.DRG_RATE, "DRG 结算费率（元/权重）", rate.toPlainString());
        CurrentUser user = UserUtils.getCurrentUser();
        String operator = user == null || !TextUtil.hasText(user.getRealName()) ? "system" : user.getRealName();
        Long operatorId = user == null || user.getUserId() == null ? 0L : user.getUserId();
        baseMapper.refreshPayStandard(rate, operator, operatorId);
        drgSchemeCache.evict(null);
    }

    private static BigDecimal parsePositiveRate(String raw) {
        if (!TextUtil.hasText(raw)) {
            return null;
        }
        try {
            BigDecimal v = new BigDecimal(raw.trim());
            return v.compareTo(BigDecimal.ZERO) > 0 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private DrgWeightVO toVO(SysDrgGroup g) {
        DrgWeightVO vo = new DrgWeightVO();
        vo.setId(g.getId());
        vo.setDrgCode(g.getDrgCode());
        vo.setDrgName(g.getDrgName());
        vo.setMdcCode(g.getMdcCode());
        vo.setAdrgCode(g.getAdrgCode());
        vo.setRowKind(g.getRowKind());
        vo.setWeight(g.getWeight());
        vo.setPayStandard(g.getPayStandard());
        vo.setSource(g.getSource());
        vo.setVersion(g.getVersion());
        vo.setStatus(g.getStatus());
        vo.setUpdateBy(g.getUpdateBy());
        vo.setUpdateTime(g.getUpdateTime());
        return vo;
    }
}