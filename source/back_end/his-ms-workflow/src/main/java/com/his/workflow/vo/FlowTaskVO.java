package com.his.workflow.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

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
}
