package com.his.charge.spi;

import com.his.charge.constant.ChargeFlowConst;
import com.his.charge.mapper.BizRefundApplyMapper;
import com.his.common.enums.FlowInstanceStatusEnum;
import com.his.common.enums.RefundApplyStatusEnum;
import com.his.common.util.TextUtil;
import com.his.spi.dto.FlowFinishedDTO;
import com.his.spi.service.FlowResultHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 退费申请审批结果回写。
 * <p>只注入本模块 mapper（端口实现必须是叶子）：工作流侧按 bizType 分发到本类，本类不反调工作流。
 * <p>通过 → 1-待审核 推进 2-审核通过（之后收费处才能点「执行退费」）；驳回 → 3-审核驳回。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RefundApplyFlowResultHandler implements FlowResultHandler {

    private final BizRefundApplyMapper bizRefundApplyMapper;

    @Override
    public String bizType() {
        return ChargeFlowConst.REFUND_APPLY;
    }

    @Override
    public void onFinished(FlowFinishedDTO result) {
        Long applyId = parseApplyId(result.getBusinessId());
        if (applyId == null) {
            log.warn("[退费审批] 业务单据ID非法，跳过回写：{}", result.getBusinessId());
            return;
        }
        boolean approved = Objects.equals(FlowInstanceStatusEnum.APPROVED.getCode(), result.getFlowStatus());
        Integer applyStatus = approved
                ? RefundApplyStatusEnum.AUDIT_PASSED.getCode()
                : RefundApplyStatusEnum.AUDIT_REJECTED.getCode();
        String operator = TextUtil.hasText(result.getOperatorName()) ? result.getOperatorName() : "审批人";
        String remark = TextUtil.hasText(result.getMessage()) ? TextUtil.cut(result.getMessage().trim(), 500) : null;
        int rows = bizRefundApplyMapper.markAuditResult(applyId, applyStatus, result.getOperatorId(), operator, remark);
        if (rows == 0) {
            log.info("[退费审批] 申请单 {} 当前不在待审核状态，回写跳过（flowStatus={}）", applyId, result.getFlowStatus());
        }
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
}