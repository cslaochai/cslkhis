package com.his.spi.vo;

import lombok.Data;

import java.util.List;

/**
 * 体检项目 ↔ 医技执行记录的映射，以及回填体检结果时的医技快照。
 */
public class CheckupTechVOs {

    /**
     * 下医技单的回执：一个套餐项目对应一条（检验组合也按组合一条，明细由检验结果展开）。
     */
    @Data
    public static class OrderResult {
        private Integer itemSource;
        private Long itemId;
        private Long techRecordId;
        private String techRecordNo;
        /** 1-检验 2-检查 */
        private Integer techRecordType;
        private Integer techRecordStatus;
    }

    /**
     * 医技执行记录快照：体检报告取数时只看这份，不直接跨模块查表。
     */
    @Data
    public static class Snapshot {
        /** 1-检验 2-检查 */
        private Integer techRecordType;
        private Long techRecordId;
        private String techRecordNo;
        /** 检查 1-7 / 检验 1-8，码表含义由医技模块解释 */
        private Integer status;
        /** 检查结论（检查类用于回填体检结果） */
        private String conclusion;
        /** 执行/报告医师 */
        private String checkerName;
        /** 结果时间（审核/发布优先） */
        private java.time.LocalDateTime resultTime;
        /** 检验明细 */
        private List<Detail> details;
    }

    @Data
    public static class Detail {
        private String itemCode;
        private String itemName;
        private String value;
        private String unit;
        private String referenceRange;
        /** 0-正常 1-异常 2-待查（阴性/阳性等定性结果由医技侧判定） */
        private Integer abnormalFlag;
        private String abnormalDesc;
    }
}