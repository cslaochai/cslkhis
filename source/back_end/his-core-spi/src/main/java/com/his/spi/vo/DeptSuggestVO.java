package com.his.spi.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

/**
 * 就诊科室指引的一条建议（规则表 biz_triage_rule 的投影）。
 *
 * <p>只给「建议」，不是结论：窗口人员可以采纳、也可以改，
 * 改没改由挂号单的 dept_pick_source 记录，用于统计建议采纳率。
 */
@Data
public class DeptSuggestVO {

    /**
     * 命中的规则ID（biz_triage_rule.id），挂号时回写到 biz_appoint_info.triage_rule_id
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ruleId;

    /**
     * 命中的症状名
     */
    private String symptomName;

    /**
     * 建议科室ID
     */
    private Long deptId;

    /**
     * 建议科室名称
     */
    private String deptName;

    /**
     * 急症信号（0-否 1-是）：命中即为疑似急症，窗口不应挂普通号，应引导至急诊分诊台
     */
    private Integer urgent;

    /**
     * 就诊提示（急症/需急诊的情形给一句话说明）
     */
    private String advice;

    /**
     * 推荐权重（越大越靠前）
     */
    private Integer weight;
}
