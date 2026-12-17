package com.his.charge.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * DRG 组权重分页查询入参（POST /report/drg/weight/listPage）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DrgWeightPageQueryDTO extends PageParam implements Serializable {

    /**
     * 分组方案版本，不传取当前默认版本
     */
    private String version;

    /**
     * 关键字：DRG 编码 / 组名称 / ADRG 编码 / MDC 编码 模糊匹配
     */
    private String keyword;

    /**
     * 行类型过滤（0-正常入组 1-QY 歧义组 2-未入组占位），不传查全部
     */
    private Integer rowKind;
}