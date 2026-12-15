package com.his.platform.dto;

import com.his.common.validation.AllowedValues;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * ICD-9-CM-3 手术编码新增/修改入参（新增与修改同一接口，id 为空走新增）。
 */
@Data
public class Icd9cm3UpsertDTO implements Serializable {

    /**
     * 主键（为空=新增）
     */
    private Long id;

    /**
     * 手术操作编码，码表内唯一
     */
    @NotBlank(message = "手术操作编码不能为空")
    @Size(max = 32, message = "手术操作编码不能超过 32 字")
    private String opCode;

    /**
     * 手术操作名称
     */
    @NotBlank(message = "手术操作名称不能为空")
    @Size(max = 300, message = "手术操作名称不能超过 300 字")
    private String opName;

    /**
     * 章节（ICD-9-CM-3 大类，如 99）
     */
    private Integer opCategory;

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
