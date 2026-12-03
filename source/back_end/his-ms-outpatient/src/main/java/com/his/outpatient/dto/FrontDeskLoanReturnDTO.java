package com.his.outpatient.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/** 导诊台便民物品归还核销 */
@Data
public class FrontDeskLoanReturnDTO implements Serializable {

    /** 借还记录 id */
    @NotNull(message = "记录 id 不能为空")
    private Long id;

    /** 消毒人（归还后消毒留痕） */
    private String disinfectBy;

    /** 归还备注（如：轻微损坏） */
    private String remark;
}
