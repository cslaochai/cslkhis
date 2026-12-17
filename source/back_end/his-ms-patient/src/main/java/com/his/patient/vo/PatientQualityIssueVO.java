package com.his.patient.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 患者主索引「质量问题」清单的一行。
 *
 * <p>用途：把"这份患者库有多少问题"从一堆散数变成可关单的清单 ——
 * 点击后前端按 actionType 跳到对应视图，并带上 level / 缺失标记做筛选。
 */
@Data
public class PatientQualityIssueVO implements Serializable {

    /** 稳定键（前端 data-testid 与埋点用，不参与展示） */
    private String key;

    /** 问题名称 */
    private String label;

    /** 涉及数量（组数或档案数） */
    private Long count;

    /** 对应匹配级别；非重复类问题为 null */
    private Integer level;

    /** 是否强依据（身份证相同才算强） */
    private Boolean strong;

    /** 一句话说明：这个问题意味着什么、能不能直接合并 */
    private String hint;

    /**
     * 前端动作：DUP-跳到疑似重复检测并按 level 过滤；MISSING_IDCARD-跳到档案列表只看缺证件
     */
    private String actionType;
}
