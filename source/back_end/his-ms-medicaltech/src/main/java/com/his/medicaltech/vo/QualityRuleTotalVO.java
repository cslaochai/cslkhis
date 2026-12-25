package com.his.medicaltech.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 单条规则的分母 / 命中（P5.3 的总览取数结果）。
 */
@Data
@Schema(description = "规则分母与命中数")
public class QualityRuleTotalVO {

    /** 规则编码 */
    @Schema(description = "规则编码")
    private String ruleCode;

    /** 检查总数（分母） */
    @Schema(description = "检查总数（分母）")
    private Long checkedTotal;

    /** 命中问题的条数（分子） */
    @Schema(description = "问题数（分子）")
    private Long hitTotal;

    /** 统计时刻：读快照时由 biz_quality_rule_stat 带出，让总览页能标出数据截止时间 */
    @Schema(description = "统计时刻")
    private LocalDateTime statTime;
}
