package com.his.inpatient.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 病历文书归档入参（支持批量）。
 */
@Data
public class InpatientRecordArchiveDTO implements Serializable {

    /**
     * 文书ID列表（批量归档）
     */
    @NotEmpty(message = "请选择要归档的文书")
    private List<Long> ids;

    /**
     * 归档说明（必填）
     */
    @NotBlank(message = "归档说明必填（归档是单向门，必须留痕说明归档依据/批次）")
    private String remark;

    /**
     * 签名 PIN（软签二次确认）：签名人本人输入，明文不入库
     */
    private String pin;

    /**
     * 仍要归档：命中临床规则否决项后，操作者在弹框里选择「仍要归档」时带 true 重发。
     * 归档是单向门，默认拦住（首页必填项缺失、性别年龄与诊断矛盾都属否决项），
     * 只有知情并留痕才放行。
     */
    private Boolean forceSubmit;
}
