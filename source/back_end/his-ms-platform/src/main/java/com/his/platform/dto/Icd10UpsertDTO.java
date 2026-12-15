package com.his.platform.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * ICD-10 诊断编码新增/修改入参（新增与修改同一接口，id 为空走新增）。
 */
@Data
public class Icd10UpsertDTO implements Serializable {

    /**
     * 主键（为空=新增）
     */
    private Long id;

    /**
     * ICD 编码
     */
    @NotBlank(message = "ICD 编码不能为空")
    @Size(max = 20, message = "ICD 编码不能超过 20 字")
    private String icdCode;

    /**
     * 疾病名称
     */
    @NotBlank(message = "疾病名称不能为空")
    @Size(max = 200, message = "疾病名称不能超过 200 字")
    private String icdName;

    /**
     * 分类（章节名，如 呼吸系统疾病）
     */
    @Size(max = 100, message = "分类不能超过 100 字")
    private String icdCategory;

    /**
     * 编码口径：1-医保版贯标码 0-历史缩写码
     */
    @AllowedValues(values = {"0", "1"}, message = "编码口径取值不合法")
    private Integer codeStd;

    /**
     * 排序，越小越靠前
     */
    private Integer sortOrder;

    /**
     * 状态：1-正常 0-停用
     */
    @AllowedValues(values = {"0", "1"}, message = "状态取值不合法")
    private Integer status;

    /**
     * 备注
     */
    @Size(max = 500, message = "备注不能超过 500 字")
    private String remark;
}
