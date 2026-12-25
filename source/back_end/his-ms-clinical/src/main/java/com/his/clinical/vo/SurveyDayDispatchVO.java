package com.his.clinical.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 满意度：近 30 日发放趋势（按发放日聚合）。
 *
 * <p>看板「按日」要的是运营口径——当天发出去多少、回收到多少，
 * 分母是发放单不是答卷，所以这组数只能从 {@code biz_survey_dispatch} 出。
 */
@Data
public class SurveyDayDispatchVO implements Serializable {

    /**
     * 发放日（yyyy-MM-dd）
     */
    private String statDate;

    /**
     * 当日发放单数
     */
    private Long cnt;

    /**
     * 当日发放单中已回收的单数
     */
    private Long recycled;
}
