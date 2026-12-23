package com.his.operation.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * 临床规则新增/修改入参（规则主档，不含词表）。
 *
 * <p>规则编码是各规则实现类的寻址键（如 {@code QC-GENDER-OP-001} 写在 Java 常量里），
 * 新增后不允许改名；修改时服务端按 id 取原记录，编码不一致直接拒绝。
 */
@Data
public class QcRuleUpsertDTO implements Serializable {

    /**
     * 主键（空=新增）
     */
    private Long id;

    /**
     * 规则编码：大写字母、数字、短横线，如 QC-GENDER-OP-001
     */
    @NotBlank(message = "规则编码不能为空")
    @Size(max = 40, message = "规则编码过长")
    @Pattern(regexp = "^[A-Z0-9][A-Z0-9-]*$", message = "规则编码只允许大写字母、数字与短横线")
    private String ruleCode;

    /**
     * 规则名称
     */
    @NotBlank(message = "规则名称不能为空")
    @Size(max = 100, message = "规则名称过长")
    private String ruleName;

    /**
     * 一级分类（1-医疗类 2-管理类 3-政策类）
     */
    @NotNull(message = "分类不能为空")
    @AllowedValues(values = {"1", "2", "3"}, message = "分类取值不合法")
    private Integer category;

    /**
     * 二级分类（GENDER/AGE/DIAG_MATCH/ITEM_EXCL/INDICATION/ALLERGY）
     */
    @NotBlank(message = "规则类型不能为空")
    @AllowedValues(values = {"GENDER", "AGE", "DIAG_MATCH", "ITEM_EXCL", "INDICATION", "ALLERGY"},
            message = "规则类型取值不合法")
    private String ruleType;

    /**
     * 控制等级（1-提示 2-重要 3-否决）
     */
    @NotNull(message = "控制等级不能为空")
    @AllowedValues(values = {"1", "2", "3"}, message = "控制等级取值不合法")
    private Integer severity;

    /**
     * 触发环节（逗号分隔：1-事前开单 2-事中执行 3-事后结算；空=全部环节）
     */
    @Size(max = 20, message = "触发环节过长")
    private String stages;

    /**
     * 排除科室ID（逗号分隔；空=全院生效）
     */
    @Size(max = 1000, message = "排除科室过多")
    private String excludeDeptIds;

    /**
     * 适用就诊类型（逗号分隔：1-门诊 2-住院 3-急诊；空=全部）
     */
    @Size(max = 20, message = "适用就诊类型过长")
    private String encounterScope;

    /**
     * 生效日期（空=不限制起点）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveFrom;

    /**
     * 失效日期（空=不限制终点）
     */
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate effectiveTo;

    /**
     * 规则定义/评价标准（命中后展示给医生的核对说明）
     */
    @Size(max = 500, message = "评价标准过长")
    private String standard;

    /**
     * 同分类内排序
     */
    private Integer sortOrder;

    /**
     * 状态（1-启用 0-停用）
     */
    @NotNull(message = "状态不能为空")
    @AllowedValues(values = {"0", "1"}, message = "状态取值不合法")
    private Integer status;

    /**
     * 备注
     */
    @Size(max = 500, message = "备注过长")
    private String remark;
}