package com.his.charge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.charge.dto.PriceHistoryPageQueryDTO;
import com.his.charge.dto.PricePageQueryDTO;
import com.his.charge.entity.SysPriceChangeHistory;
import com.his.charge.mapper.PriceMapper;
import com.his.charge.mapper.SysPriceChangeHistoryMapper;
import com.his.charge.service.PriceService;
import com.his.charge.vo.PriceChangeHistoryVO;
import com.his.charge.vo.PriceItemVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 价格管理服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PriceServiceImpl extends ServiceImpl<SysPriceChangeHistoryMapper, SysPriceChangeHistory> implements PriceService {

    private static final List<String> SUPPORTED_TYPES =
            Arrays.asList("DRUG", "CONSUMABLE", "INSPECTION", "LABORATORY", "TREATMENT");

    private final PriceMapper priceMapper;
    private final SysPriceChangeHistoryMapper sysPriceChangeHistoryMapper;

    @Override
    public PageResult<PriceItemVO> listPage(PricePageQueryDTO queryDTO) {
        String itemType = normalizeType(queryDTO.getItemType());
        Page<PriceItemVO> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        IPage<PriceItemVO> result = switch (itemType) {
            case "DRUG" -> priceMapper.selectDrugPage(page, queryDTO.getKeyword(), queryDTO.getStatus());
            case "CONSUMABLE" -> priceMapper.selectConsumablePage(page, queryDTO.getKeyword(), queryDTO.getStatus());
            case "INSPECTION" -> priceMapper.selectInspectionPage(page, queryDTO.getKeyword(), queryDTO.getStatus());
            case "LABORATORY" -> priceMapper.selectLaboratoryPage(page, queryDTO.getKeyword(), queryDTO.getStatus());
            case "TREATMENT" -> priceMapper.selectTreatmentPage(page, queryDTO.getKeyword(), queryDTO.getStatus());
            default -> throw new BusinessException("不支持的项目类型：" + queryDTO.getItemType());
        };
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(),
                result.getPages(), result.getRecords());
    }

    /** 历史查询额外放行的类型：政策价（ChargePolicyPriceServiceImpl 调价也写本历史表） */
    private static final List<String> HISTORY_EXTRA_TYPES = List.of("POLICY");

    @Override
    public PageResult<PriceChangeHistoryVO> historyListPage(PriceHistoryPageQueryDTO queryDTO) {
        LambdaQueryWrapper<SysPriceChangeHistory> wrapper = new LambdaQueryWrapper<>();
        if (TextUtil.hasText(queryDTO.getItemType())) {
            wrapper.eq(SysPriceChangeHistory::getItemType, normalizeHistoryType(queryDTO.getItemType()));
        }
        if (TextUtil.hasText(queryDTO.getKeyword())) {
            String kw = queryDTO.getKeyword();
            wrapper.and(w -> w.like(SysPriceChangeHistory::getItemCode, kw)
                    .or().like(SysPriceChangeHistory::getItemName, kw));
        }
        wrapper.orderByDesc(SysPriceChangeHistory::getChangeTime)
                .orderByDesc(SysPriceChangeHistory::getId);

        Page<SysPriceChangeHistory> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        sysPriceChangeHistoryMapper.selectPage(page, wrapper);
        List<PriceChangeHistoryVO> voList = page.getRecords().stream().map(h -> {
            PriceChangeHistoryVO vo = new PriceChangeHistoryVO();
            BeanUtils.copyProperties(h, vo);
            return vo;
        }).collect(Collectors.toList());
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), voList);
    }

    @Override
    public Long countAll() {
        return priceMapper.countAllPriceItems();
    }

    private String normalizeType(String itemType) {
        // D-业务规则：非空与码值白名单混在同一段归一化里，且列表接口必填、历史查询把它当可选筛选条件，DTO 注解无法一刀切，保留
        if (!TextUtil.hasText(itemType)) {
            throw new BusinessException("项目类型不能为空");
        }
        String normalized = itemType.trim().toUpperCase(Locale.ROOT);
        if (!SUPPORTED_TYPES.contains(normalized)) {
            throw new BusinessException("不支持的项目类型：" + itemType
                    + "，可选：" + String.join("/", SUPPORTED_TYPES));
        }
        return normalized;
    }

    /**
     * 调价历史的类型归一化：比列表接口多放行 POLICY（政策价）。
     * 历史表里政策价与五类价表同表存，前端「政策价」页签按 POLICY 过滤历史。
     */
    private String normalizeHistoryType(String itemType) {
        if (!TextUtil.hasText(itemType)) {
            throw new BusinessException("项目类型不能为空");
        }
        String normalized = itemType.trim().toUpperCase(Locale.ROOT);
        if (HISTORY_EXTRA_TYPES.contains(normalized)) {
            return normalized;
        }
        return normalizeType(normalized);
    }
}
