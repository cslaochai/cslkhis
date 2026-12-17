package com.his.charge.settle.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 按病种付费结算层 DTO（P4）。
 */
public class MedpaySettleDTO implements Serializable {

    /**
     * 结算结果分页查询
     */
    @Data
    public static class SettleQuery implements Serializable {
        private String payMode;
        private String keyword;
        private Integer calcStatus;
        /** 数据来源（1-院内预判 2-医保端核定），空=全部 */
        private Integer source;
        private Integer pageNum = 1;
        private Integer pageSize = 20;
    }

    /**
     * 批量结算（billIds 为空取最近 50 张出院结算账单）
     */
    @Data
    public static class SettleBatch implements Serializable {
        private List<Long> billIds;
    }

    /**
     * 医保端核定结果（4101 结算清单上传后，医保经办机构回执里带回来的分组与金额）。
     *
     * <p>由 charge 域解析回执后原样投递，本类不做任何口径加工：金额是医保端算的，
     * 院内只负责与自己的预判并列落库。
     */
    @Data
    public static class InsurerResult implements Serializable {
        /** 出院结算账单 ID（biz_settlement_bill.id） */
        private Long settleBillId;
        /** 分组方案版本（医保端分组器版本，如 chs-drg-2.0） */
        private String version;
        /** 分组器名称 */
        private String grouperName;
        /** 病组/病种码（未入组 0000） */
        private String groupCode;
        /** 病组名称 */
        private String groupName;
        /** 权重 */
        private BigDecimal weight;
        /** 费率（元/权重） */
        private BigDecimal rate;
        /** 系数 */
        private BigDecimal coefficient;
        /** 病组支付标准（权重 × 费率 × 系数） */
        private BigDecimal standardAmount;
        /** 医保应付（核定拨付口径） */
        private BigDecimal payAmount;
        /** 实际住院费用（医保端清单合计） */
        private BigDecimal actualAmount;
        /** 盈亏 = 应付 - 实际（医保端给出，负数即亏损） */
        private BigDecimal profitAmount;
        /** 入组路径说明 */
        private String groupNote;
        /** 结算口径说明（低倍率/高倍率特例单议等） */
        private String settleNote;
    }

    /**
     * 特例单议创建
     */
    @Data
    public static class AppealCreate implements Serializable {
        @NotNull(message = "结算结果不能为空")
        private Long settleId;
        @NotNull(message = "申请类型不能为空")
        private Integer reasonType;
        private String reasonDesc;
    }

    /**
     * 特例单议审核
     */
    @Data
    public static class AppealReview implements Serializable {
        @NotNull(message = "申请单不能为空")
        private Long id;
        @NotNull(message = "审核结论不能为空")
        private Boolean approved;
        private String reviewRemark;
    }

    /**
     * 特例单议分页查询
     */
    @Data
    public static class AppealQuery implements Serializable {
        private String payMode;
        private String keyword;
        private Integer status;
        private Integer pageNum = 1;
        private Integer pageSize = 20;
    }
}

