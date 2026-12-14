package com.his.spi.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 流程实例结束（通过/驳回）的结果，回传给业务模块落业务状态。
 * <p>撤回（CANCELED）不回调：那是业务侧主动终止，业务已经知道结果。
 */
@Data
public class FlowFinishedDTO implements Serializable {

    /** 流程编码 */
    private String flowCode;

    /** 业务类型，与启动时写入的一致 */
    private String bizType;

    /** 业务单据ID */
    private String businessId;

    /** 实例终态（APPROVED / REJECTED） */
    private String flowStatus;

    /** 最后操作的审批人ID（工号） */
    private Long operatorId;

    /** 最后操作的审批人姓名 */
    private String operatorName;

    /** 审批意见 */
    private String message;
}