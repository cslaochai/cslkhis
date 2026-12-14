package com.his.pharmacy.spi;

import com.his.common.enums.FlowInstanceStatusEnum;
import com.his.pharmacy.constant.PharmacyFlowConst;
import com.his.pharmacy.mapper.BizPurchaseOrderMapper;
import com.his.spi.dto.FlowFinishedDTO;
import com.his.spi.service.FlowResultHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 采购订单审批结果回写。
 * <p>只注入本模块 mapper（端口实现必须是叶子）：工作流侧按 bizType 分发到本类，
 * 本类不反调工作流，方向单向。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PurchaseOrderFlowResultHandler implements FlowResultHandler {

    /** 审批状态：1-已通过 */
    private static final int APPROVED = 1;

    /** 审批状态：2-已驳回 */
    private static final int REJECTED = 2;

    private final BizPurchaseOrderMapper bizPurchaseOrderMapper;

    @Override
    public String bizType() {
        return PharmacyFlowConst.PURCHASE_ORDER;
    }

    @Override
    public void onFinished(FlowFinishedDTO result) {
        Long orderId = parseOrderId(result.getBusinessId());
        if (orderId == null) {
            log.warn("[采购审批] 业务单据ID非法，跳过回写：{}", result.getBusinessId());
            return;
        }
        int approvalStatus = Objects.equals(FlowInstanceStatusEnum.APPROVED.getCode(), result.getFlowStatus())
                ? APPROVED : REJECTED;
        // 条件更新（仅待审批可回写）：重复回调/并发回调不会把已入库的单子改回驳回
        int rows = bizPurchaseOrderMapper.markApprovalResult(orderId, approvalStatus,
                result.getOperatorId(), result.getOperatorName());
        if (rows == 0) {
            log.info("[采购审批] 采购单 {} 当前不在待审批状态，回写跳过（status={}）", orderId, approvalStatus);
        }
    }

    private Long parseOrderId(String businessId) {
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