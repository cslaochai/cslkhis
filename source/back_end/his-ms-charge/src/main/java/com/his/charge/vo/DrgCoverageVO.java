package com.his.charge.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * DRG 权重覆盖度（权重费率维护页页头卡片）。
 *
 * <p>存在的理由：3.0 版官方方案包不带权重，页面逐行显示「—」时看不出「是缺 3 组还是缺 300 组」，
 * 也看不出这个缺口该不该现在处理；一张卡直接给出「N 组里 M 组有权重、缺 K 组」。
 */
@Data
public class DrgCoverageVO implements Serializable {

    /**
     * 统计版本（= 当前生效的分组方案版本）
     */
    private String version;

    /**
     * 可维护权重的正常病组数（row_kind=0 且启用）
     */
    private Long totalGroups;

    /**
     * 其中已落权重的组数
     */
    private Long weightedGroups;

    /**
     * 缺权重的组数 = totalGroups - weightedGroups
     */
    private Long missingWeight;

    /**
     * 当前费率（元/权重），未配置时为空串
     */
    private String rate;

    /**
     * 费率是否已配置合法值（未配置时该版本全部病组算不出支付标准）
     */
    private Boolean rateConfigured;
}
