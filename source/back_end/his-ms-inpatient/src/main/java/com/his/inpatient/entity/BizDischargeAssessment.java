package com.his.inpatient.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.his.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 出院评估单：医生逐项确认出院标准后的结论与签名。
 * <p>
 * 只有 status=1（已签）的单子才是 discharge 的门闩依据；草稿不作数。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_discharge_assessment")
public class BizDischargeAssessment extends BaseEntity {

    /** 入院ID */
    private Long admissionId;

    /** 患者ID */
    private Long patientId;

    /** 临床路径入径记录ID，未入径为空 */
    private Long pathwayEnrollId;

    /** 评估时点 */
    private LocalDateTime assessTime;

    /** 评估医生ID */
    private Long assessorId;

    /** 评估医生姓名 */
    private String assessorName;

    /** 逐项结果 JSON（code/label/value/threshold/met/evidence） */
    private String itemsJson;

    /** 结论：0-未判定 1-符合 2-不符合 3-需上级确认 */
    private Integer conclusion;

    /** 结论说明 */
    private String conclusionNote;

    /** 医生签名 */
    private String signature;

    /** 签名时间 */
    private LocalDateTime signedTime;

    /** 上级复签人ID */
    private Long seniorReviewerId;

    /** 上级复签人姓名 */
    private String seniorReviewerName;

    /** 上级复签时间 */
    private LocalDateTime seniorReviewTime;

    /** 状态：0-草稿 1-已签 2-作废 */
    private Integer status;

    /** 规则版本 */
    private String evaluatorVersion;

    @TableLogic
    private Integer delFlag;

    private String remark;
}
