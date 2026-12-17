package com.his.charge.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 结算报关用的对照结果（院内项目编码 → 国家医保编码 + 甲乙类）。
 *
 * <p>只给明细上传／预结算组装报文用，不作为页面出参；对照工作台的分页出参见 {@link YbMappingListVO}。
 */
@Data
public class YbMappingMatchVO implements Serializable {

    /**
     * 院内项目类型（1-药品 2-诊疗项目 3-检验项目 4-耗材）
     */
    private Integer itemType;

    /**
     * 院内项目编码（对照时快照）
     */
    private String itemCode;

    /**
     * 国家医保编码（医保报文的 med_list_codg）
     */
    private String ybCode;

    /**
     * 目录名称
     */
    private String ybName;

    /**
     * 甲乙类（1-甲类 2-乙类 3-丙类）
     */
    private Integer insuranceLevel;

    /**
     * 支付比例%
     */
    private BigDecimal payRatio;
}
