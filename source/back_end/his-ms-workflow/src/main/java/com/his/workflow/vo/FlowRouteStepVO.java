package com.his.workflow.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 审批路径上的一个节点：谁办过、谁在办、谁会办。
 *
 * <p>审批人打开待办只能看到「当前节点：药事复核」，看不到自己这一步在流程里的位置，也不知道签完字交给谁——
 * 这张 VO 就是补这件事：一次给全路径，已办带人和时间，未到的节点带候选人。
 */
@Data
public class FlowRouteStepVO implements Serializable {

    private String nodeCode;

    private String nodeName;

    private Integer nodeType;

    private String nodeTypeLabel;

    /**
     * 节点状态：FINISHED-已办 / CURRENT-当前待办 / WAITING-待处理 / UNREACHED-未到达（流程已终止）
     */
    private String state;

    private String stateLabel;

    /**
     * 已办人姓名：仅 FINISHED 有值，取流转轨迹里的签字人。
     */
    private String approverName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime handleTime;

    /**
     * 审批意见 / 驳回理由：仅 FINISHED 有值。
     */
    private String message;

    /**
     * 候选处理人（姓名，逗号分隔、最多 5 个）：仅 CURRENT/WAITING 的审批节点有值，
     * 按节点的 permission_flag 实时解析，岗位换人后这里跟着变。
     */
    private String expectedHandlers;
}
