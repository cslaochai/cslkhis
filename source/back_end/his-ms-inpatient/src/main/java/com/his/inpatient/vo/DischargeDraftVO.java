package com.his.inpatient.vo;

import lombok.Data;

import java.util.List;

/**
 * 出院评估草稿：逐项结果 + 系统预判结论（医生可改，签名后才作数）。
 */
@Data
public class DischargeDraftVO {

    private Long admissionId;

    private String diseaseCode;

    /**
     * true = 该病种未配置专项出院标准，items 是通用评估清单（全部人工项）。
     * 专项项与通用项不要混着看：专项项带「系统取值」，通用项只能靠医师确认。
     */
    private Boolean generic;

    private List<DischargeCriteriaItemVO> items;

    /** 预判结论：1-符合 2-不符合 3-需人工/上级确认 */
    private Integer suggestedConclusion;

    private String summary;
}
