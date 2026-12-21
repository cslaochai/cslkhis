package com.his.platform.dto;

import com.his.common.base.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 待维护对照查询入参（编码字典页「医保对照 → 待维护」）。
 *
 * <p>待维护 = 病案首页真实用过的码，但在对照表里一条已核对记录都没有。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class IcdMappingPendingPageQueryDTO extends PageParam implements Serializable {

    /**
     * 码类别：1-诊断 2-手术操作（不传=全部）
     */
    private Integer srcKind;

    /**
     * 临床码或名称片段（模糊）
     */
    private String keyword;
}
