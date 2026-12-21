package com.his.charge.vo;

import lombok.Data;

/**
 * DRG 自动补跑候选（内部取值对象，不出 Controller、不进 JSON）。
 *
 * <p>两类候选共用：①已出院、主诊断已编码但还没有分组结果 → 直接补跑入组；
 * ②已出院、主诊断编码为空 → 补跑不了，转「编码待办」。
 */
@Data
public class DrgRegroupCandidateVO {

    /**
     * 病案首页ID（= biz_drg_sim_result.summary_id，也是待办的 bizId）
     */
    private Long summaryId;

    /**
     * 住院 encounterId（= biz_inpatient_summary.admission_id，分组入口用它）
     */
    private Long admissionId;

    /**
     * 患者ID（待办 payload 必须带，否则消息点进去找不到人）
     */
    private Long patientId;

    /**
     * 患者姓名
     */
    private String patientName;

    /**
     * 首页主诊断编码（为空即「未编码」候选）
     */
    private String mainDiagCode;
}
