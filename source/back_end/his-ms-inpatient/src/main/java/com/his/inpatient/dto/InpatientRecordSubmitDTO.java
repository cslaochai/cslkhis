package com.his.inpatient.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 病历文书提交入参（支持批量）。
 */
@Data
public class InpatientRecordSubmitDTO implements Serializable {

    /**
     * 文书ID列表（批量提交）
     */
    @NotEmpty(message = "请选择要提交的文书")
    private List<Long> ids;

    /**
     * 备注
     */
    private String remark;

    /**
     * 签名 PIN（软签二次确认）：签名人本人输入，明文不入库
     */
    private String pin;

    /**
     * 仍要提交：命中临床规则否决项后，操作者在弹框里选择「仍要提交」时带 true 重发。
     * 不放行的情况下后端返回 409 + 缺陷清单（见 SubmitVetoConst.QC_CONFIRM_CODE），
     * 缺陷项照样留痕在质控单上，不是"点一下就当没发生"。
     */
    private Boolean forceSubmit;
}
