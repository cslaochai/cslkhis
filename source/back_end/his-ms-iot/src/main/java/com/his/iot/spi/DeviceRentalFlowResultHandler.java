package com.his.iot.spi;

import com.his.common.enums.DeviceRentalOrderStatusEnum;
import com.his.common.enums.FlowInstanceStatusEnum;
import com.his.common.util.TextUtil;
import com.his.iot.constant.IotFlowConst;
import com.his.iot.mapper.IotDeviceRentalOrderMapper;
import com.his.spi.dto.FlowFinishedDTO;
import com.his.spi.service.FlowResultHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 设备租借审批结果回写。
 * <p>只注入本模块 mapper（端口实现必须是叶子）：工作流侧按 bizType 分发到本类，本类不反调工作流。
 * <p>通过 → 待审批 推进 2-待发放；驳回 → 7-已驳回，审批人与审批意见落 approve_by / approve_remark。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeviceRentalFlowResultHandler implements FlowResultHandler {

    /**
     * 审批意见列宽（approve_remark varchar(500)）：超长直接截断，不抛异常
     */
    private static final int REMARK_MAX_LENGTH = 500;

    private final IotDeviceRentalOrderMapper iotDeviceRentalOrderMapper;

    @Override
    public String bizType() {
        return IotFlowConst.DEVICE_RENTAL;
    }

    @Override
    public void onFinished(FlowFinishedDTO result) {
        Long orderId = parseOrderId(result.getBusinessId());
        if (orderId == null) {
            log.warn("[设备租借审批] 业务单据ID非法，跳过回写：{}", result.getBusinessId());
            return;
        }
        boolean approved = Objects.equals(FlowInstanceStatusEnum.APPROVED.getCode(), result.getFlowStatus());
        Integer targetStatus = approved
                ? DeviceRentalOrderStatusEnum.PENDING_ISSUE.getCode()
                : DeviceRentalOrderStatusEnum.REJECTED.getCode();
        String operator = TextUtil.hasText(result.getOperatorName()) ? result.getOperatorName() : "审批人";
        String remark = TextUtil.hasText(result.getMessage())
                ? TextUtil.cut(result.getMessage().trim(), REMARK_MAX_LENGTH) : null;
        int rows = iotDeviceRentalOrderMapper.markApproveResult(orderId, targetStatus,
                result.getOperatorId(), operator, remark);
        if (rows == 0) {
            log.info("[设备租借审批] 申请单 {} 当前不在待审批状态，回写跳过（flowStatus={}）", orderId, result.getFlowStatus());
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