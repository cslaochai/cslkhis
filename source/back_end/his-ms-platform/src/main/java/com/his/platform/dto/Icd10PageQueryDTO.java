package com.his.platform.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * ICD-10 诊断编码分页查询入参（编码字典页「诊断」页签）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class Icd10PageQueryDTO extends PageParam implements Serializable {

    /**
     * ICD 编码、疾病名称或分类片段（模糊）
     */
    private String keyword;

    /**
     * 状态：1-正常 0-停用（不传=全部）
     */
    private Integer status;

    /**
     * 编码口径：1-医保版贯标码 0-历史缩写码（不传=全部）
     */
    private Integer codeStd;
}
