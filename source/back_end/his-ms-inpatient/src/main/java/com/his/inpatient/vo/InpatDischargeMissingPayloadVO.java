package com.his.inpatient.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 出院记录「应建而未建」催办消息的业务上下文载荷（消息中心点开提醒时渲染摘要 chip）。
 */
@Data
public class InpatDischargeMissingPayloadVO implements Serializable {

    /**
     * 患者姓名
     */
    private String patientName;

    /**
     * 住院号（本类缺陷没有任何文书号，用住院号定位是哪一次住院）
     */
    private String admissionNo;

    /**
     * 科室名称
     */
    private String deptName;

    /**
     * 出院时间
     */
    private String dischargeTime;

    /**
     * 已超时时长（小时）
     */
    private Long overdueHours;
}
