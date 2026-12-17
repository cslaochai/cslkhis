package com.his.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 生成年度维保计划：按在用设备 + 维保周期排到下一年度。
 */
@Data
public class MaintainPlanGenerateDTO implements Serializable {

    /** 计划年度（生成哪一年的计划） */
    @NotNull(message = "计划年度不能为空")
    @Min(value = 2000, message = "计划年度取值不合法")
    @Max(value = 2100, message = "计划年度取值不合法")
    private Integer planYear;

    /** 只生成某个科室（不传=全院在用设备） */
    private Long deptId;

    /**
     * 是否覆盖已存在的计划行：true 时先作废该年度未派工的旧计划再重建。
     * 已完成/已派工的旧计划永远不覆盖，避免抹掉在办的事。
     */
    private Boolean rebuild;
}
