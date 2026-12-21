package com.his.platform.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 医保对照批量导入结果：编码员要能判断「这批到底进没进去、哪些没进、为什么」。
 */
@Data
public class IcdMappingImportVO implements Serializable {

    /**
     * 解析出的有效数据行数（已去重、已去表头）
     */
    private Integer total;

    /**
     * 新增条数
     */
    private Integer inserted;

    /**
     * 覆盖更新条数（同临床码同医保码已存在）
     */
    private Integer updated;

    /**
     * 跳过条数（医保码为空 / 格式不足两列）
     */
    private Integer skipped;

    /**
     * 临床码不在码表里的条数
     */
    private Integer unknownCount;

    /**
     * 不在码表里的临床码样本（最多 50 个，供编码员回头核对）
     */
    private List<String> unknownCodes;

    /**
     * 格式错误的原始行样本（最多 20 行）
     */
    private List<String> badLines;
}
