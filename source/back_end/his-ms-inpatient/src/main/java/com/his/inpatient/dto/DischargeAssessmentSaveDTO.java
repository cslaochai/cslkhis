package com.his.inpatient.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 出院评估单保存入参。itemsJson 为逐项结果数组，签名后生效。
 */
@Data
public class DischargeAssessmentSaveDTO {

    @NotNull(message = "入院ID不能为空")
    private Long admissionId;

    private Long pathwayEnrollId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime assessTime;

    /** 结论：1-符合 2-不符合 3-需上级确认 */
    @NotNull(message = "评估结论不能为空")
    private Integer conclusion;

    private String conclusionNote;

    /** 逐项结果 JSON：[{code,name,itemType,isRequired,met,value,evidence}] */
    @NotBlank(message = "逐项结果不能为空")
    private String itemsJson;

    @NotBlank(message = "医师签名不能为空")
    private String signature;
}
