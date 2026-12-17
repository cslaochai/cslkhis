package com.his.clinical.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 不入径登记分页查询入参（noEnrollListPage 为 POST）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class NoEnrollPageQueryDTO extends PageParam implements Serializable {

    /**
     * 入院科室ID
     */
    private Long deptId;

    /**
     * 原因类型（1-不符合准入标准 2-患者拒绝 3-合并症/禁忌 4-费用/经济原因 5-其他）
     */
    private Integer reasonType;

    /**
     * 患者姓名/患者编号/入院号模糊
     */
    private String keyword;
}