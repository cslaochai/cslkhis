package com.his.outpatient.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 就诊科室指引入参：窗口人员/护士录入的患者主诉原话。
 *
 * <p>不设长度上限：主诉是自然语言，粘贴一段长描述被 400 拦下比截断更难解释（口径同 §3「原因/异常文本先截断」）。
 */
@Data
public class DeptSuggestDTO {

    /**
     * 主诉/症状描述
     */
    @NotBlank(message = "请输入主诉或症状")
    private String description;
}
