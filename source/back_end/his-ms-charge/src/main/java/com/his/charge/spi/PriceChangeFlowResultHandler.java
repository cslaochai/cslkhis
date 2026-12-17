package com.his.charge.spi;

import com.his.charge.constant.ChargeFlowConst;
import com.his.charge.entity.BizPriceFloatApply;
import com.his.charge.entity.SysPriceChangeHistory;
import com.his.charge.mapper.BizPriceFloatApplyMapper;
import com.his.charge.mapper.PriceMapper;
import com.his.charge.mapper.SysPriceChangeHistoryMapper;
import com.his.charge.vo.PriceItemVO;
import com.his.common.enums.FlowInstanceStatusEnum;
import com.his.common.enums.PriceFloatStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.spi.dto.FlowFinishedDTO;
import com.his.spi.service.FlowResultHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * 调价单审批结果回写。
 * <p>只注入本模块 mapper（端口实现必须是叶子）：工作流侧按 bizType 分发到本类，本类不反调工作流。
 * <p>通过 → 回写执行价并写调价历史；驳回 → 只改单据状态，价格不动。审批动作在统一待办完成，
 * 财务科负责人初审，幅度超过阈值再由院领导终审。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PriceChangeFlowResultHandler implements FlowResultHandler {

    /** 审批意见列宽（approve_opinion varchar(500)）：超长直接截断 */
    private static final int OPINION_MAX_LENGTH = 500;
    private static final int CHANGE_TYPE_DIRECT = 0;
    private static final int CHANGE_TYPE_FLOAT = 1;

    private final BizPriceFloatApplyMapper floatApplyMapper;
    private final PriceMapper priceMapper;
    private final SysPriceChangeHistoryMapper priceChangeHistoryMapper;

    @Override
    public String bizType() {
        return ChargeFlowConst.PRICE_CHANGE_APPROVAL;
    }

    @Override
    public void onFinished(FlowFinishedDTO result) {
        Long applyId = parseApplyId(result.getBusinessId());
        if (applyId == null) {
            log.warn("[调价审批] 业务单据ID非法，跳过回写：{}", result.getBusinessId());
            return;
        }
        BizPriceFloatApply apply = floatApplyMapper.selectById(applyId);
        if (apply == null || !PriceFloatStatusEnum.PENDING.getCode().equals(apply.getStatus())) {
            log.info("[调价审批] 单据 {} 当前不在待审批状态，回写跳过（flowStatus={}）",
                    applyId, result.getFlowStatus());
            return;
        }
        boolean approved = Objects.equals(FlowInstanceStatusEnum.APPROVED.getCode(), result.getFlowStatus());
        String opinion = clipOpinion(result.getMessage());
        apply.setApproveById(result.getOperatorId());
        apply.setApproveBy(TextUtil.hasText(result.getOperatorName()) ? result.getOperatorName() : null);
        apply.setApproveTime(TimeUtil.nowSeconds());
        apply.setApproveOpinion(opinion);

        if (!approved) {
            if (!TextUtil.hasText(opinion)) {
                apply.setApproveOpinion("审批驳回");
            }
            apply.setStatus(PriceFloatStatusEnum.REJECTED.getCode());
            floatApplyMapper.updateById(apply);
            log.info("[调价审批] 驳回：{} 意见={}", apply.getApplyNo(), apply.getApproveOpinion());
            return;
        }

        PriceItemVO item = loadItem(apply.getItemType(), apply.getItemId());
        if (Objects.isNull(item)) {
            throw new BusinessException("项目已删除，无法执行调价");
        }
        // 区间浮动：终审通过前用当前基准价复核一次（审批期间省文件可能已改）
        if (Integer.valueOf(CHANGE_TYPE_FLOAT).equals(apply.getChangeType())) {
            BigDecimal currentBase = Objects.isNull(item.getBasePrice()) ? item.getPrice() : item.getBasePrice();
            if (Objects.isNull(currentBase) || currentBase.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException("项目基准价缺失，请驳回后重新申报");
            }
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
        history.setOperatorId(result.getOperatorId());
        history.setOperatorName(apply.getApproveBy());
        history.setChangeTime(TimeUtil.nowSeconds());
        priceChangeHistoryMapper.insert(history);

        apply.setStatus(PriceFloatStatusEnum.APPROVED.getCode());
        apply.setEffectiveTime(TimeUtil.nowSeconds());
        floatApplyMapper.updateById(apply);
        log.info("[调价审批] 通过：{} {} {} -> {}", apply.getApplyNo(), apply.getItemName(),
                history.getOldPrice(), apply.getApplyPrice());
    }

    private PriceItemVO loadItem(String itemType, Long itemId) {
        return switch (itemType) {
            case "DRUG" -> priceMapper.selectDrugById(itemId);
            case "CONSUMABLE" -> priceMapper.selectConsumableById(itemId);
            case "INSPECTION" -> priceMapper.selectInspectionById(itemId);
            case "LABORATORY" -> priceMapper.selectLaboratoryById(itemId);
            default -> priceMapper.selectTreatmentById(itemId);
        };
    }

    private int updatePrice(String itemType, Long itemId, BigDecimal newPrice) {
        return switch (itemType) {
            case "DRUG" -> priceMapper.updateDrugPrice(itemId, newPrice);
            case "CONSUMABLE" -> priceMapper.updateConsumablePrice(itemId, newPrice);
            case "INSPECTION" -> priceMapper.updateInspectionPrice(itemId, newPrice);
            case "LABORATORY" -> priceMapper.updateLaboratoryPrice(itemId, newPrice);
            default -> priceMapper.updateTreatmentPrice(itemId, newPrice);
        };
    }

    private BigDecimal defaultRate(BigDecimal rate) {
        return Objects.isNull(rate) ? BigDecimal.ONE : rate;
    }

    private Long parseApplyId(String businessId) {
        if (businessId == null || businessId.isBlank() || businessId.length() > 19) {
            return null;
        }
        try {
            return Long.valueOf(businessId.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String clipOpinion(String opinion) {
        if (!TextUtil.hasText(opinion)) {
            return null;
        }
        String text = opinion.trim();
        return text.length() <= OPINION_MAX_LENGTH ? text : text.substring(0, OPINION_MAX_LENGTH);
    }
}