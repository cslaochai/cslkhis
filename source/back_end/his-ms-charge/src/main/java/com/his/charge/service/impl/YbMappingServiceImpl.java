package com.his.charge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.charge.dto.YbAutoMatchDTO;
import com.his.charge.dto.YbMapDTO;
import com.his.charge.dto.YbMappingPageQueryDTO;
import com.his.charge.entity.BizYbCatalog;
import com.his.charge.entity.BizYbMapping;
import com.his.charge.mapper.BizYbCatalogMapper;
import com.his.charge.mapper.BizYbMappingMapper;
import com.his.charge.service.YbMappingService;
import com.his.charge.vo.YbAutoMatchResultVO;
import com.his.charge.vo.YbMappingListVO;
import com.his.charge.vo.YbMappingMatchVO;
import com.his.charge.vo.YbMappingStatsVO;
import com.his.charge.vo.YbUnmappedItemVO;
import com.his.common.base.PageResult;
import com.his.common.enums.YbMappingItemTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 医保目录对照服务实现。
 */
@Service
@RequiredArgsConstructor
public class YbMappingServiceImpl extends ServiceImpl<BizYbMappingMapper, BizYbMapping> implements YbMappingService {

    private final BizYbMappingMapper bizYbMappingMapper;
    private final BizYbCatalogMapper bizYbCatalogMapper;

    @Override
    public PageResult<YbMappingListVO> listPage(YbMappingPageQueryDTO queryDTO) {
        IPage<YbMappingListVO> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        page = switch (queryDTO.getItemType() == null ? 0 : queryDTO.getItemType()) {
            case 1 -> bizYbMappingMapper.selectDrugPage(page, queryDTO);
            case 2 -> bizYbMappingMapper.selectTreatmentPage(page, queryDTO);
            case 3 -> bizYbMappingMapper.selectLaboratoryPage(page, queryDTO);
            case 4 -> bizYbMappingMapper.selectConsumablePage(page, queryDTO);
            case 5 -> bizYbMappingMapper.selectExaminationPage(page, queryDTO);
            case 6 -> bizYbMappingMapper.selectLedgerPage(page, queryDTO);
            default -> throw new BusinessException("项目类型不合法");
        };
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), page.getRecords());
    }

    @Override
    public List<YbMappingStatsVO> stats() {
        return bizYbMappingMapper.selectStats();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public YbMappingListVO map(YbMapDTO dto) {
        checkItemType(dto.getItemType());
        checkItemExists(dto.getItemType(), dto.getItemId(), dto.getItemCode());
        BizYbCatalog catalog = bizYbCatalogMapper.selectById(dto.getCatalogId());
        if (catalog == null) {
            throw new BusinessException("医保目录不存在或已删除");
        }
        if (catalog.getStatus() == null || catalog.getStatus() != 1) {
            throw new BusinessException("医保目录已停用，不可对照：" + catalog.getYbCode());
        }
        String operator = UserUtils.getCurrentUser().getRealName();
        ItemSnapshot snapshot = loadSnapshot(dto.getItemType(), dto.getItemId(), dto.getItemCode());
        // 6-账单项目没有字典主键，item_id 恒 0（uk_item_code 按编码唯一，主键只是冗余定位）
        long itemId = isLedger(dto.getItemType()) ? 0L : dto.getItemId();

        // 换对照 = 覆盖（uk_item_code 唯一键是 (item_type, item_code)，按编码查重而非按主键）
        BizYbMapping mapping = bizYbMappingMapper.selectOne(new LambdaQueryWrapper<BizYbMapping>()
                .eq(BizYbMapping::getItemType, dto.getItemType())
                .eq(BizYbMapping::getItemCode, snapshot.itemCode())
                .last("LIMIT 1"));
        boolean fresh = (mapping == null);
        if (fresh) {
            mapping = new BizYbMapping();
            mapping.setItemType(dto.getItemType());
            mapping.setCreateBy(operator);
        }
        mapping.setItemId(itemId);
        mapping.setItemCode(snapshot.itemCode());
        mapping.setItemName(snapshot.itemName());
        mapping.setCatalogId(catalog.getId());
        mapping.setYbCode(catalog.getYbCode());
        mapping.setYbName(catalog.getYbName());
        mapping.setMatchType(2);
        mapping.setMappedBy(operator);
        mapping.setMappedTime(TimeUtil.nowSeconds());
        mapping.setUpdateBy(operator);
        if (fresh) {
            bizYbMappingMapper.insert(mapping);
        } else {
            bizYbMappingMapper.updateById(mapping);
        }

        YbMappingListVO vo = new YbMappingListVO();
        vo.setMappingId(mapping.getId());
        vo.setItemType(dto.getItemType());
        vo.setItemId(itemId);
        vo.setItemCode(mapping.getItemCode());
        vo.setItemName(mapping.getItemName());
        vo.setYbCode(mapping.getYbCode());
        vo.setYbName(mapping.getYbName());
        vo.setMatchType(mapping.getMatchType());
        vo.setMappedBy(mapping.getMappedBy());
        vo.setMappedTime(mapping.getMappedTime());
        vo.setInsuranceLevel(catalog.getInsuranceLevel());
        vo.setPayRatio(catalog.getPayRatio());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unmap(Integer itemType, Long itemId, String itemCode) {
        checkItemType(itemType);
        // 6-账单项目：无字典主键，按院内编码解除
        if (isLedger(itemType)) {
            if (!TextUtil.hasText(itemCode)) {
                throw new BusinessException("账单项目需按院内编码解除对照");
            }
            int removedByCode = bizYbMappingMapper.purgeByItemCode(itemType, itemCode);
            if (removedByCode == 0) {
                throw new BusinessException("该院内项目没有对照关系，无需解除");
            }
            return;
        }
        // item_id = 0 是虚拟费用行（ZCF/GHF/诊查费加收，无字典主键、按编码挂对照），
        // 按主键删会把这批行一次清空，所以这里必须拦住——它们不经过对照页维护。
        if (itemId == null || itemId <= 0) {
            throw new BusinessException("虚拟费用行的对照不在此处解除");
        }
        int removed = bizYbMappingMapper.purgeByItem(itemType, itemId);
        if (removed == 0) {
            throw new BusinessException("该院内项目没有对照关系，无需解除");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public YbAutoMatchResultVO autoMatch(YbAutoMatchDTO dto) {
        YbAutoMatchResultVO result = new YbAutoMatchResultVO();
        int matched = 0;
        int ambiguous = 0;
        int noMatch = 0;
        String operator = UserUtils.getCurrentUser().getRealName();

        List<Integer> types = dto.getItemType() == null
                ? List.of(1, 2, 3, 4, 5, 6)
                : List.of(dto.getItemType());
        for (Integer type : types) {
            List<YbUnmappedItemVO> items = switch (type) {
                case 1 -> bizYbMappingMapper.selectUnmappedDrugs();
                case 2 -> bizYbMappingMapper.selectUnmappedTreatments();
                case 3 -> bizYbMappingMapper.selectUnmappedLaboratories();
                case 4 -> bizYbMappingMapper.selectUnmappedConsumables();
                case 5 -> bizYbMappingMapper.selectUnmappedExaminations();
                case 6 -> bizYbMappingMapper.selectUnmappedLedger();
                default -> throw new BusinessException("项目类型不合法");
            };
            for (YbUnmappedItemVO item : items) {
                List<Integer> catalogTypes = candidateCatalogTypes(type, item.getSubType());
                List<BizYbCatalog> hits = bizYbCatalogMapper.selectList(new LambdaQueryWrapper<BizYbCatalog>()
                        .in(BizYbCatalog::getCatalogType, catalogTypes)
                        .eq(BizYbCatalog::getStatus, 1)
                        .eq(BizYbCatalog::getYbName, item.getItemName()));
                if (hits.isEmpty()) {
                    noMatch++;
                } else if (hits.size() > 1) {
                    // 歧义：同名多条目录，自动对照宁缺勿错，留人工
                    ambiguous++;
                } else {
                    BizYbCatalog catalog = hits.get(0);
                    BizYbMapping mapping = new BizYbMapping();
                    mapping.setItemType(type);
                    mapping.setItemId(item.getItemId() == null ? 0L : item.getItemId());
                    mapping.setItemCode(item.getItemCode());
                    mapping.setItemName(item.getItemName());
                    mapping.setCatalogId(catalog.getId());
                    mapping.setYbCode(catalog.getYbCode());
                    mapping.setYbName(catalog.getYbName());
                    mapping.setMatchType(1);
                    mapping.setMappedBy(operator);
                    mapping.setMappedTime(TimeUtil.nowSeconds());
                    mapping.setCreateBy(operator);
                    bizYbMappingMapper.insert(mapping);
                    matched++;
                }
            }
        }
        result.setMatched(matched);
        result.setAmbiguous(ambiguous);
        result.setNoMatch(noMatch);
        int afterTotal = (int) bizYbMappingMapper.selectStats().stream()
                .mapToLong(s -> s.getTotal() - s.getMapped()).sum();
        result.setAfterTotal(afterTotal);
        result.setBeforeTotal(afterTotal + matched);
        return result;
    }

    @Override
    public Map<String, YbMappingMatchVO> matchByItemCodes(Collection<String> itemCodes) {
        if (itemCodes == null || itemCodes.isEmpty()) {
            return Map.of();
        }
        List<String> codes = itemCodes.stream().filter(TextUtil::hasText).distinct().toList();
        if (codes.isEmpty()) {
            return Map.of();
        }
        Map<String, YbMappingMatchVO> result = new HashMap<>();
        for (YbMappingMatchVO row : bizYbMappingMapper.selectMatchByItemCodes(codes)) {
            // 同编码唯一（uk_item_code），历史脏数据多行时取第一条：报盘宁可少一条对照线索，也不能抛异常炸结算
            result.putIfAbsent(YbMappingService.matchKey(row.getItemType(), row.getItemCode()), row);
        }
        return result;
    }

    // 内部

    private boolean isLedger(Integer itemType) {
        return itemType != null && itemType == YbMappingItemTypeEnum.LEDGER.getCode();
    }

    private void checkItemType(Integer itemType) {
        if (itemType == null || itemType < 1 || itemType > 6) {
            throw new BusinessException("项目类型不合法");
        }
    }

    private void checkItemExists(Integer itemType, Long itemId, String itemCode) {
        long count = switch (itemType) {
            case 1 -> bizYbMappingMapper.countDrug(itemId);
            case 2 -> bizYbMappingMapper.countTreatment(itemId);
            case 3 -> bizYbMappingMapper.countLaboratory(itemId);
            case 4 -> bizYbMappingMapper.countConsumable(itemId);
            case 5 -> bizYbMappingMapper.countExamination(itemId);
            case 6 -> bizYbMappingMapper.countLedger(itemCode);
            default -> 0;
        };
        if (count == 0) {
            throw new BusinessException("院内项目不存在（type=" + itemType + ", id=" + itemId
                    + (isLedger(itemType) ? ", code=" + itemCode : "") + "）");
        }
    }

    private List<Integer> candidateCatalogTypes(Integer itemType, Integer subType) {
        return switch (itemType) {
            case 1 -> (subType != null && subType == 3) ? List.of(2) : List.of(1);
            // 诊疗／检验／检查三类在国家标准目录里都归「医疗服务项目」(catalog_type=3)
            case 2, 3, 5 -> List.of(3);
            case 4 -> List.of(4);
            // 6-账单项目：字典外编码的目录类别无从判断（可能是药品，也可能是耗材），
            // 按名称在四类目录里找唯一命中；命中多条按歧义处理，不猜。
            case 6 -> List.of(1, 2, 3, 4);
            default -> List.of();
        };
    }

    private ItemSnapshot loadSnapshot(Integer itemType, Long itemId, String itemCode) {
        YbUnmappedItemVO v = switch (itemType) {
            case 1 -> bizYbMappingMapper.selectDrugSnapshot(itemId);
            case 2 -> bizYbMappingMapper.selectTreatmentSnapshot(itemId);
            case 3 -> bizYbMappingMapper.selectLaboratorySnapshot(itemId);
            case 4 -> bizYbMappingMapper.selectConsumableSnapshot(itemId);
            case 5 -> bizYbMappingMapper.selectExaminationSnapshot(itemId);
            case 6 -> bizYbMappingMapper.selectLedgerSnapshot(itemCode);
            default -> null;
        };
        if (v == null) {
            throw new BusinessException("院内项目快照获取失败（type=" + itemType + ", id=" + itemId + "）");
        }
        return new ItemSnapshot(v.getItemCode(), v.getItemName());
    }

    private record ItemSnapshot(String itemCode, String itemName) {
    }
}
