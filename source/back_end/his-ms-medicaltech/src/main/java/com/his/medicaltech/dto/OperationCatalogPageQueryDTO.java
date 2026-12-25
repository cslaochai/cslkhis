package com.his.medicaltech.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 手术分级目录分页查询入参
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OperationCatalogPageQueryDTO extends PageParam {

    /**
     * 术式编码（模糊）
     */
    private String itemCode;

    /**
     * 术式名称（模糊）
     */
    private String itemName;

    /**
     * 手术级别（1-一级 2-二级 3-三级 4-四级，为空不限）
     */
    private Integer operationLevel;

    /**
     * 主责科室ID（为空不限）
     */
    private Long deptId;

    /**
     * 是否限制类技术（1-是 0-否，为空不限）
     */
    private Integer isLimitedTech;

    /**
     * 状态（1-启用 0-停用，为空不限）
     */
    private Integer status;
}
