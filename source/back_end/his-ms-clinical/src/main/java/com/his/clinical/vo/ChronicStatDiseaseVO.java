package com.his.clinical.vo;

import lombok.Data;

/**
 * 长处方病种分布行。
 */
@Data
public class ChronicStatDiseaseVO {

    /**
     * 病种名称（处方快照）
     */
    private String diseaseName;

    /**
     * 病种编码（处方快照）
     */
    private String diseaseCode;

    /**
     * 处方张数
     */
    private Integer count;
}
