package com.his.spi.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 住院病案首页的就绪快照（跨模块只读，不暴露首页实体）。
 *
 * <p>用途：出院结算的前置校验 —— 医保上传、DRG 分组、结算清单都以<b>首页主诊断 ICD 编码</b>为准，
 * 没有编码的病例出院结算是过不去的（不是"以后再补"的事）。
 */
@Data
public class InpatientSummaryBriefVO implements Serializable {

    /**
     * 病案首页ID
     */
    private Long summaryId;

    /**
     * 首页状态（0-草稿 1-待审 2-已提交）
     */
    private Integer summaryStatus;

    /**
     * 主诊断ICD编码
     */
    private String mainDiagnosisCode;

    /**
     * 主诊断名称
     */
    private String mainDiagnosisName;

    /**
     * 出院时间（首页快照）
     */
    private LocalDateTime dischargeTime;

    /**
     * 出院的出院记录ID（已签名那条；没有为 null）
     */
    private Long dischargeRecordId;
}
