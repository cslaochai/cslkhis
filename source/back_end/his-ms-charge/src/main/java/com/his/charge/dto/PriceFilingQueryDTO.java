package com.his.charge.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 市场调节价备案件查询入参。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PriceFilingQueryDTO extends PageParam {

    /**
     * 标的类型，空 = 全部
     */
    private Integer subjectType;

    /**
     * 标的编码/名称/备案件号 模糊
     */
    private String keyword;

    /**
     * 状态，空 = 全部
     */
    private Integer status;
}