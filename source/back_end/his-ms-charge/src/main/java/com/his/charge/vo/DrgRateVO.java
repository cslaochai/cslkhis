package com.his.charge.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * DRG 结算费率出参（权重费率维护页页头）。
 */
@Data
public class DrgRateVO implements Serializable {

    /**
     * 当前费率（元/权重），取自系统参数 drg.rate；未配置时为空串
     */
    private String rate;

    /**
     * 是否已配置合法费率（未配置时结算金额与盈亏不计算）
     */
    private Boolean configured;
}