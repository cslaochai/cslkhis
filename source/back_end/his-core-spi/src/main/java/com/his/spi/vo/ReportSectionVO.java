package com.his.spi.vo;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 上报报文的一个分段（患者段/就诊段/死因段等），段内是若干字段。
 */
@Data
@NoArgsConstructor
public class ReportSectionVO implements Serializable {

    /**
     * 段名
     */
    private String name;

    /**
     * 段内字段
     */
    private List<ReportFieldVO> fields = new ArrayList<>();
}
