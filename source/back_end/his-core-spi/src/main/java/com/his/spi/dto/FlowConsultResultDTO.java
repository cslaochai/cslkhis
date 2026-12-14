package com.his.spi.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 文本流程的执行结果：只回给前端「看得到的东西」，不外泄变量表。
 */
@Data
public class FlowConsultResultDTO implements Serializable {

    /** 流程实例ID */
    private Long instanceId;

    /** 流程编码 */
    private String flowCode;

    /** 流程名称 */
    private String flowName;

    /** 回答正文（AI 节点为空时为空白，调用方自行兜底） */
    private String answer;

    /** 实例状态文案（运行中 / 已通过 等） */
    private String statusLabel;
}