package com.his.clinical.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 慢病管理与长处方运营统计（页面顶部统计条 + 病种分布）。
 */
@Data
public class ChronicStatVO {

    /**
     * 在管档案（已认定未作废，含已过期）
     */
    private Integer activeTotal;

    /**
     * 资格有效（未过期）
     */
    private Integer validCount;

    /**
     * 30 天内到期（含今天）
     */
    private Integer expiringCount;

    /**
     * 已过期（失去长处方资格）
     */
    private Integer expiredCount;

    /**
     * 本月新认定
     */
    private Integer monthNewCount;

    /**
     * 近 90 天处方总数（已提交/已审方/已发药）
     */
    private Integer rxTotal90d;

    /**
     * 近 90 天长处方数
     */
    private Integer longRx90d;

    /**
     * 近 90 天长处方占处方比例（%）
     */
    private Double longRxRatio90d;

    /**
     * 近 90 天长处方中超 4 周（>30 天）的条数
     */
    private Integer longRxOver30d;

    /**
     * 近 180 天长处方病种分布（Top 5）
     */
    private List<ChronicStatDiseaseVO> topDiseases = new ArrayList<>();
}
