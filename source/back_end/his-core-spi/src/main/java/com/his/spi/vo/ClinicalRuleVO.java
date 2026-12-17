package com.his.spi.vo;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 可配置临床规则（跨模块契约）：规则身份、分级、生效范围 + 限定词。
 *
 * <p>规则属于院内管理资产，主数据在 {@code biz_qc_rule}/{@code biz_qc_rule_term}，
 * 各业务模块通过 {@link com.his.spi.service.ClinicalRuleFacadeService} 取用，
 * 不直连规则表、不引用宿主实体。
 */
@Data
public class ClinicalRuleVO {

    /**
     * 规则编码（唯一）
     */
    private String ruleCode;

    /**
     * 规则名称
     */
    private String ruleName;

    /**
     * 二级分类（GENDER/AGE/DIAG_MATCH/ITEM_EXCL/INDICATION）
     */
    private String ruleType;

    /**
     * 控制等级（1-提示 2-重要 3-否决）
     */
    private Integer severity;

    /**
     * 触发环节（逗号分隔：1-事前 2-事中 3-事后；空=全部）
     */
    private String stages;

    /**
     * 适用就诊类型（逗号分隔：1-门诊 2-住院 3-急诊；空=全部）
     */
    private String encounterScope;

    /**
     * 排除科室ID（逗号分隔；空=全院生效）
     */
    private String excludeDeptIds;

    /**
     * 规则定义/评价标准（命中后展示给医生的核对说明）
     */
    private String standard;

    /**
     * 生效日期（null 表示不限制起点）
     */
    private LocalDate effectiveFrom;

    /**
     * 失效日期（null 表示不限制终点）
     */
    private LocalDate effectiveTo;

    /**
     * 状态（1-启用 0-停用）
     */
    private Integer status;

    /**
     * 限定词列表
     */
    private List<ClinicalRuleTermVO> terms;
}
