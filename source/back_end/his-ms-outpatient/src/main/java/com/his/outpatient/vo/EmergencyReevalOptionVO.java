package com.his.outpatient.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 急诊复评表单的下拉候选（码值 + 文案）
 * <p>文案与码值同源分诊级别枚举 / 意识状态枚举，前端只渲染、不自建映射。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class EmergencyReevalOptionVO {

    /**
     * 码值
     */
    private Integer code;

    /**
     * 文案
     */
    private String label;
}
