package com.his.patient.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 患者主索引「质量问题」四类计数（Mapper 直达，不外露给前端）。
 *
 * <p>四类与查重口径严格同源：前三类是"重复键"，第四类是"缺证件"。
 * 分开出 VO 是为了让 Controller 交出带文案的清单（{@link PatientQualityIssueVO}），
 * 而不是把 count 的 key 当契约甩给前端。
 */
@Data
public class PatientQualityIssueStatVO implements Serializable {

    /**
     * 身份证号重复组数（强依据）
     */
    private Long idCardDupGroups;

    /**
     * 姓名+性别+出生日期重复组数（无身份证佐证）
     */
    private Long nameBirthDupGroups;

    /**
     * 手机号被多人共用的组数（默认不应合并）
     */
    private Long phoneSharedGroups;

    /**
     * 缺证件号码的档案数
     */
    private Long idCardMissing;
}
