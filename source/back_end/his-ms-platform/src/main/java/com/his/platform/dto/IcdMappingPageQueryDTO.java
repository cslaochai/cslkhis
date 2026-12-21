package com.his.platform.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * ICD 医保贯标对照分页查询入参（编码字典页「医保对照」页签）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class IcdMappingPageQueryDTO extends PageParam implements Serializable {

    /**
     * 码类别：1-诊断 2-手术操作（不传=全部）
     */
    private Integer srcKind;

    /**
     * 临床码或临床码名称片段（模糊）
     */
    private String keyword;

    /**
     * 对照关系：1-一对一 2-一对多 3-无对应码（不传=全部）
     */
    private Integer relation;

    /**
     * 确认标志：1-已核对 0-候选待核（不传=全部）
     */
    private Integer verified;
}
