package com.his.clinical.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 慢病应报候选（门诊病历）查询入参
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PublicHealthCandidateQueryDTO extends PageParam {

    /**
     * 患者姓名 / 患者号 / 诊断 模糊
     */
    private String keyword;
}
