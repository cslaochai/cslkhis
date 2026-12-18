package com.his.charge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.his.charge.dto.PriceFilingPublishDTO;
import com.his.charge.dto.PriceFilingQueryDTO;
import com.his.charge.dto.PriceFilingUpsertDTO;
import com.his.charge.entity.BizPriceFiling;
import com.his.charge.mapper.BizPriceFilingMapper;
import com.his.charge.service.PriceFilingService;
import com.his.charge.vo.PriceFilingVO;
import com.his.common.base.PageResult;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.PriceFilingReviewStatusEnum;
import com.his.common.enums.PriceFilingStatusEnum;
import com.his.common.enums.PriceTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.common.utils.UserUtils;
import com.his.spi.dto.FlowStartRequestDTO;
import com.his.spi.service.FlowFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.charge.constant.ChargeFlowConst;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 市场调节价备案与公示实现。
 *
 * <p>三条硬约束落在这里：锁价 12 个月内不得重复备案；公示期不少于 7 个工作日；
 * 未过公示期的备案件不得置为生效。体检套餐的实际执行价仍由体检定价流程维护，
 * 本服务只做备案与公示留痕，不回写套餐价——两个入口改同一个字段迟早对不上。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PriceFilingServiceImpl implements PriceFilingService {

    /**
     * 公示期最少工作日（各地价格公示办法普遍要求 ≥7 个工作日）
     */
    private static final int MIN_PUBLISH_WORKDAYS = 7;

    /**
     * 锁价月数：备案后 12 个月内不得再次调价
     */
    private static final int LOCK_MONTHS = 12;

    /**
     * 标的类型：1-诊疗项目 2-体检套餐
     */
    private static final int SUBJECT_TREATMENT = 1;
    private static final int SUBJECT_CHECKUP_PACKAGE = 2;

    /**
     * 占用中的状态：已备案/公示中/已生效
     */
    private static final List<Integer> OCCUPIED_STATUS = List.of(
            PriceFilingStatusEnum.FILED.getCode(),
            PriceFilingStatusEnum.PUBLISHING.getCode(),
            PriceFilingStatusEnum.EFFECTIVE.getCode());

    private final BizPriceFilingMapper filingMapper;
    private final RedisSequenceService redisSequenceService;
    private final FlowFacadeService flowFacadeService;

    @Override
    public PageResult<PriceFilingVO> listPage(PriceFilingQueryDTO queryDTO) {
        LambdaQueryWrapper<BizPriceFiling> wrapper = new LambdaQueryWrapper<>();
        if (Objects.nonNull(queryDTO.getSubjectType())) {
            wrapper.eq(BizPriceFiling::getSubjectType, queryDTO.getSubjectType());
        }
        if (Objects.nonNull(queryDTO.getStatus())) {
            wrapper.eq(BizPriceFiling::getStatus, queryDTO.getStatus());
        }
        if (TextUtil.hasText(queryDTO.getKeyword())) {
            String kw = queryDTO.getKeyword().trim();
            wrapper.and(w -> w.like(BizPriceFiling::getFilingNo, kw)
                    .or().like(BizPriceFiling::getSubjectCode, kw)
                    .or().like(BizPriceFiling::getSubjectName, kw));
        }
        wrapper.orderByDesc(BizPriceFiling::getCreateTime).orderByDesc(BizPriceFiling::getId);

        Page<BizPriceFiling> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        filingMapper.selectPage(page, wrapper);
        List<PriceFilingVO> records = page.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public PriceFilingVO detail(Long id) {
        BizPriceFiling filing = filingMapper.selectById(id);
        if (Objects.isNull(filing)) {
            throw new BusinessException("备案件不存在或已删除");
        }
        return toVO(filing);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(PriceFilingUpsertDTO dto) {
        if (Objects.isNull(dto.getSubjectType())
                || (SUBJECT_TREATMENT != dto.getSubjectType() && SUBJECT_CHECKUP_PACKAGE != dto.getSubjectType())) {
            throw new BusinessException("标的类型只能是 1-诊疗项目 或 2-体检套餐");
        }
        if (!TextUtil.hasText(dto.getSubjectCode()) || !TextUtil.hasText(dto.getSubjectName())) {
            throw new BusinessException("标的编码与名称不能为空");
        }

        // 锁价拦截：同标的已有未到期备案件时不允许再备案（否则等于变相随时调价）
        BizPriceFiling occupied = filingMapper.selectOne(new LambdaQueryWrapper<BizPriceFiling>()
                .eq(BizPriceFiling::getSubjectType, dto.getSubjectType())
                .eq(BizPriceFiling::getSubjectId, dto.getSubjectId())
                .in(BizPriceFiling::getStatus, OCCUPIED_STATUS)
                .ge(BizPriceFiling::getLockUntil, LocalDate.now())
                .orderByDesc(BizPriceFiling::getId)
                .last("LIMIT 1"));
        if (Objects.nonNull(occupied)) {
            throw new BusinessException("该标的已有有效备案件 " + occupied.getFilingNo()
                    + "，锁价至 " + occupied.getLockUntil() + "，到期前不得重复备案");
        }

        BizPriceFiling filing = new BizPriceFiling();
        filing.setFilingNo(redisSequenceService.generatePriceFilingNo());
        filing.setSubjectType(dto.getSubjectType());
        filing.setSubjectId(dto.getSubjectId());
        filing.setSubjectCode(dto.getSubjectCode().trim());
        filing.setSubjectName(dto.getSubjectName().trim());
        filing.setPriceType(Objects.isNull(dto.getPriceType())
                ? PriceTypeEnum.MARKET_REGULATED.getCode() : dto.getPriceType());
        filing.setPrice(dto.getPrice().setScale(2, RoundingMode.HALF_UP));
        filing.setCostAmount(Objects.isNull(dto.getCostAmount())
                ? null : dto.getCostAmount().setScale(2, RoundingMode.HALF_UP));
        filing.setFilingAuthority(dto.getFilingAuthority().trim());
        filing.setExtFilingNo(dto.getExtFilingNo());
        filing.setFilingDate(dto.getFilingDate());
        filing.setPublishChannel(dto.getPublishChannel());
        filing.setAttachmentUrl(dto.getAttachmentUrl());
        filing.setRemark(dto.getRemark());
        filing.setLockUntil(dto.getFilingDate().plusMonths(LOCK_MONTHS));
        filing.setStatus(PriceFilingStatusEnum.FILED.getCode());
        // 登记即进入「待复核」：物价员能录备案，但不能自己决定这个价能对外收
        filing.setReviewStatus(PriceFilingReviewStatusEnum.PENDING.getCode());
        filingMapper.insert(filing);

        log.info("市场调节价备案登记：{} {} {} 元，备案机关 {}，锁价至 {}",
                filing.getFilingNo(), filing.getSubjectName(), filing.getPrice(),
                filing.getFilingAuthority(), filing.getLockUntil());
        return filing.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publish(PriceFilingPublishDTO dto) {
        BizPriceFiling filing = loadForUpdate(dto.getId());
        if (!PriceFilingStatusEnum.FILED.getCode().equals(filing.getStatus())) {
            throw new BusinessException("只有「已备案」的备案件可以公示，当前状态："
                    + PriceFilingStatusEnum.getLabel(filing.getStatus()));
        }
        // 财务复核是公示的硬前置：复核未通过就对外挂价，等于绕开内控把价格定了
        if (!PriceFilingReviewStatusEnum.APPROVED.getCode().equals(filing.getReviewStatus())) {
            throw new BusinessException("备案件 " + filing.getFilingNo() + " 财务复核状态为「"
                    + PriceFilingReviewStatusEnum.getLabelOrUnknown(filing.getReviewStatus())
                    + "」，须财务科负责人复核通过后才能公示");
        }
        if (dto.getPublishEnd().isBefore(dto.getPublishStart())) {
            throw new BusinessException("公示结束日不能早于开始日");
        }
        int workdays = countWorkdays(dto.getPublishStart(), dto.getPublishEnd());
        if (workdays < MIN_PUBLISH_WORKDAYS) {
            throw new BusinessException("公示期需不少于 " + MIN_PUBLISH_WORKDAYS + " 个工作日，当前仅 "
                    + workdays + " 个工作日（周六、周日不计）");
        }

        filing.setPublishChannel(dto.getPublishChannel());
        filing.setPublishStart(dto.getPublishStart());
        filing.setPublishEnd(dto.getPublishEnd());
        if (TextUtil.hasText(dto.getAttachmentUrl())) {
            filing.setAttachmentUrl(dto.getAttachmentUrl());
        }
        filing.setStatus(PriceFilingStatusEnum.PUBLISHING.getCode());
        filingMapper.updateById(filing);
        log.info("价格公示开始：{} 渠道={} 公示期 {} ~ {}（{} 个工作日）",
                filing.getFilingNo(), dto.getPublishChannel(), dto.getPublishStart(), dto.getPublishEnd(), workdays);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitReview(Long id) {
        BizPriceFiling filing = loadForUpdate(id);
        if (PriceFilingStatusEnum.EXPIRED.getCode().equals(filing.getStatus())) {
            throw new BusinessException("备案件已失效，不能提交复核");
        }
        if (PriceFilingReviewStatusEnum.APPROVED.getCode().equals(filing.getReviewStatus())) {
            throw new BusinessException("备案件 " + filing.getFilingNo() + " 已复核通过，无需重复提交");
        }
        if (PriceFilingReviewStatusEnum.PENDING.getCode().equals(filing.getReviewStatus())
                && Objects.nonNull(filing.getReviewSubmitTime())) {
            throw new BusinessException("备案件 " + filing.getFilingNo() + " 已在财务复核中，请勿重复提交");
        }

        CurrentUser user = UserUtils.getCurrentUser();
        filing.setReviewStatus(PriceFilingReviewStatusEnum.PENDING.getCode());
        filing.setReviewSubmitTime(TimeUtil.nowSeconds());
        filing.setReviewById(null);
        filing.setReviewBy(null);
        filing.setReviewTime(null);
        filing.setReviewOpinion(null);
        filingMapper.updateById(filing);

        // 复核动作走统一待办：财务科负责人核对成本测算能否支撑备案价、是否低于成本销售
        FlowStartRequestDTO request = new FlowStartRequestDTO();
        request.setFlowCode(ChargeFlowConst.PRICE_FILING_REVIEW);
        request.setBizType(ChargeFlowConst.PRICE_FILING_REVIEW);
        request.setBusinessId(String.valueOf(filing.getId()));
        request.setStartedByUserId(Objects.nonNull(user) ? user.getEmployeeId() : null);
        request.setStartedByName(Objects.nonNull(user) ? user.getRealName() : null);
        flowFacadeService.startForBusiness(request);
        log.info("备案件提交财务复核：{} {}", filing.getFilingNo(), filing.getSubjectName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void effect(Long id) {
        BizPriceFiling filing = loadForUpdate(id);
        if (!PriceFilingStatusEnum.PUBLISHING.getCode().equals(filing.getStatus())) {
            throw new BusinessException("只有「公示中」的备案件可以置为生效，当前状态："
                    + PriceFilingStatusEnum.getLabel(filing.getStatus()));
        }
        if (Objects.nonNull(filing.getPublishEnd()) && LocalDate.now().isBefore(filing.getPublishEnd())) {
            throw new BusinessException("公示期至 " + filing.getPublishEnd() + "，未到期不得生效");
        }
        filing.setStatus(PriceFilingStatusEnum.EFFECTIVE.getCode());
        filingMapper.updateById(filing);
        log.info("备案件生效：{} {}", filing.getFilingNo(), filing.getSubjectName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void expire(Long id, String remark) {
        BizPriceFiling filing = loadForUpdate(id);
        if (PriceFilingStatusEnum.EXPIRED.getCode().equals(filing.getStatus())) {
            throw new BusinessException("备案件已是失效状态");
        }
        filing.setStatus(PriceFilingStatusEnum.EXPIRED.getCode());
        filing.setExpireTime(TimeUtil.nowSeconds());
        if (TextUtil.hasText(remark)) {
            filing.setRemark(remark);
        }
        filingMapper.updateById(filing);
        log.info("备案件失效：{} 原因={}", filing.getFilingNo(), remark);
    }

    private BizPriceFiling loadForUpdate(Long id) {
        BizPriceFiling filing = filingMapper.selectById(id);
        if (Objects.isNull(filing)) {
            throw new BusinessException("备案件不存在或已删除");
        }
        return filing;
    }

    /**
     * 统计 [start, end] 内的工作日数（含首尾，周六周日不计；不考虑法定节假日调休，需要更严时接节假日表）
     */
    private int countWorkdays(LocalDate start, LocalDate end) {
        int days = 0;
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            DayOfWeek dow = d.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                days++;
            }
        }
        return days;
    }

    private PriceFilingVO toVO(BizPriceFiling filing) {
        PriceFilingVO vo = new PriceFilingVO();
        BeanUtils.copyProperties(filing, vo);
        vo.setStatusDesc(PriceFilingStatusEnum.getLabelOrUnknown(filing.getStatus()));
        vo.setPriceTypeDesc(PriceTypeEnum.getLabelOrUnknown(filing.getPriceType()));
        vo.setReviewStatusDesc(PriceFilingReviewStatusEnum.getLabelOrUnknown(filing.getReviewStatus()));
        vo.setSubjectTypeDesc(Objects.isNull(filing.getSubjectType()) ? ""
                : (SUBJECT_TREATMENT == filing.getSubjectType() ? "诊疗项目" : "体检套餐"));
        if (Objects.nonNull(filing.getPrice()) && Objects.nonNull(filing.getCostAmount())
                && filing.getPrice().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal margin = filing.getPrice().subtract(filing.getCostAmount())
                    .divide(filing.getPrice(), 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);
            vo.setMarginRate(margin.toPlainString() + "%");
        }
        return vo;
    }
}