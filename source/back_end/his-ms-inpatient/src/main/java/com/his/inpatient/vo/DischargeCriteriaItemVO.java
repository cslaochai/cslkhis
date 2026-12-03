package com.his.inpatient.vo;

import lombok.Data;

/**
 * 出院标准项的单条评估结果。
 * met 为 null 表示「系统取不到数，需人工确认」，不是未达标。
 */
@Data
public class DischargeCriteriaItemVO {

    private String code;

    private String name;

    /** 1-体温 2-疗程 3-给药途径 4-管路 5-检验影像 6-评分 7-人工勾选 */
    private Integer itemType;

    /** 1-必需 0-非必需 */
    private Integer isRequired;

    /** true-达标 false-未达标 null-待人工确认 */
    private Boolean met;

    /** 取到的值或状态描述 */
    private String value;

    /** 阈值原样透出，便于前端展示 */
    private String threshold;

    /** 数据来源与判定说明 */
    private String evidence;
}
