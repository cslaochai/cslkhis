package com.his.platform.dto;

import com.his.common.base.PageParam;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 码表全量台账查询入参（编码字典「医保对照」页签）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class IcdLedgerPageQueryDTO extends PageParam implements Serializable {

    /**
     * 码类别：1-诊断 2-手术操作（台账以码表为主体，必须指定看哪张表）
     */
    @NotNull(message = "码类别不能为空")
    private Integer srcKind;

    /**
     * 关键字：编码走前缀匹配（能吃到码索引），名称走模糊匹配，两者由服务层二选一填
     */
    private String keyword;

    /**
     * 编码前缀（服务层从 keyword 拆出，条件写成 LIKE 'kw%' 才可用索引）
     */
    private String codePrefix;

    /**
     * 只看未维护对照的码
     */
    private Boolean onlyUnmapped;
}
