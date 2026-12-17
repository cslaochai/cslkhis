package com.his.operation.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 质控规则主表（业务可配置规则目录）。
 *
 * <p>对标国家医保智能审核规则库框架与医院端规则分级：规则编码、分类、控制等级、
 * 触发环节、排除科室、启停状态均可后台维护；具体匹配词/限定值挂 {@link BizQcRuleTerm}。
 * 病历形式质控规则仍走 {@code QcRuleEnum} 枚举，本表承载可配置的业务逻辑性规则
 * （性别限定、年龄限定、诊断适配、项目互斥、适应证限定等）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_qc_rule")
public class BizQcRule extends BaseEntity {

    /**
     * 规则编码（唯一，如 QC-GENDER-OP-001）
     */
    private String ruleCode;

    /**
     * 规则名称，如「性别与手术操作矛盾」
     */
    private String ruleName;

    /**
     * 一级分类（1-医疗类 2-管理类 3-政策类，对齐国家两库框架）
     */
    private Integer category;

    /**
     * 二级分类（GENDER-性别限定 AGE-年龄限定 DIAG_MATCH-诊断适配 ITEM_EXCL-项目互斥 INDICATION-适应证限定）
     */
    private String ruleType;

    /**
     * 控制等级（对齐 QcSeverityEnum：1-提示 2-重要 3-否决；提示级只告警，否决/重要级阻断保存）
     */
    private Integer severity;

    /**
     * 触发环节（逗号分隔：1-事前开单 2-事中执行/记账 3-事后结算清单/病案；空=全部环节生效）
     */
    private String stages;

    /**
     * 排除科室ID（逗号分隔；空=全院生效）
     */
    private String excludeDeptIds;

    /**
     * 适用就诊类型（逗号分隔：1-门诊 2-住院 3-急诊；空=全部）
     */
    private String encounterScope;

    /**
     * 生效日期（null 表示不限制起点；医保贯标批次切换时整批停旧启新）
     */
    private LocalDate effectiveFrom;

    /**
     * 失效日期（null 表示不限制终点）
     */
    private LocalDate effectiveTo;

    /**
     * 规则定义/评价标准（命中后展示给医生的核对说明）
     */
    private String standard;

    /**
     * 同分类内排序
     */
    private Integer sortOrder;

    /**
     * 状态（1-启用 0-停用）
     */
    private Integer status;

    /**
     * 删除标志（0-正常 1-删除）
     */
    @TableField(fill = FieldFill.INSERT)
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;
}
