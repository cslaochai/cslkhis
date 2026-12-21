package com.his.spi.vo;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 上报报文里的明细表（费用明细、死因链、诊断明细），列名固定、行可多行。
 */
@Data
@NoArgsConstructor
public class ReportTableVO implements Serializable {

    /**
     * 表名
     */
    private String name;

    /**
     * 列名
     */
    private List<String> columns = new ArrayList<>();

    /**
     * 数据行，每行长度与 columns 一致，空值给空串
     */
    private List<List<String>> rows = new ArrayList<>();
}
