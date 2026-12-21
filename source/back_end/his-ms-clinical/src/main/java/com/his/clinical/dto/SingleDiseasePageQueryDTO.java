package com.his.clinical.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 单病种「病种目录」「病种指标」两个页签共用的分页查询入参。
 *
 * <p>指标页不接受检索（指标是病种维度的全量口径），{@code keyword} 只有目录页用；
 * 两个页签共用一个类是为了让「按病种编码升序」这一口径只有一处默认值。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class SingleDiseasePageQueryDTO extends PageParam implements Serializable {

    /**
     * 检索词（病种编码 / 病种名称 / ICD-10 前缀，仅病种目录页使用）
     */
    private String keyword;
}