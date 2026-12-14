package com.his.spi.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 业务单据启动审批流程的入参。
 * <p>由业务模块构造，交给工作流端口执行；发起人原则上取单据创建人，
 * 这样「发起人不能审批自己发起的流程」这条内控才成立。
 */
@Data
public class FlowStartRequestDTO implements Serializable {

    /** 流程编码（sys_flow_definition.flow_code） */
    private String flowCode;

    /** 业务类型（写入实例，流程结束时按它找回调处理器） */
    private String bizType;

    /** 业务单据ID */
    private String businessId;

    /** 流程变量 JSON：给网关条件判断用，如 {"totalAmount":52000.00} */
    private String variableJson;

    /** 发起人ID（工号）；为空则取当前登录人 */
    private Long startedByUserId;

    /** 发起人姓名 */
    private String startedByName;
}