package com.his.clinical.vo;

import lombok.Data;

/**
 * 长期处方适用病种（建档下拉 + 目录查阅）。
 */
@Data
public class LongRxDiseaseVO {

    /** 主键 */
    private String id;

    /** 序号（1-98） */
    private Integer seqNo;

    /** 系统分类 */
    private String systemName;

    /** 病种名称 */
    private String diseaseName;

    /**
     * 建档/处方快照用的主码：icd_codes 首码（区间取起点码，如 I20-I25 → I20）；
     * 无 ICD 对照的病种给内部码 LRXnn，匹配时按病种名走目录。
     */
    private String primaryCode;

    /** ICD-10 对照码原文（逗号分隔，前端「目录」抽屉展示用） */
    private String icdCodes;

    /** 状态（1-启用 0-停用） */
    private Integer enabled;
}
