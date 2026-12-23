package com.his.clinical.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 慢病候选批量转上报入参：勾选的病历 ID。
 * <p>
 * 只收 recordId，患者与诊断一律服务端按病历回查——前端传什么不做数，
 * 否则上报行里的患者姓名与病历对不上也没人发现。
 */
@Data
public class PublicHealthCandidateSubmitDTO {

    /**
     * 勾选的门诊病历 ID
     */
    @NotEmpty(message = "请至少选择一条候选病历")
    private List<Long> recordIds;
}
