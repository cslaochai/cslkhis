package com.his.clinical.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 终止长期处方入参（湖南细则第二十二条：不符合条件的终止使用长期处方）。
 *
 * <p>终止的是「这张档案对应病种的长处方资格」，不是作废档案 —— 随访、复审、到期提醒照旧。
 */
@Data
public class ChronicTerminateDTO {

    /** 慢病档案ID */
    @NotNull(message = "慢病档案ID不能为空")
    private Long recordId;

    /** 终止原因（第二十三条列举的四类情况，院内按实际填写） */
    @NotBlank(message = "终止原因不能为空")
    private String reason;
}
