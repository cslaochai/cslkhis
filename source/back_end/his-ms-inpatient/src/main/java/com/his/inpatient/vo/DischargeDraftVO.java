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

    private List<DischargeCriteriaItemVO> items;

    /** 预判结论：1-符合 2-不符合 3-需人工/上级确认 */
    private Integer suggestedConclusion;

    private String summary;
}
