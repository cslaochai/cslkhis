package com.his.medicaltech.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 手术分级目录新增/修改入参
 */
@Data
public class OperationCatalogUpsertDTO {

    /**
     * 目录ID（新增为空，修改必填）
     */
    private Long id;

    /**
     * 术式编码（全院唯一；授权明细、手术申请单都按它对齐，建后不许改）
     */
    @NotBlank(message = "术式编码不能为空")
    @Size(max = 32, message = "术式编码不能超过 32 个字符")
    private String itemCode;

    /**
     * 术式名称
     */
    @NotBlank(message = "术式名称不能为空")
    @Size(max = 128, message = "术式名称不能超过 128 个字符")
    private String itemName;

    /**
     * 手术级别（1-一级 2-二级 3-三级 4-四级）。开单时以此为准，不允许申请单自行降级
     */
    @NotNull(message = "手术级别不能为空")
    @AllowedValues(values = {"1", "2", "3", "4"}, message = "手术级别不合法")
    private Integer operationLevel;

    /**
     * 主责科室ID（为空=全院通用术式）
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /**
     * 可开展科室ID列表（逗号分隔；空=全院通用）
     */
    @Size(max = 500, message = "可开展科室列表不能超过 500 个字符")
    private String deptScope;

    /**
     * 是否限制类技术（1-是 0-否）
     */
    @AllowedValues(values = {"0", "1"}, message = "限制类技术标志不合法")
    private Integer isLimitedTech;

    /**
     * 卫健备案状态（0-未备案 1-已备案）；三、四级未备案不得开展
     */
    @AllowedValues(values = {"0", "1"}, message = "备案状态不合法")
    private Integer filingStatus;

    /**
     * 院内公示状态（0-未公示 1-已公示）
     */
    @AllowedValues(values = {"0", "1"}, message = "公示状态不合法")
    private Integer publishStatus;

    /**
     * 目录调整批次（如 2026Q4）
     */
    @Size(max = 16, message = "调整批次不能超过 16 个字符")
    private String adjustRound;

    /**
     * 状态（1-启用 0-停用）
     */
    @AllowedValues(values = {"0", "1"}, message = "状态不合法")
    private Integer status;

    /**
     * 备注（级别调整依据、限制类技术批件号等）
     */
    @Size(max = 500, message = "备注不能超过 500 个字符")
    private String remark;
}
