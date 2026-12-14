package com.his.app.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.io.Serializable;

/**
 * 患者端「智能问答」的回答。
 */
@Data
public class MiniConsultAnswerVO implements Serializable {

    /** 流程实例ID（留痕用，前端不展示） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long instanceId;

    /** 回答正文（AI 不可用时给兜底文案，不会为空串） */
    private String answer;
}