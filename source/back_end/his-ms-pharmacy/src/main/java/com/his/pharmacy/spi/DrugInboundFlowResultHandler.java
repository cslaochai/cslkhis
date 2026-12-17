package com.his.pharmacy.spi;

import com.his.common.enums.FlowInstanceStatusEnum;
import com.his.common.util.TextUtil;
import com.his.pharmacy.constant.PharmacyFlowConst;
import com.his.pharmacy.mapper.BizDrugInboundMapper;
import com.his.spi.dto.FlowFinishedDTO;
import com.his.spi.service.FlowResultHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 药品入库单审批结果回写。
 * <p>只注入本模块 mapper（端口实现必须是叶子）：工作流侧按 bizType 分发到本类，本类不反调工作流。
 * <p>通过 → 1-待审核 推进 2-已审核（之后才允许点「入库」）；驳回 → 1-待审核 落 4-已取消，
 * 原因记「审批驳回：<意见>」，制单人可重新提交。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DrugInboundFlowResultHandler implements FlowResultHandler {

    private final BizDrugInboundMapper bizDrugInboundMapper;

    @Override
    public String bizType() {
        return PharmacyFlowConst.DRUG_INBOUND;
    }

    @Override
    public void onFinished(FlowFinishedDTO result) {
        Long inboundId = parseInboundId(result.getBusinessId());
        if (inboundId == null) {
            log.warn("[入库审核] 业务单据ID非法，跳过回写：{}", result.getBusinessId());
            return;
        }
        String operator = TextUtil.hasText(result.getOperatorName()) ? result.getOperatorName() : "审批人";
        int rows;
        if (Objects.equals(FlowInstanceStatusEnum.APPROVED.getCode(), result.getFlowStatus())) {
            rows = bizDrugInboundMapper.markAudited(inboundId, operator);
        } else {
            String message = TextUtil.hasText(result.getMessage()) ? result.getMessage().trim() : "";
            String reason = PharmacyFlowConst.INBOUND_REJECT_REASON_PREFIX + (message.isEmpty() ? "审批未通过" : message);
            rows = bizDrugInboundMapper.markRejected(inboundId, operator, reason);
        }
        if (rows == 0) {
            log.info("[入库审核] 入库单 {} 当前不在待审核状态，回写跳过（flowStatus={}）", inboundId, result.getFlowStatus());
        }
    }

    private Long parseInboundId(String businessId) {
        if (businessId == null || businessId.isBlank() || businessId.length() > 19) {
            return null;
        }
        try {
            return Long.valueOf(businessId.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}