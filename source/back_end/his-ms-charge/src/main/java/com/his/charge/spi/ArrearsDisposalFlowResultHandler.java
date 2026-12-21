package com.his.charge.spi;

import com.his.charge.constant.ChargeFlowConst;
import com.his.charge.mapper.BizArrearsDisposalMapper;
import com.his.common.enums.ArrearsDisposalStatusEnum;
import com.his.common.enums.FlowInstanceStatusEnum;
import com.his.common.util.TextUtil;
import com.his.spi.dto.FlowFinishedDTO;
import com.his.spi.service.FlowResultHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 欠费处置审批结果回写。
 *
 * <p>只注入本模块 mapper（端口实现必须是叶子），不反调工作流、不注入编排服务。
 * <p>通过 → 1-待审批 推进 2-待核销（财务科之后在欠费管控页点「核销落账」）；驳回 → 4-已驳回。
 * <p>注意：审批通过**不等于**金额已经落账，欠费口径只在 apply_status=3 时才扣减。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArrearsDisposalFlowResultHandler implements FlowResultHandler {

    /** audit_opinion 列宽 */
    private static final int W_AUDIT_OPINION = 500;

    private final BizArrearsDisposalMapper bizArrearsDisposalMapper;

    @Override
    public String bizType() {
        return ChargeFlowConst.ARREARS_DISPOSAL;
    }

    @Override
    public void onFinished(FlowFinishedDTO result) {
        Long disposalId = parseDisposalId(result.getBusinessId());
        if (disposalId == null) {
            log.warn("[欠费处置审批] 业务单据ID非法，跳过回写：{}", result.getBusinessId());
            return;
        }
        boolean approved = Objects.equals(FlowInstanceStatusEnum.APPROVED.getCode(), result.getFlowStatus());
        Integer applyStatus = approved
                ? ArrearsDisposalStatusEnum.PENDING_WRITE_OFF.getCode()
                : ArrearsDisposalStatusEnum.REJECTED.getCode();
        String operator = TextUtil.hasText(result.getOperatorName()) ? result.getOperatorName() : "审批人";
        String opinion = TextUtil.hasText(result.getMessage())
                ? TextUtil.cut(result.getMessage().trim(), W_AUDIT_OPINION) : null;
        int rows = bizArrearsDisposalMapper.markAuditResult(disposalId, applyStatus, operator, opinion);
        if (rows == 0) {
            log.info("[欠费处置审批] 申请单 {} 当前不在待审批状态，回写跳过（flowStatus={}）",
                    disposalId, result.getFlowStatus());
        }
    }

    private Long parseDisposalId(String businessId) {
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
