package com.his.spi.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 出院标准项只读摘要（病种级，宿主=住院域 biz_discharge_criteria）。
 * <p>
 * 路径侧只用它展示「这个病种出院要满足什么」；{@code met}/{@code value}/{@code evidence}
 * 仅在按住院查询时回填，取自已签的出院评估单，空表示尚未评估或需人工确认。
 */
@Data
public class DischargeCriteriaBriefVO implements Serializable {

    /** 标准项编码（病种内唯一） */
    private String criteriaCode;

    /** 标准项名称 */
    private String criteriaName;

    /** 病种编码（SD-xxx） */
    private String diseaseCode;

    /** 纳入 ICD-10 前缀（逗号分隔） */
    private String icd10Prefix;

    /** 类型（1-体温 2-疗程 3-给药途径 4-管路 5-检验影像 6-评分 7-人工勾选） */
    private Integer itemType;

    /** 阈值与数据源 JSON */
    private String thresholdJson;

    /** 是否必需项（0-否 1-是） */
    private Integer isRequired;

    /** 同一病种内顺序 */
    private Integer sortNo;

    /** 达标（true-达标 false-未达标 null-待人工确认或尚未评估） */
    private Boolean met;

    /** 系统取值 */
    private String value;

    /** 判定依据 */
    private String evidence;
}