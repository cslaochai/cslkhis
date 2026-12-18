package com.his.charge.spi;

import com.his.charge.constant.ChargeFlowConst;
import com.his.charge.entity.BizPriceFiling;
import com.his.charge.mapper.BizPriceFilingMapper;
import com.his.common.enums.FlowInstanceStatusEnum;
import com.his.common.enums.PriceFilingReviewStatusEnum;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.spi.dto.FlowFinishedDTO;
import com.his.spi.service.FlowResultHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 市场调节价备案复核结果回写。
 *
 * <p>只注入本模块 mapper（端口实现必须是叶子）：工作流侧按 bizType 分发到本类，本类不反调工作流。
 * 通过 → 复核状态置「复核通过」并留痕，此后才允许公示；驳回 → 置「复核驳回」并留意见，
 * 备案状态不动（仍是已备案），物价员改完可重新提交复核。
 *
 * <p>不碰价格：市场调节价的执行价由体检定价 / 调价单各自维护，本类只负责「这道关有没有过」。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PriceFilingFlowResultHandler implements FlowResultHandler {

    /** 复核意见列宽（review_opinion varchar(500)）：超长直接截断 */
    private static final int OPINION_MAX_LENGTH = 500;

    private final BizPriceFilingMapper filingMapper;

    @Override
    public String bizType() {
        return ChargeFlowConst.PRICE_FILING_REVIEW;
    }

    @Override
    public void onFinished(FlowFinishedDTO result) {
        Long filingId = parseId(result.getBusinessId());
        if (filingId == null) {
            log.warn("[备案复核] 业务单据ID非法，跳过回写：{}", result.getBusinessId());
            return;
        }
        BizPriceFiling filing = filingMapper.selectById(filingId);
        if (filing == null) {
            log.info("[备案复核] 备案件 {} 不存在或已删除，回写跳过", filingId);
            return;
        }
        if (!PriceFilingReviewStatusEnum.PENDING.getCode().equals(filing.getReviewStatus())) {
            log.info("[备案复核] 备案件 {} 当前不在待复核状态（reviewStatus={}），回写跳过",
                    filingId, filing.getReviewStatus());
            return;
        }

        boolean approved = Objects.equals(FlowInstanceStatusEnum.APPROVED.getCode(), result.getFlowStatus());
        String opinion = clipOpinion(result.getMessage());
        filing.setReviewById(result.getOperatorId());
        filing.setReviewBy(TextUtil.hasText(result.getOperatorName()) ? result.getOperatorName() : null);
        filing.setReviewTime(TimeUtil.nowSeconds());

        if (approved) {
            filing.setReviewStatus(PriceFilingReviewStatusEnum.APPROVED.getCode());
            filing.setReviewOpinion(TextUtil.hasText(opinion) ? opinion : null);
            log.info("[备案复核] 通过：{} {} 备案价 {} 元，复核人 {}",
                    filing.getFilingNo(), filing.getSubjectName(), filing.getPrice(), filing.getReviewBy());
        } else {
            filing.setReviewStatus(PriceFilingReviewStatusEnum.REJECTED.getCode());
            filing.setReviewOpinion(TextUtil.hasText(opinion) ? opinion : "复核驳回");
            log.info("[备案复核] 驳回：{} 意见={}", filing.getFilingNo(), filing.getReviewOpinion());
        }
        filingMapper.updateById(filing);
    }

    private Long parseId(String businessId) {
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
