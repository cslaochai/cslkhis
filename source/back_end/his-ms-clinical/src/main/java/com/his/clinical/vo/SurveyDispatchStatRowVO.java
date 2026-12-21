package com.his.clinical.vo;

import lombok.Data;

/**
 * 满意度看板发放侧的一行聚合：一个「渠道 × 状态」组合的发放条数。
 *
 * <p>看板原来分三条 SQL 统计（状态分布 / 渠分布 / 超截止未回收），三条都扫同一张
 * {@code biz_survey_dispatch}；现在一次分组成「渠道 × 状态」，三组口径在服务层相加得出：
 * 状态合计、渠道合计与超截止合计。
 */
@Data
public class SurveyDispatchStatRowVO {

    /**
     * 回收渠道（SurveyChannelEnum）
     */
    private Integer channel;

    /**
     * 发放状态（SurveyDispatchStatusEnum）
     */
    private Integer status;

    /**
     * 落在看板日期区间内的条数（日期为空表示不限）
     */
    private Long cntInRange;

    /**
     * 超截止仍未回收的条数（状态 < 3 且已过 expire_time，与日期区间无关）
     */
    private Long overdue;
}
