package com.his.clinical.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 不入径登记入参（一次住院一条；同一住院重复提交按已有记录更新原因）。
 */
@Data
public class NoEnrollUpsertDTO implements Serializable {

    /**
     * 入院ID
     */
    @NotNull(message = "入院ID不能为空")
    private Long admissionId;

    /**
     * 不入径原因类型（1-不符合准入标准 2-患者拒绝 3-合并症/禁忌 4-费用/经济原因 5-其他）
     */
    @NotNull(message = "不入径原因类型不能为空")
    @AllowedValues(values = {"1", "2", "3", "4", "5"}, message = "不入径原因类型不合法")
    private Integer reasonType;

    /**
     * 原因说明（超长由服务端截到列宽落库）
     */
    private String reason;
}