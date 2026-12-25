package com.his.clinical.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 慢病档案复审明细：每次复审一条，存评估四项 + 复审前后有效期 + 结论。
 *
 * <p>档案表上的 review_count / last_review_time 只够回答「审过几次」，
 * 回答不了「这一次凭什么续期/为什么终止」，检查抽查要看的就是后者。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_chronic_review")
public class BizChronicReview extends BaseEntity {

    /** 逻辑删除标志（0 未删除 1 已删除） */
    @TableLogic
    private Integer delFlag;

    /** 复审意见 */
    private String remark;

    /** 慢病档案ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long recordId;

    /** 档案编号（快照） */
    private String recordNo;

    /** 患者ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long patientId;

    /** 患者姓名 */
    private String patientName;

    /** 慢病编码（ICD-10） */
    private String diseaseCode;

    /** 慢病名称 */
    private String diseaseName;

    /** 复审时间 */
    private LocalDateTime reviewTime;

    /** 复审人姓名 */
    private String reviewBy;

    /** 复审人ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reviewById;

    /** 复审科室ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reviewDeptId;

    /** 复审科室名称 */
    private String reviewDeptName;

    /** 复审前有效期截止日 */
    private LocalDate validBefore;

    /** 复审后有效期截止日（终止/作废时为空） */
    private LocalDate validAfter;

    /** 用药依从性（1-良好 2-一般 3-差） */
    private Integer compliance;

    /** 病情控制（1-达标 2-未达标） */
    private Integer controlStatus;

    /** 有无不良反应（0-无 1-有） */
    private Integer adverseFlag;

    /** 用药方案是否调整（0-未调整 1-已调整） */
    private Integer planAdjusted;

    /** 复审结论（1-续期 2-终止长处方 3-作废档案） */
    private Integer conclusion;
}
