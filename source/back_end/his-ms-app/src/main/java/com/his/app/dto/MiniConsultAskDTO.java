package com.his.app.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 患者端「智能问答」一句话提问。
 */
@Data
public class MiniConsultAskDTO implements Serializable {

    /** 患者原话；长度与流程变量容量对齐，不放任超长文本进 AI */
    @NotBlank(message = "请描述您想咨询的问题")
    @Size(max = 500, message = "一次最多 500 字，请简要描述")
    private String text;

    /** 当前就诊人ID（只做链路留痕，不参与鉴权；为空则不记） */
    private String patientId;
}