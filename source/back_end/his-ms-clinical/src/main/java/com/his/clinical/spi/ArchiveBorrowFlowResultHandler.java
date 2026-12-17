package com.his.clinical.spi;

import com.his.clinical.constant.ClinicalFlowConst;
import com.his.clinical.entity.BizArchiveBorrow;
import com.his.clinical.mapper.BizArchiveBorrowMapper;
import com.his.common.enums.BorrowStatusEnum;
import com.his.common.enums.BorrowTypeEnum;
import com.his.common.enums.FlowInstanceStatusEnum;
import com.his.common.util.TextUtil;
import com.his.spi.dto.FlowFinishedDTO;
import com.his.spi.service.FlowResultHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 病案借阅/复印审批结果回写。
 * <p>只注入本模块 mapper（端口实现必须是叶子）：工作流侧按 bizType 分发到本类，本类不反调工作流。
 * <p>通过 → 待审核 推进 2-已借出（借阅，记借出时间）/ 5-已复印（复印）；驳回 → 4-已拒绝，驳回意见落 audit_remark。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArchiveBorrowFlowResultHandler implements FlowResultHandler {

    private final BizArchiveBorrowMapper bizArchiveBorrowMapper;

    @Override
    public String bizType() {
        return ClinicalFlowConst.ARCHIVE_BORROW;
    }

    @Override
    public void onFinished(FlowFinishedDTO result) {
        Long borrowId = parseBorrowId(result.getBusinessId());
        if (borrowId == null) {
            log.warn("[病案借阅审批] 业务单据ID非法，跳过回写：{}", result.getBusinessId());
            return;
        }
        BizArchiveBorrow borrow = bizArchiveBorrowMapper.selectById(borrowId);
        if (borrow == null || !Objects.equals(borrow.getDelFlag(), 0)) {
            log.info("[病案借阅审批] 借阅单 {} 不存在或已删除，回写跳过", borrowId);
            return;
        }
        boolean approved = Objects.equals(FlowInstanceStatusEnum.APPROVED.getCode(), result.getFlowStatus());
        Integer targetStatus;
        if (approved) {
            targetStatus = Objects.equals(BorrowTypeEnum.BORROW.getCode(), borrow.getBorrowType())
                    ? BorrowStatusEnum.LENT.getCode()
                    : BorrowStatusEnum.COPIED.getCode();
        } else {
            targetStatus = BorrowStatusEnum.REJECTED.getCode();
        }
        String operator = TextUtil.hasText(result.getOperatorName()) ? result.getOperatorName() : "审批人";
        String remark = TextUtil.hasText(result.getMessage()) ? TextUtil.cut(result.getMessage().trim(), 500) : null;
        int rows = bizArchiveBorrowMapper.markAuditResult(borrowId, targetStatus, result.getOperatorId(), operator, remark);
        if (rows == 0) {
            log.info("[病案借阅审批] 借阅单 {} 当前不在待审核状态，回写跳过（flowStatus={}）", borrowId, result.getFlowStatus());
        }
    }

    private Long parseBorrowId(String businessId) {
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