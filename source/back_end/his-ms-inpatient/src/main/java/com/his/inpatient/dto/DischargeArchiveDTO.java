package com.his.inpatient.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 出院文书归档入参：前端把已排版好的整页 HTML 发过来，服务端落 PDF 存档。
 */
@Data
public class DischargeArchiveDTO implements Serializable {

    /** 住院 ID，用于按住院号归档 */
    @NotNull(message = "住院ID不能为空")
    private Long admissionId;

    /** 文书名称，如「出院记录」「诊断证明」 */
    @NotBlank(message = "文书名称不能为空")
    private String title;

    /** 完整 HTML（含样式与签名 dataURL） */
    @NotBlank(message = "文书内容不能为空")
    private String html;
}