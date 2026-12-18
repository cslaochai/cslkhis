package com.his.outpatient.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 急诊分诊级别上调通知的站内信业务上下文（随站内信下发）。
 * <p>带着 patientId 与急诊号，收件人点「处理」才能直接落到这位患者的档案/接诊页；
 * 以前 payload 传 null，深链只有类型没有患者，落页是一张与这条消息无关的默认队列。
 */
@Data
public class EmergencyLevelUpgradePayloadVO implements Serializable {

    /**
     * 患者姓名
     */
    private String patientName;

    /**
     * 患者ID（字符串：19 位雪花，走 JSON 数字会在浏览器丢精度）
     */
    private String patientId;

    /**
     * 急诊号
     */
    private String emergencyNo;

    /**
     * 就诊科室名称
     */
    private String deptName;

    /**
     * 上调前的分级文案
     */
    private String beforeLevelText;

    /**
     * 上调后的分级文案
     */
    private String afterLevelText;

    /**
     * 复评时的 MEWS 评分
     */
    private Integer mewsScore;

    /**
     * 发出这条通知时的急诊状态文案（候诊/诊治中/转住院……）
     */
    private String statusText;
}
