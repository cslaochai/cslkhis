package com.his.charge.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 调价单查询入参。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PriceFloatQueryDTO extends PageParam {

    /**
     * 价表类型，空 = 全部
     */
    private String itemType;

    /**
     * 单据类型：0-直接调价 1-区间浮动，空 = 全部
     */
    private Integer changeType;

    /**
     * 项目编码/名称/单号 模糊
     */
    private String keyword;

    /**
     * 状态，空 = 全部
     */
    private Integer status;
}