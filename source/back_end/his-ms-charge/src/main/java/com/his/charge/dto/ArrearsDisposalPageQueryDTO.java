package com.his.charge.dto;

import com.his.common.base.PageParam;
import com.his.common.validation.AllowedValues;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 欠费处置申请分页查询入参。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ArrearsDisposalPageQueryDTO extends PageParam {

    /**
     * 患者姓名 / 患者号 / 住院号模糊
     */
    private String keyword;

    /**
     * 申请状态（1-待审批 2-待核销 3-已核销 4-已驳回 5-已作废），不传即全部
     */
    @AllowedValues(values = {"1", "2", "3", "4", "5"}, message = "申请状态取值不合法")
    private Integer applyStatus;
}
