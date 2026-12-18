package com.his.workflow.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 待办出参。
 */
@Data
public class FlowTaskVO implements Serializable {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long taskId;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long instanceId;

    private String flowCode;

    private String flowName;

    private String businessId;

    private String nodeCode;

    private String nodeName;

    private Integer nodeType;

    private String taskStatus;

    private String statusLabel;

    /**
     * 处理人姓名（已办页签的「处理人」列）：即签字的那个人。
     */
    private String assigneeName;

    /**
     * 该节点全部候选处理人姓名（待办/我发起用）：assigneeName 是「取前 5 个 + 等 N 人」的一句话，
     * 列表里被列宽一截就只剩两个人名，看不出到底谁该办。这里给全名单，前端悬浮展示、催办也按这份名单说清送给谁。
     */
    private List<String> handlerNames;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /**
     * 处理时间（已办页签用）：取任务行更新时刻，待办状态为 null。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime handleTime;

    /**
     * 处理意见（已办页签用）：驳回理由/通过批注，待办状态为 null。
     */
    private String handleMessage;

    /**
     * 要求处理完成时间（待办页签「时限」列）：由节点处理时限算出，null 表示该节点不限时。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dueTime;

    /**
     * 最近一次催办时间：非空即说明这张单已经被催过，前端据此禁止重复催办。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime remindTime;
}
