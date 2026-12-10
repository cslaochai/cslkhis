package com.his.inpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 护理评估待办取数的扁平行：一行 = 某次住院 × 某类量表的最新一条（没评过的类型不产生行）。
 * 由 {@code InpatientNursingService#assessmentDueList} 按 admissionId 归并成
 * {@link NursingAssessmentDueVO}，状态判定留在 service（这里只搬事实）。
 */
@Data
public class NursingAssessmentDueRowVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    private String patientNo;

    private String patientName;

    private String bedNo;

    private String wardName;

    private LocalDateTime admitTime;

    /**
     * 评估类型（1-Braden 2-Morse 3-NRS 4-Caprini 5-管路滑脱）
     */
    private Integer assessType;

    /**
     * 该类量表最新一次的评估时间
     */
    private LocalDateTime assessTime;

    /**
     * 该类量表最新一次的风险等级（1-低 2-中 3-高 4-极高）
     */
    private Integer riskLevel;
}