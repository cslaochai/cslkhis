package com.his.outpatient.dto;

import com.his.common.base.PageParam;
import com.his.common.validation.AllowedValues;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 急诊交班台账分页查询入参
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class EmergencyHandoverPageQueryDTO extends PageParam {

    /**
     * 科室（可选）
     */
    private Long deptId;

    /**
     * 关键字（模糊匹配：交班单号 / 交出人 / 接班人 / 急诊号与患者名所在的明细）
     */
    private String keyword;

    /**
     * 交班类型（0-班次交班 1-班内过户；不传 = 两种都看）
     */
    @AllowedValues(values = {"0", "1"}, message = "交班类型不合法")
    private Integer handoverType;
}
