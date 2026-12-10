package com.his.inpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 护士站「护理评估待办」出参：一次住院一行，只出现在该做的样本里
 * （首评未做 / 首评超时 / 某类量表超过复评间隔）。
 */
@Data
public class NursingAssessmentDueVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    private String patientNo;

    private String patientName;

    private String bedNo;

    private String wardName;

    private LocalDateTime admitTime;

    /**
     * 最近一次评估时间（首评未做时为 null）
     */
    private LocalDateTime lastAssessTime;

    /**
     * 待办状态（1-待首评 2-首评超时 3-待复评），见 NursingAssessmentDueStatusEnum
     */
    private Integer status;

    private String statusText;

    /**
     * 超时小时数：首评超时 = 距入院的整小时数 - 时限；待复评 = 该类型距上次评估的超时小时数（取最大）
     */
    private Integer overdueHours;

    /**
     * 待复评的量表名（如「Braden 压疮、Morse 跌倒」），首评未做时为空
     */
    private String pendingTypes;

    /**
     * 已评类别数（0~5），前端用来提示「评了 2/5 类」
     */
    private Integer assessedTypes;

    /**
     * 本次待办里最高的风险等级（1-低 2-中 3-高 4-极高），首评未做时为 null
     */
    private Integer maxRiskLevel;

    /**
     * 明细行（每类量表的最新结论），前端展开看具体分数
     */
    private List<Row> rows;

    @Data
    public static class Row {

        private Integer assessType;

        private String assessTypeText;

        private LocalDateTime assessTime;

        private Integer riskLevel;

        private String riskLevelText;

        /**
         * 该类量表的复评间隔（小时）
         */
        private Integer reviewHours;

        /**
         * 是否已超过复评间隔
         */
        private Boolean overdue;
    }
}