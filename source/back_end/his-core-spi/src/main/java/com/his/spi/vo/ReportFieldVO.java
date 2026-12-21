package com.his.spi.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 上报报文里的一个字段（标签 + 值），是报文分段的最小单元。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReportFieldVO implements Serializable {

    /**
     * 字段名（按对方系统录入界面口径）
     */
    private String label;

    /**
     * 字段值（已按展示口径转换，空值给空串不渲染 null）
     */
    private String value;
}
