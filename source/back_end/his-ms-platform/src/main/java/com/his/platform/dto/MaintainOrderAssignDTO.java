package com.his.platform.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 派工：把若干条计划派给一个执行人（设备科工程师 / 原厂 / 第三方工程师）。
 */
@Data
public class MaintainOrderAssignDTO implements Serializable {

    @NotEmpty(message = "请至少选择一条计划")
    private List<Long> planIds;

    /** 执行人（原厂/第三方写厂家工程师姓名，自修写设备科工程师姓名） */
    private String handlerName;

    /**
     * 责任方（1-原厂保修 2-第三方维保 3-自修）；不传沿用计划上的责任方
     */
    @AllowedValues(values = {"1", "2", "3"}, message = "责任方取值不合法")
    private Integer responsible;
}
