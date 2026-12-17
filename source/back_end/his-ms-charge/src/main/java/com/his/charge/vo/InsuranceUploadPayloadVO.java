package com.his.charge.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 医保 4101 上传报文（InsuranceSettlementServiceImpl#buildUploadPayload）。
 */
@Data
public class InsuranceUploadPayloadVO implements Serializable {

    /**
     * 报文类型，固定 4101（上传）
     */
    private String msgType;

    /**
     * 本次交易流水号
     */
    private String tradeNo;

    /**
     * 定点医疗机构编码
     */
    private String fixMedinsCode;

    /**
     * 定点医疗机构名称
     */
    private String fixMedinsName;

    /**
     * 结算清单号
     */
    private String settlementNo;

    /**
     * 发送时间（{@code yyyy-MM-dd HH:mm:ss}）
     */
    private String sendTime;

    /**
     * 患者身份段
     */
    private Patient patient;

    /**
     * 就诊段
     */
    private Visit visit;

    /**
     * 费用分类段（按费用类型拆开的金额）
     */
    private Fees fees;

    /**
     * 支付构成段（统筹/个账/自费）
     */
    private Fund fund;

    /**
     * 费用明细行（医保按行核费用，整单一个数报不出去）
     */
    private List<Item> items;

    /**
     * 诊断明细段（DRG 分组必需：主诊断 + 其他诊断，医保端按此判 MDC/ADRG 与 CC/MCC）
     *
     * <p>只有 {@link Visit#diagnosisCode} 一条主诊断时，医保端无法判定合并症并发症，
     * 也分不出「其他诊断」带来的 MCC/CC 加权，分组结果必然与院内预判对不上。
     */
    private List<Diag> diags;

    /**
     * 手术操作明细段（DRG 分组必需：主手术 + 其他手术，外科 ADRG 靠它命中）
     */
    private List<Oper> opers;

    /**
     * 患者身份段
     */
    @Data
    public static class Patient implements Serializable {

        /**
         * 患者号
         */
        private String patientNo;

        /**
         * 患者姓名
         */
        private String patientName;

        /**
         * 性别（1-男 2-女）
         */
        private Integer gender;

        /**
         * 年龄
         */
        private Integer age;

        /**
         * 身份证号
         */
        private String idCard;

        /**
         * 医保号
         */
        private String insuranceNo;

        /**
         * 参保类型
         */
        private String insuranceType;
    }

    /**
     * 就诊段
     */
    @Data
    public static class Visit implements Serializable {

        /**
         * 账单号
         */
        private String billNo;

        /**
         * 就诊类型（人读文案，由 {@code EncounterTypeEnum#getLabel} 转好再入报文）
         */
        private String encounterType;

        /**
         * 门诊/住院类别
         */
        private String visitType;

        /**
         * 科室名称
         */
        private String deptName;

        /**
         * 医生姓名
         */
        private String doctorName;

        /**
         * 诊断编码（ICD）
         */
        private String diagnosisCode;

        /**
         * 诊断名称（结构化诊断优先，空则回落诊断文本）
         */
        private String diagnosisName;
    }

    /**
     * 费用分类段：按费用类型拆开，让医保能分别核对药品/检查/检验的占比
     */
    @Data
    public static class Fees implements Serializable {

        /**
         * 费用总额（元）
         */
        private BigDecimal total;

        /**
         * 药品费（元）
         */
        private BigDecimal drug;

        /**
         * 检查费（元）
         */
        private BigDecimal inspection;

        /**
         * 检验费（元）
         */
        private BigDecimal laboratory;

        /**
         * 治疗费（元）
         */
        private BigDecimal treatment;

        /**
         * 材料费（元）
         */
        private BigDecimal material;

        /**
         * 其他费（元）
         */
        private BigDecimal other;
    }

    /**
     * 支付构成段：医保付多少、个账扣多少、患者自付多少
     */
    @Data
    public static class Fund implements Serializable {

        /**
         * 报销比例
         */
        private BigDecimal coverageRatio;

        /**
         * 统筹支付（元）
         */
        private BigDecimal insurancePay;

        /**
         * 个人账户支付（元）
         */
        private BigDecimal personalPay;

        /**
         * 自付（元）
         */
        private BigDecimal selfPay;
    }

    /**
     * 诊断明细行
     */
    @Data
    public static class Diag implements Serializable {

        /**
         * 诊断类型（1-主诊断 2-其他诊断）
         */
        private Integer diagType;

        /**
         * 诊断编码（ICD-10）
         */
        private String diagCode;

        /**
         * 诊断名称
         */
        private String diagName;

        /**
         * 入院病情（1-有 2-临床未确定 3-情况不明 4-无）
         */
        private Integer admitCondition;
    }

    /**
     * 手术操作明细行
     */
    @Data
    public static class Oper implements Serializable {

        /**
         * 手术操作编码（ICD-9-CM-3）
         */
        private String operCode;

        /**
         * 手术操作名称
         */
        private String operName;

        /**
         * 手术顺序（1-主手术）
         */
        private Integer operSeq;

        /**
         * 手术日期（{@code yyyy-MM-dd}）
         */
        private String operDate;
    }

    /**
     * 费用明细行（逐行 split 的结果，是医保核费用的最小单位）
     */
    @Data
    public static class Item implements Serializable {

        /**
         * 费用项目类型
         */
        private Integer itemType;

        /**
         * 费用项目类型名（人读文案）
         */
        private String itemTypeName;

        /**
         * 项目编码（院内编码，结算清单里用于回溯 HIS 单据）
         */
        private String itemCode;

        /**
         * 国家医保目录编码（14 位品种剂型码，由对照表 {@code biz_yb_mapping} 翻译而来）
         *
         * <p>未对照时为空串：医保端按院内编码没法入目录，这一行会被判为自费。
         */
        private String ybCode;

        /**
         * 国家医保目录名称（与 {@link #ybCode} 同源，供医保端核对）
         */
        private String ybName;

        /**
         * 项目名称
         */
        private String itemName;

        /**
         * 规格
         */
        private String specification;

        /**
         * 单位
         */
        private String unit;

        /**
         * 数量
         */
        private BigDecimal quantity;

        /**
         * 单价
         */
        private BigDecimal price;

        /**
         * 行金额（元）
         */
        private BigDecimal amount;

        /**
         * 优惠金额（元，院内优惠/抹零）
         */
        private BigDecimal discount;

        /**
         * 医保目录类别（0-自费 1-甲类 2-乙类 3-丙类）
         */
        private Integer catalogType;

        /**
         * 医保拆分：统筹支付（元）
         */
        private BigDecimal pool;

        /**
         * 医保拆分：自费（元）
         */
        private BigDecimal self;
    }
}