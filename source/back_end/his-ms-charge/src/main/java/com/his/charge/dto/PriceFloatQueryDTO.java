package com.his.charge.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 浮动定价申请单查询入参。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PriceFloatQueryDTO extends PageParam {

    /**
     * 价表类型，空 = 全部
     */
    private String itemType;

    /**
     * 项目编码/名称/单号 模糊
     */
    private String keyword;

    /**
     * 状态，空 = 全部
     */
    private Integer status;
}