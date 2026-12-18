package com.his.charge.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 市场调节价备案件（体检套餐、特需服务、自主定价的诊疗项目）。
 *
 * <p>业务含义：市场调节价医院可以自己定，但不是「定了就能收」。规矩是三句话——
 * 成本可查（要有成本测算）、价格要报（向医保局/卫健委托底备案）、对外要挂（经营场所与官网公示）。
 * 本表把这四件事钉在一起，公示期满才允许置为「已生效」。
 *
 * <p>锁价期：备案后 12 个月内不得再次调价（各地文件普遍如此），用 lockUntil 兜住，
 * 调价时先看这张表有没有未到期的备案件。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_price_filing")
public class BizPriceFiling extends BaseEntity {

    /**
     * 备案件号：BF + yyyyMMdd + 4 位
     */
    private String filingNo;

    /**
     * 标的类型：1-诊疗/检查/治疗项目（对应 sys_treatment_item 等价表） 2-体检套餐（对应 sys_checkup_package）
     */
    private Integer subjectType;

    /**
     * 标的主键
     */
    private Long subjectId;

    /**
     * 标的编码
     */
    private String subjectCode;

    /**
     * 标的名称
     */
    private String subjectName;

    /**
     * 价格属性，见 PriceTypeEnum：2-市场调节价 3-试行价
     */
    private Integer priceType;

    /**
     * 备案价格（拟执行价）
     */
    private BigDecimal price;

    /**
     * 成本测算金额（公示材料里要能算清楚成本，否则被认定「价格欺诈」）
     */
    private BigDecimal costAmount;

    /**
     * 备案机关（如「长沙市医疗保障局」）
     */
    private String filingAuthority;

    /**
     * 备案机关给出的备案编号（对方系统的编号，本地件号另算）
     */
    private String extFilingNo;

    /**
     * 备案日期
     */
    private LocalDate filingDate;

    /**
     * 公示渠道（如「医院官网 / 门诊大厅公示栏 / 微信公众号」）
     */
    private String publishChannel;

    /**
     * 公示开始日期
     */
    private LocalDate publishStart;

    /**
     * 公示结束日期（应 ≥ 开始 + 7 个工作日）
     */
    private LocalDate publishEnd;

    /**
     * 状态，见 PriceFilingStatusEnum：0-草稿 1-已备案 2-公示中 3-已生效 4-已失效
     */
    private Integer status;

    /**
     * 锁价截止日（备案日 + 12 个月，期间不得再调价）
     */
    private LocalDate lockUntil;

    /**
     * 财务复核状态，见 PriceFilingReviewStatusEnum：0-待复核 1-复核通过 2-复核驳回。
     * 未通过复核不得对外公示（publish 前置校验），复核动作在统一待办完成。
     */
    private Integer reviewStatus;

    /**
     * 提交复核时间（防重复提交：待复核且已有提交时间即视为在审）
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewSubmitTime;

    /**
     * 复核人ID
     */
    private Long reviewById;

    /**
     * 复核人姓名
     */
    private String reviewBy;

    /**
     * 复核时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime reviewTime;

    /**
     * 复核意见（驳回时必填，列宽 varchar(500)）
     */
    private String reviewOpinion;

    /**
     * 公示快照/附件地址（公示页面 PDF 或截图存档）
     */
    private String attachmentUrl;

    /**
     * 失效时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireTime;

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