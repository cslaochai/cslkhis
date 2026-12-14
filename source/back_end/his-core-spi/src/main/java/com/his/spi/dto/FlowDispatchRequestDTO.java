package com.his.spi.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 一句话文本走流程（患者端咨询等场景）：固定流程编码，文本进流程变量供 AI 节点使用。
 * <p>与 {@link FlowStartRequestDTO} 的区别：那个是「单据发起审批」，这个是「文本进流程拿回答」。
 */
@Data
public class FlowDispatchRequestDTO implements Serializable {

    /** 流程编码（sys_flow_definition.flow_code） */
    private String flowCode;

    /** 患者/用户原话 */
    private String text;

    /** 入口渠道（MINIAPP/CONSOLE…），审计用 */
    private String channel;

    /** 业务类型（写入实例，流程结束时按它找回调处理器，可为空） */
    private String bizType;

    /** 业务单据ID（如患者ID），可空 */
    private String businessId;

    /** 发起人ID；为空取当前登录人 */
    private Long startedByUserId;

    /** 发起人姓名 */
    private String startedByName;
}