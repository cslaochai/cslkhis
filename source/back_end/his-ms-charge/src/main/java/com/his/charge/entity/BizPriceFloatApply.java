package com.his.charge.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 政府指导价浮动定价申请单。
 *
 * <p>业务含义：省医保局的文件只定「基准价 + 浮动区间」（例如手术费一级基准 600 元、区间下浮 10% 上浮 15%），
 * 医院想按区间内的某个价位执行，必须走一张申请单留痕——谁提的、按什么文号、浮了百分之几、谁批的。
 * 审批通过才回写价表并写一条调价历史，形成「文件 → 申请 → 执行价」的完整证据链。
 *
 * <p>基准价与浮动区间在本表做快照，不依赖价表当前值：调价文件换了以后，历史单据仍能还原当时的判定依据。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_price_float_apply")
public class BizPriceFloatApply extends BaseEntity {

    /**
     * 单据类型：0-直接调价（无区间，凭政策文件调） 1-区间浮动（政府指导价在省定区间内选价）
     */
    private Integer changeType;

    /**
     * 审批层级：1-物价科负责人复核 2-分管副院长审批 3-价格管理委员会（按 sys_price_approval_rule 命中）
     */
    private Integer approvalLevel;

    /**
     * 申请单号：FP + yyyyMMdd + 4 位
     */
    private String applyNo;

    /**
     * 价表类型（与 PriceMapper 一致）：DRUG / CONSUMABLE / INSPECTION / LABORATORY / TREATMENT
     */
    private String itemType;

    /**
     * 价表行 ID
     */
    private Long itemId;

    /**
     * 项目编码
     */
    private String itemCode;

    /**
     * 项目名称（冗余，价表改名后单据仍可读）
     */
    private String itemName;

    /**
     * 价格属性，见 PriceTypeEnum：1-政府指导价 2-市场调节价 3-试行价
     */
    private Integer priceType;

    /**
     * 省级基准价（快照）
     */
    private BigDecimal basePrice;

    /**
     * 申请前的本院执行价
     */
    private BigDecimal currentPrice;

    /**
     * 申请执行价
     */
    private BigDecimal applyPrice;

    /**
     * 浮动率 = 申请执行价 / 基准价，1.0000 表示不浮动
     */
    private BigDecimal floatRate;

    /**
     * 允许区间下限系数（快照，0.9000 = 最多下浮 10%）
     */
    private BigDecimal lowRate;

    /**
     * 允许区间上限系数（快照，1.1500 = 最多上浮 15%）
     */
    private BigDecimal highRate;

    /**
     * 定价依据文号（如「湘医保发〔2026〕XX 号」）
     */
    private String basisDoc;

    /**
     * 浮动理由
     */
    private String reason;

    /**
     * 状态，见 PriceFloatStatusEnum：0-草稿 1-待审批 2-已通过 3-已驳回 4-已撤回
     */
    private Integer status;

    /**
     * 提交人ID（员工ID）
     */
    private Long submitById;

    /**
     * 提交人姓名
     */
    private String submitBy;

    /**
     * 提交时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime submitTime;

    /**
     * 审批人ID（员工ID）
     */
    private Long approveById;

    /**
     * 审批人姓名
     */
    private String approveBy;

    /**
     * 审批时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime approveTime;

    /**
     * 审批意见
     */
    private String approveOpinion;

    /**
     * 生效时间（审批通过即生效，预留未来生效日）
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime effectiveTime;

    /**
     * 删除标志：0-正常 1-删除
     */
    @TableLogic
    private Integer delFlag;

    /**
     * 备注
     */
    private String remark;
}