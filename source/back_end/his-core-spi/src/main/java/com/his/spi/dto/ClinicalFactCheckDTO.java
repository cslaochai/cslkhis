package com.his.spi.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

/**
 * 临床规则校验入参：把"要判什么"从"数据在哪张表"里剥出来。
 *
 * <p>出院、手术、医保稽核这些节点各在自己的模块里取数（住院单、出院单、手术申请单），
 * 取完按本 DTO 交给临床模块判定 —— 判定逻辑一处，取数各归其主。字段留空即"该维度无从判定"，
 * 判定侧不会拿空值去猜。
 */
@Data
public class ClinicalFactCheckDTO implements Serializable {

    /**
     * 患者性别（1-男 2-女 9-未知，与患者主档一致）
     */
    private Integer gender;

    /**
     * 患者年龄（岁）
     */
    private Integer age;

    /**
     * 出生日期（可空；规则按"月/天"配置年龄区间时必须给，缺则判无法判定）
     */
    private LocalDate birthDate;

    /**
     * 科室ID（规则排除科室判定用）
     */
    private Long deptId;

    /**
     * 科室名称（科室—性别/年龄适配按名称关键词判定）
     */
    private String deptName;

    /**
     * 就诊类型码值（1-门诊 2-住院 3-急诊）；空按住院
     */
    private Integer encounter;

    /**
     * 触发环节码值（1-事前 2-事中 3-事后）；空按事中
     */
    private Integer stage;

    /**
     * 被查诊断文本（出院诊断、术前诊断）
     */
    private String diagnosisText;

    /**
     * 诊断 ICD 编码（编码段类规则靠它命中）
     */
    private String icdCode;

    /**
     * 病案首页主要诊断名称（主诊类型规则用；非首页场景留空）
     */
    private String mainDiagnosisName;

    /**
     * 病案首页主要诊断编码
     */
    private String mainDiagnosisCode;

    /**
     * 既往史原文（性别—既往史规则）
     */
    private String pastHistory;

    /**
     * 过敏史原文（过敏—用药规则）
     */
    private String allergyHistory;

    /**
     * 待核对用药（处方药品名、出院用药指导拆项）
     */
    private List<String> drugs;

    /**
     * 待核对检查/检验项目名
     */
    private List<String> items;
}
