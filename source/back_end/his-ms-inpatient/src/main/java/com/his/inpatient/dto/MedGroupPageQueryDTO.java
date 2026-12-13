package com.his.inpatient.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 医疗组分页查询入参
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MedGroupPageQueryDTO extends PageParam implements Serializable {

    /**
     * 病区ID
     */
    private Long wardId;

    /**
     * 科室ID
     */
    private Long deptId;

    /**
     * 关键字（组编码/组名称/主诊医师姓名）
     */
    private String keyword;

    /**
     * 状态（1-启用 0-停用）
     */
    private Integer status;
}