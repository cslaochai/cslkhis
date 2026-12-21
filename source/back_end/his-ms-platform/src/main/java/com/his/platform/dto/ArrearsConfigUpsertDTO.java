package com.his.platform.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 住院欠费管控参数 upsert DTO（sys_config：charge.arrears.* 键）。
 *
 * <p>阈值进「参数设置」而不是散在收费页：欠费多少算欠、到多少停费，是全院判定口径，
 * 改一次等于改所有病区的提醒与拦截结果，必须与其它参数一样留变更原因。
 */
@Data
public class ArrearsConfigUpsertDTO {

    @NotNull(message = "欠费预警线不能为空")
    @DecimalMin(value = "0", message = "欠费预警线不能为负数")
    private BigDecimal warnLine;

    @NotNull(message = "欠费停费线不能为空")
    @DecimalMin(value = "0", message = "欠费停费线不能为负数")
    private BigDecimal stopLine;

    @NotNull(message = "停费管控开关不能为空")
    @AllowedValues(values = {"1", "0"}, message = "停费管控开关取值不合法")
    private Integer stopEnabled;

    /**
     * 绿色通道免停费（1-开 0-关）：胸痛/卒中/创伤中心患者住院期间不停费、不催缴
     */
    @NotNull(message = "绿色通道免停费开关不能为空")
    @AllowedValues(values = {"1", "0"}, message = "绿色通道免停费开关取值不合法")
    private Integer greenChannelExempt;

    /** 变更原因（审计登记用，不落 sys_config；只写 sys_field_change_log.remark） */
    private String reason;
}
