package com.his.platform.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 码表对照覆盖率：给「医保对照」页签顶部一个分母，避免「127 条对照」看起来像全部做完。
 */
@Data
public class IcdCoverageVO implements Serializable {

    /**
     * 码类别：1-诊断 2-手术操作
     */
    private Integer srcKind;

    /**
     * 码表总条数
     */
    private Integer total;

    /**
     * 已核对、可参与报盘换码的条数
     */
    private Integer mapped;

    /**
     * 有对照记录但未核对（候选待核）的条数，报盘时按未贯标处理
     */
    private Integer pending;

    /**
     * 官方映射表里没有这个码的条数
     */
    private Integer unmapped;
}
