package com.his.platform.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 待维护对照行：首页真实在用、但还没有已核对对照的临床码。
 */
@Data
public class IcdMappingPendingVO implements Serializable {

    /**
     * 码类别：1-诊断 2-手术操作
     */
    private Integer srcKind;

    /**
     * 码类别文案
     */
    private String srcKindText;

    /**
     * 临床码
     */
    private String srcCode;

    /**
     * 临床码名称（取首页实际写的那条，可能为空）
     */
    private String srcName;

    /**
     * 首页使用次数（越多越该先维护）
     */
    private Long usedTimes;
}
