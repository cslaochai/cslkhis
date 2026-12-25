package com.his.charge.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * 医保对账差异台账分页查询入参。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class InsuranceReconcileDiffPageQueryDTO extends PageParam implements Serializable {

    /**
     * 账期日（yyyy-MM-dd）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate billDate;

    /**
     * 处理状态（0-待处理 1-已补传 2-已冲正 3-无需处理 4-已消除）
     */
    private Integer handleStatus;

    /**
     * 结算账单号（模糊）
     */
    private String settleNo;

    /**
     * 差异类型（1-本地有医保侧无 2-金额不符 3-医保侧多出 4-总账与明细不符）
     */
    private Integer diffType;
}
