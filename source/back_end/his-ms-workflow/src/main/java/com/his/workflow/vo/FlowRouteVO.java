package com.his.workflow.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 审批路径出参：一条单据从发起到结束会经过哪些节点、现在停在哪、下一步交给谁。
 *
 * <p>为什么要这条接口：统一待办里审批人只看到「当前节点：药事复核（药师）」，既不知道前面是谁批过的，
 * 也不知道签完字会不会到自己上级那里——他没法判断该不该批。审批路径必须和单据本身一起给出来。
 */
@Data
public class FlowRouteVO implements Serializable {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long instanceId;

    private String flowCode;

    private String flowName;

    private String businessId;

    /**
     * 实例状态：RUNNING/APPROVED/REJECTED/CANCELED
     */
    private String flowStatus;

    private String statusLabel;

    private String currentNodeCode;

    private String currentNodeName;

    /**
     * 下一步节点名：流程已结束时为 null。
     */
    private String nextNodeName;

    /**
     * 下一步可办人（姓名，逗号分隔）：条件分支未命中时为空——那是「按金额/风险分档，可能不经过」，
     * 前端据此显示「视条件而定」，别硬编一个名字上去。
     */
    private String nextHandlers;

    /**
     * 本次签字后流程即结束（后面没有审批节点）。与「流程已结束」不同：那看 statusLabel。
     */
    private Boolean endingAfterSubmit;

    private List<FlowRouteStepVO> steps;
}
