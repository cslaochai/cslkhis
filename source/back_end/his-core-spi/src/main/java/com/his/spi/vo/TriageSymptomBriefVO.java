package com.his.spi.vo;

import lombok.Data;

/**
 * 常见症状快捷标签（导诊词表里可一键填入的高频主诉）。
 *
 * <p>急症词不进这个清单：急症是命中后的红色提示，不该被当成普通症状让窗口人员点着玩。
 */
@Data
public class TriageSymptomBriefVO {

    /**
     * 症状编码
     */
    private String symptomCode;

    /**
     * 症状名称
     */
    private String symptomName;
}
