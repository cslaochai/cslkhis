package com.his.inpatient.vo;

import lombok.Data;

/**
 * 病危重通知「上级审签」待办消息的结构化负载（sys_message.payload）。
 *
 * <p>收件箱只渲染 chips、不查库，所以「这是谁的通知单、几点告知、谁来签」必须自带；
 * patientId 用 String——payload 走 hutool JSON、不过 Jackson，19 位雪花落成数字就丢精度了。
 */
@Data
public class CriticalNoticeReviewPayloadVO {

    /**
     * 患者ID（雪花ID字符串）
     */
    private String patientId;

    /**
     * 患者姓名
     */
    private String patientName;

    /**
     * 住院号
     */
    private String admissionNo;

    /**
     * 通知单号
     */
    private String noticeNo;

    /**
     * 通知类别（病危 / 病重）
     */
    private String noticeTypeText;

    /**
     * 开单科室
     */
    private String deptName;

    /**
     * 病区
     */
    private String wardName;

    /**
     * 床位号
     */
    private String bedNo;

    /**
     * 告知医师姓名
     */
    private String doctorName;
}
