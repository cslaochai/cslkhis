package com.his.charge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.his.charge.dto.PriceFloatApplyDTO;
import com.his.charge.dto.PriceFloatAuditDTO;
import com.his.charge.dto.PriceFloatQueryDTO;
import com.his.charge.dto.PriceFloatRangeDTO;
import com.his.charge.entity.BizPriceFloatApply;
import com.his.charge.entity.SysPriceChangeHistory;
import com.his.charge.mapper.BizPriceFloatApplyMapper;
import com.his.charge.mapper.PriceMapper;
import com.his.charge.mapper.SysPriceChangeHistoryMapper;
import com.his.charge.service.PriceApprovalRuleService;
import com.his.charge.service.PriceFloatService;
import com.his.charge.vo.PriceFloatApplyVO;
import com.his.charge.vo.PriceItemVO;
import com.his.common.base.PageResult;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.PriceFloatStatusEnum;
import com.his.common.enums.PriceTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.common.utils.UserUtils;
import com.his.spi.service.RedisSequenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 调价单（价格变更唯一入口）实现。
 *
 * <p>两种单据：直接调价（无区间，凭政策文件调，药品/耗材/检查/检验/治疗都适用）、
 * 区间浮动（政府指导价项目在省定区间内选价，仅治疗/手术类）。
 *
 * <p>这里只有一条铁律：**价格只由审批通过这一个动作改变**。草稿改价、提交、驳回、撤回都不碰价表，
 * 避免出现「单子被打回了，价却已经变了」的对不上账。审批层级由 {@link PriceApprovalRuleService}
 * 按幅度命中，而不是写死在代码里。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PriceFloatServiceImpl implements PriceFloatService {

    /**
     * 浮动定价只对治疗/手术类（sys_treatment_item）生效：
     * 药品耗材走集采与挂网价、检查检验按目录价执行，均无院内浮动权。
     */
    private static final String ITEM_TYPE_TREATMENT = "TREATMENT";

    /**
     * 单据类型：0-直接调价 1-区间浮动
     */
    private static final int CHANGE_TYPE_DIRECT = 0;
    private static final int CHANGE_TYPE_FLOAT = 1;

    /**
     * 在途状态：同一项目同时只允许一张草稿或待审批单，否则两张单子审批通过会把价格互相覆盖
     */
    private static final List<Integer> IN_FLIGHT_STATUS =
            List.of(PriceFloatStatusEnum.DRAFT.getCode(), PriceFloatStatusEnum.PENDING.getCode());

    /**
     * 允许建单的价表类别
     */
    private static final List<String> ITEM_TYPES =
            List.of("DRUG", "CONSUMABLE", "INSPECTION", "LABORATORY", ITEM_TYPE_TREATMENT);

    private final BizPriceFloatApplyMapper floatApplyMapper;
    private final PriceMapper priceMapper;
    private final SysPriceChangeHistoryMapper priceChangeHistoryMapper;
    private final RedisSequenceService redisSequenceService;
    private final PriceApprovalRuleService approvalRuleService;

    @Override
    public PageResult<PriceFloatApplyVO> listPage(PriceFloatQueryDTO queryDTO) {
        LambdaQueryWrapper<BizPriceFloatApply> wrapper = new LambdaQueryWrapper<>();
        if (TextUtil.hasText(queryDTO.getItemType())) {
            wrapper.eq(BizPriceFloatApply::getItemType, queryDTO.getItemType().trim().toUpperCase());
        }
        if (Objects.nonNull(queryDTO.getStatus())) {
            wrapper.eq(BizPriceFloatApply::getStatus, queryDTO.getStatus());
        }
        if (Objects.nonNull(queryDTO.getChangeType())) {
            wrapper.eq(BizPriceFloatApply::getChangeType, queryDTO.getChangeType());
        }
        if (TextUtil.hasText(queryDTO.getKeyword())) {
            String kw = queryDTO.getKeyword().trim();
            wrapper.and(w -> w.like(BizPriceFloatApply::getApplyNo, kw)
                    .or().like(BizPriceFloatApply::getItemCode, kw)
                    .or().like(BizPriceFloatApply::getItemName, kw));
        }
        wrapper.orderByDesc(BizPriceFloatApply::getCreateTime).orderByDesc(BizPriceFloatApply::getId);

        Page<BizPriceFloatApply> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        floatApplyMapper.selectPage(page, wrapper);
        List<PriceFloatApplyVO> records = page.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public PriceFloatApplyVO detail(Long id) {
        BizPriceFloatApply apply = floatApplyMapper.selectById(id);
        if (Objects.isNull(apply)) {
            throw new BusinessException("申请单不存在或已删除");
        }
        return toVO(apply);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(PriceFloatApplyDTO dto) {
        int changeType = Objects.isNull(dto.getChangeType()) ? CHANGE_TYPE_FLOAT : dto.getChangeType();
        if (changeType != CHANGE_TYPE_DIRECT && changeType != CHANGE_TYPE_FLOAT) {
            throw new BusinessException("单据类型只能是 0-直接调价 或 1-区间浮动");
        }
        String itemType = normalizeItemType(dto.getItemType(), changeType);
        PriceItemVO item = loadItem(itemType, dto.getItemId());
        if (Objects.isNull(item)) {
            throw new BusinessException("项目不存在或已删除，无法发起调价");
        }
        BigDecimal oldPrice = Objects.isNull(item.getPrice()) ? BigDecimal.ZERO : item.getPrice();
        BigDecimal applyPrice = dto.getApplyPrice().setScale(2, RoundingMode.HALF_UP);
        Integer priceType = Objects.isNull(item.getPriceType())
                ? PriceTypeEnum.GOVERNMENT_GUIDE.getCode() : item.getPriceType();

        BizPriceFloatApply apply = new BizPriceFloatApply();
        apply.setApplyNo(redisSequenceService.generatePriceFloatApplyNo());
        apply.setChangeType(changeType);
        apply.setItemType(itemType);
        apply.setItemId(item.getItemId());
        apply.setItemCode(item.getItemCode());
        apply.setItemName(item.getItemName());
        apply.setPriceType(priceType);
        apply.setCurrentPrice(oldPrice);
        apply.setApplyPrice(applyPrice);
        apply.setBasisDoc(dto.getBasisDoc());
        apply.setReason(dto.getReason());
        apply.setRemark(dto.getRemark());
        apply.setStatus(PriceFloatStatusEnum.DRAFT.getCode());

        BigDecimal basePrice;
        BigDecimal lowRate;
        BigDecimal highRate;
        if (changeType == CHANGE_TYPE_DIRECT) {
            // 直接调价：没有浮动区间，必须凭文件调（集采、挂网价联动、医保目录调整），
            // 基线价取原价，只为算幅度给审批规则用
            if (!TextUtil.hasText(dto.getBasisDoc())) {
                throw new BusinessException("直接调价必须填写政策依据（文号/挂网价批次），否则不予受理");
            }
            if (applyPrice.compareTo(oldPrice) == 0) {
                throw new BusinessException("新价格与当前价格相同，无需调价");
            }
            basePrice = oldPrice.compareTo(BigDecimal.ZERO) > 0 ? oldPrice : BigDecimal.ONE;
            lowRate = BigDecimal.ONE;
            highRate = BigDecimal.ONE;
        } else {
            if (!PriceTypeEnum.GOVERNMENT_GUIDE.getCode().equals(priceType)) {
                throw new BusinessException("项目「" + item.getItemName() + "」为"
                        + PriceTypeEnum.getLabel(priceType) + "，应由医院自主定价并走备案公示，不适用浮动定价申请");
            }
            basePrice = Objects.isNull(item.getBasePrice()) ? item.getPrice() : item.getBasePrice();
            if (Objects.isNull(basePrice) || basePrice.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("项目「" + item.getItemName() + "」未维护省级基准价，请先由物价员录入");
            }
            lowRate = defaultRate(item.getFloatLowRate());
            highRate = defaultRate(item.getFloatHighRate());
            // 区间校验：rate = 申请价 / 基准价，必须落在 [lowRate, highRate]；两端同为 1 表示该区间未配置
            BigDecimal checkRate = applyPrice.divide(basePrice, 4, RoundingMode.HALF_UP);
            if (lowRate.compareTo(highRate) == 0 && lowRate.compareTo(BigDecimal.ONE) == 0) {
                throw new BusinessException("项目「" + item.getItemName() + "」未配置浮动区间，不允许院内浮动定价");
            }
            if (checkRate.compareTo(lowRate) < 0 || checkRate.compareTo(highRate) > 0) {
                throw new BusinessException(String.format("申请价 %s 元超出允许区间 %s ~ %s 元（基准价 %s × %s~%s）",
                        applyPrice.toPlainString(),
                        basePrice.multiply(lowRate).setScale(2, RoundingMode.HALF_UP).toPlainString(),
                        basePrice.multiply(highRate).setScale(2, RoundingMode.HALF_UP).toPlainString(),
                        basePrice.toPlainString(), lowRate.toPlainString(), highRate.toPlainString()));
            }
        }

        BigDecimal floatRate = applyPrice.divide(basePrice, 4, RoundingMode.HALF_UP);
        BigDecimal absRate = floatRate.subtract(BigDecimal.ONE).abs();
        apply.setBasePrice(basePrice);
        apply.setFloatRate(floatRate);
        apply.setLowRate(lowRate);
        apply.setHighRate(highRate);
        apply.setApprovalLevel(approvalRuleService.matchLevel(priceType, absRate));

        // 在途单据唯一：已有草稿/待审批单时提示改那张，避免同项目两张单子先后通过
        BizPriceFloatApply inFlight = floatApplyMapper.selectOne(new LambdaQueryWrapper<BizPriceFloatApply>()
                .eq(BizPriceFloatApply::getItemType, itemType)
                .eq(BizPriceFloatApply::getItemId, dto.getItemId())
                .in(BizPriceFloatApply::getStatus, IN_FLIGHT_STATUS)
                .orderByDesc(BizPriceFloatApply::getId)
                .last("LIMIT 1"));
        if (Objects.nonNull(inFlight)) {
            throw new BusinessException("该项目已有在途单据 " + inFlight.getApplyNo()
                    + "（" + PriceFloatStatusEnum.getLabel(inFlight.getStatus()) + "），请在其上修改");
        }

        floatApplyMapper.insert(apply);

        log.info("调价单单据创建：{} 类型={} {} {} -> {}, 幅度={}, 审批层级={}",
                apply.getApplyNo(), changeType == CHANGE_TYPE_DIRECT ? "直接调价" : "区间浮动",
                item.getItemName(), oldPrice, applyPrice, absRate, apply.getApprovalLevel());
        return apply.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveDirect(String itemType, Long itemId, BigDecimal newPrice, String basisDoc, String reason) {
        PriceFloatApplyDTO dto = new PriceFloatApplyDTO();
        dto.setChangeType(CHANGE_TYPE_DIRECT);
        dto.setItemType(itemType);
        dto.setItemId(itemId);
        dto.setApplyPrice(newPrice);
        dto.setBasisDoc(basisDoc);
        dto.setReason(reason);
        return save(dto);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submit(Long id) {
        BizPriceFloatApply apply = loadForUpdate(id);
        if (!PriceFloatStatusEnum.DRAFT.getCode().equals(apply.getStatus())) {
            throw new BusinessException("只有草稿可以提交，当前状态：" + PriceFloatStatusEnum.getLabel(apply.getStatus()));
        }
        CurrentUser user = UserUtils.getCurrentUser();
        if (Objects.nonNull(user)) {
            apply.setSubmitById(user.getEmployeeId());
            apply.setSubmitBy(TextUtil.hasText(user.getRealName()) ? user.getRealName() : null);
        }
        apply.setSubmitTime(TimeUtil.nowSeconds());
        apply.setStatus(PriceFloatStatusEnum.PENDING.getCode());
        floatApplyMapper.updateById(apply);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void withdraw(Long id) {
        BizPriceFloatApply apply = loadForUpdate(id);
        if (!IN_FLIGHT_STATUS.contains(apply.getStatus())) {
            throw new BusinessException("只有草稿或待审批的单据可以撤回，当前状态："
                    + PriceFloatStatusEnum.getLabel(apply.getStatus()));
        }
        apply.setStatus(PriceFloatStatusEnum.WITHDRAWN.getCode());
        floatApplyMapper.updateById(apply);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(PriceFloatAuditDTO dto) {
        BizPriceFloatApply apply = loadForUpdate(dto.getId());
        if (!PriceFloatStatusEnum.PENDING.getCode().equals(apply.getStatus())) {
            throw new BusinessException("只有待审批的单据可以审批，当前状态："
                    + PriceFloatStatusEnum.getLabel(apply.getStatus()));
        }
        CurrentUser user = UserUtils.getCurrentUser();
        if (Objects.nonNull(user)) {
            apply.setApproveById(user.getEmployeeId());
            apply.setApproveBy(TextUtil.hasText(user.getRealName()) ? user.getRealName() : null);
        }
        apply.setApproveTime(TimeUtil.nowSeconds());
        apply.setApproveOpinion(dto.getOpinion());

        if (!Boolean.TRUE.equals(dto.getPass())) {
            if (!TextUtil.hasText(dto.getOpinion())) {
                throw new BusinessException("驳回必须填写审批意见");
            }
            apply.setStatus(PriceFloatStatusEnum.REJECTED.getCode());
            floatApplyMapper.updateById(apply);
            log.info("调价单驳回：{} 意见={}", apply.getApplyNo(), dto.getOpinion());
            return;
        }

        PriceItemVO item = loadItem(apply.getItemType(), apply.getItemId());
        if (Objects.isNull(item)) {
            throw new BusinessException("项目已删除，无法执行调价");
        }
        // 区间浮动：通过前用当前基准价复核一次（审批期间省文件可能已改）；
        // 直接调价无区间，只以单据上的依据为准
        if (Integer.valueOf(CHANGE_TYPE_FLOAT).equals(apply.getChangeType())) {
            BigDecimal currentBase = Objects.isNull(item.getBasePrice()) ? item.getPrice() : item.getBasePrice();
            BigDecimal rateNow = apply.getApplyPrice().divide(currentBase, 4, RoundingMode.HALF_UP);
            if (rateNow.compareTo(defaultRate(item.getFloatLowRate())) < 0
                    || rateNow.compareTo(defaultRate(item.getFloatHighRate())) > 0) {
                throw new BusinessException("省级基准价已变更为 " + currentBase.toPlainString()
                        + "，本单申请价已超出浮动区间，请驳回后重新申报");
            }
        }

        int rows = updatePrice(apply.getItemType(), apply.getItemId(), apply.getApplyPrice());
        if (rows == 0) {
            throw new BusinessException("调价失败：未匹配到可更新的项目");
        }

        SysPriceChangeHistory history = new SysPriceChangeHistory();
        history.setItemType(apply.getItemType());
        history.setItemId(apply.getItemId());
        history.setItemCode(apply.getItemCode());
        history.setItemName(apply.getItemName());
        history.setOldPrice(Objects.isNull(item.getPrice()) ? apply.getCurrentPrice() : item.getPrice());
        history.setNewPrice(apply.getApplyPrice());
        history.setChangeReason((Integer.valueOf(CHANGE_TYPE_DIRECT).equals(apply.getChangeType())
                ? "直接调价审批通过 " : "浮动定价审批通过 ") + apply.getApplyNo()
                + (TextUtil.hasText(apply.getBasisDoc()) ? "（依据 " + apply.getBasisDoc() + "）" : ""));
        if (Objects.nonNull(user)) {
            history.setOperatorId(user.getEmployeeId());
            history.setOperatorName(TextUtil.hasText(user.getRealName()) ? user.getRealName() : null);
        }
        history.setChangeTime(TimeUtil.nowSeconds());
        priceChangeHistoryMapper.insert(history);

        apply.setStatus(PriceFloatStatusEnum.APPROVED.getCode());
        apply.setEffectiveTime(TimeUtil.nowSeconds());
        floatApplyMapper.updateById(apply);
        log.info("调价单通过：{} {} {} -> {}", apply.getApplyNo(), apply.getItemName(),
                history.getOldPrice(), apply.getApplyPrice());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveFloatRange(PriceFloatRangeDTO dto) {
        PriceItemVO item = priceMapper.selectTreatmentById(dto.getItemId());
        if (Objects.isNull(item)) {
            throw new BusinessException("项目不存在或已删除");
        }
        if (dto.getLowRate().compareTo(dto.getHighRate()) > 0) {
            throw new BusinessException("区间下限不能大于上限");
        }
        if (dto.getLowRate().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("区间下限系数必须大于 0");
        }
        if (PriceTypeEnum.GOVERNMENT_GUIDE.getCode().equals(dto.getPriceType())
                && (Objects.isNull(dto.getBasePrice()) || dto.getBasePrice().compareTo(BigDecimal.ZERO) <= 0)) {
            throw new BusinessException("政府指导价项目必须填写省级基准价");
        }
        BigDecimal basePrice = Objects.isNull(dto.getBasePrice()) ? item.getPrice() : dto.getBasePrice();
        int rows = priceMapper.updateTreatmentFloatRange(dto.getItemId(), dto.getPriceType(), basePrice,
                dto.getLowRate(), dto.getHighRate());
        if (rows == 0) {
            throw new BusinessException("保存失败：未匹配到可更新的项目");
        }
        log.info("价格属性维护：{} 类型={} 基准价={} 区间={}~{}", item.getItemName(), dto.getPriceType(),
                basePrice, dto.getLowRate(), dto.getHighRate());
    }

    @Override
    public long countPending() {
        return floatApplyMapper.selectCount(new LambdaQueryWrapper<BizPriceFloatApply>()
                .eq(BizPriceFloatApply::getStatus, PriceFloatStatusEnum.PENDING.getCode()));
    }

    private BizPriceFloatApply loadForUpdate(Long id) {
        BizPriceFloatApply apply = floatApplyMapper.selectById(id);
        if (Objects.isNull(apply)) {
            throw new BusinessException("申请单不存在或已删除");
        }
        return apply;
    }

    /**
     * 按类别取项目（含价格属性）；直接调价可覆盖 5 类价表，区间浮动只允许治疗/手术类
     */
    private PriceItemVO loadItem(String itemType, Long itemId) {
        return switch (itemType) {
            case "DRUG" -> priceMapper.selectDrugById(itemId);
            case "CONSUMABLE" -> priceMapper.selectConsumableById(itemId);
            case "INSPECTION" -> priceMapper.selectInspectionById(itemId);
            case "LABORATORY" -> priceMapper.selectLaboratoryById(itemId);
            default -> priceMapper.selectTreatmentById(itemId);
        };
    }

    /**
     * 写价：唯一的价格落地动作，只由审批通过调用
     */
    private int updatePrice(String itemType, Long itemId, BigDecimal newPrice) {
        return switch (itemType) {
            case "DRUG" -> priceMapper.updateDrugPrice(itemId, newPrice);
            case "CONSUMABLE" -> priceMapper.updateConsumablePrice(itemId, newPrice);
            case "INSPECTION" -> priceMapper.updateInspectionPrice(itemId, newPrice);
            case "LABORATORY" -> priceMapper.updateLaboratoryPrice(itemId, newPrice);
            default -> priceMapper.updateTreatmentPrice(itemId, newPrice);
        };
    }

    private String normalizeItemType(String itemType, int changeType) {
        String normalized = TextUtil.hasText(itemType) ? itemType.trim().toUpperCase() : ITEM_TYPE_TREATMENT;
        if (!ITEM_TYPES.contains(normalized)) {
            throw new BusinessException("未知的项目类别：" + normalized);
        }
        if (changeType == CHANGE_TYPE_FLOAT && !ITEM_TYPE_TREATMENT.equals(normalized)) {
            throw new BusinessException("仅治疗/手术类项目支持院内浮动定价，"
                    + "药品耗材按挂网价、检查检验按目录价执行，如需调价请走直接调价单");
        }
        return normalized;
    }

    /** 区间系数缺省按 1.0000（不浮动）处理 */
    private BigDecimal defaultRate(BigDecimal rate) {
        return Objects.isNull(rate) ? BigDecimal.ONE : rate;
    }

    private PriceFloatApplyVO toVO(BizPriceFloatApply apply) {
        PriceFloatApplyVO vo = new PriceFloatApplyVO();
        BeanUtils.copyProperties(apply, vo);
        vo.setStatusDesc(PriceFloatStatusEnum.getLabelOrUnknown(apply.getStatus()));
        vo.setPriceTypeDesc(PriceTypeEnum.getLabelOrUnknown(apply.getPriceType()));
        vo.setChangeTypeDesc(Integer.valueOf(CHANGE_TYPE_DIRECT).equals(apply.getChangeType())
                ? "直接调价" : "区间浮动");
        vo.setApprovalLevelDesc(approvalRuleService.levelLabel(apply.getApprovalLevel()));

        BigDecimal basePrice = Objects.isNull(apply.getBasePrice()) ? apply.getCurrentPrice() : apply.getBasePrice();
        BigDecimal lowRate = defaultRate(apply.getLowRate());
        BigDecimal highRate = defaultRate(apply.getHighRate());
        if (Objects.nonNull(basePrice) && !Integer.valueOf(CHANGE_TYPE_DIRECT).equals(apply.getChangeType())) {
            vo.setLowPrice(basePrice.multiply(lowRate).setScale(2, RoundingMode.HALF_UP));
            vo.setHighPrice(basePrice.multiply(highRate).setScale(2, RoundingMode.HALF_UP));
        }
        if (Objects.nonNull(apply.getFloatRate())) {
            BigDecimal diff = apply.getFloatRate().subtract(BigDecimal.ONE)
                    .multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);
            vo.setFloatText((diff.compareTo(BigDecimal.ZERO) > 0 ? "+" : "") + diff.toPlainString() + "%");
            vo.setInRange(Objects.nonNull(basePrice)
                    && apply.getApplyPrice().divide(basePrice, 4, RoundingMode.HALF_UP).compareTo(lowRate) >= 0
                    && apply.getApplyPrice().divide(basePrice, 4, RoundingMode.HALF_UP).compareTo(highRate) <= 0);
        }
        return vo;
    }
}