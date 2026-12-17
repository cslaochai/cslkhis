package com.his.patient.spi;

import com.his.common.enums.CheckupPackageReviewStatusEnum;
import com.his.common.enums.FlowInstanceStatusEnum;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.patient.constant.CheckupFlowConst;
import com.his.patient.mapper.SysCheckupPackageMapper;
import com.his.spi.dto.FlowFinishedDTO;
import com.his.spi.service.FlowResultHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 体检套餐定价审批结果回写。
 * <p>只注入本模块 mapper（端口实现必须是叶子）：工作流侧按 bizType 分发到本类，
 * 本类不反调工作流，方向单向。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckupPackageFlowResultHandler implements FlowResultHandler {

    /**
     * 审批意见列宽（approve_opinion varchar(500)）：超长直接截断，不抛异常
     */
    private static final int OPINION_MAX_LENGTH = 500;

    private final SysCheckupPackageMapper sysCheckupPackageMapper;

    @Override
    public String bizType() {
        return CheckupFlowConst.CHECKUP_PACKAGE_PRICE;
    }

    @Override
    public void onFinished(FlowFinishedDTO result) {
        Long packageId = parsePackageId(result.getBusinessId());
        if (packageId == null) {
            log.warn("[体检套餐定价审批] 业务单据ID非法，跳过回写：{}", result.getBusinessId());
            return;
        }
        boolean approved = Objects.equals(FlowInstanceStatusEnum.APPROVED.getCode(), result.getFlowStatus());
        int reviewStatus = approved
                ? CheckupPackageReviewStatusEnum.EFFECTIVE.getCode()
                : CheckupPackageReviewStatusEnum.REJECTED.getCode();
        String operatorName = TextUtil.hasText(result.getOperatorName()) ? result.getOperatorName() : null;
        int rows = sysCheckupPackageMapper.markReviewResult(packageId, reviewStatus, operatorName,
                TimeUtil.nowSeconds(), clipOpinion(result.getMessage()), operatorName);
        if (rows == 0) {
            log.info("[体检套餐定价审批] 套餐 {} 当前不在待审核状态，回写跳过", packageId);
        }
    }

    private Long parsePackageId(String businessId) {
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