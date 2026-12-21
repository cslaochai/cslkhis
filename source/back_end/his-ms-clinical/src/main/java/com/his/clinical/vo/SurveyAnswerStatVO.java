package com.his.clinical.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 满意度看板答卷侧的一次聚合：总览与 NPS 的全部档位。
 *
 * <p>原来总览与 NPS 各打一条 SQL 扫同一张 {@code biz_survey_answer}。两条的差异只有两点：
 * ① 总览带场景筛选、NPS 不带；② NPS 只看「有效卷 + 有 nps 值」。
 * 合并后一条扫表，用 CASE 分别表达这两套口径：总览各项带场景条件，NPS 各项不带，
 * 两边数字与合并前逐项一致。
 */
@Data
public class SurveyAnswerStatVO {

    /**
     * 有效卷数（answer_status=1）
     */
    private Long total;

    /**
     * 均分（5 级）
     */
    private BigDecimal avgScore;

    /**
     * 百分制均分
     */
    private BigDecimal avgScore100;

    /**
     * 满意卷数（有效卷且均分 >= 4）
     */
    private Long satisfied;

    /**
     * 低分卷数（百分制 < 60，或任一题目分值 <= 2）
     */
    private Long lowScore;

    /**
     * 已转投诉卷数
     */
    private Long disputed;

    /**
     * 作废卷数（answer_status=2）
     */
    private Long voided;

    /**
     * 有 NPS 评分的有效卷数（分母）
     */
    private Long rated;

    /**
     * 推荐者（9-10 分）
     */
    private Long promoter;

    /**
     * 中立者（7-8 分）
     */
    private Long passive;

    /**
     * 贬损者（0-6 分）
     */
    private Long detractor;
}
