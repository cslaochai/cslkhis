package com.his.outpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

/**
 * 急诊分诊复评到期待办负载（站内信 payload，与急诊待办消息卡片同构）
 */
@Data
public class EmergencyReevalDuePayloadVO {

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
     * 分诊级别文案
     */
    private String triageLevelText;

    /**
     * 分诊级别码（1-I 2-II 3-III 4-IV；历史消息可能为 null）
     */
    private Integer triageLevel;

    /**
     * 复评可选级别（服务端已按「只升不降」过滤）
     */
    private java.util.List<EmergencyReevalOptionVO> levelOptions;

    /**
     * 复评可选意识状态（AVPU 四档）
     */
    private java.util.List<EmergencyReevalOptionVO> consciousnessOptions;

    /**
     * 就诊科室名称
     */
    private String deptName;

    /**
     * 已候诊分钟数
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long waitMinutes;

    /**
     * 应接诊时限（分钟）
     */
    private Integer targetSeeMinutes;

    /**
     * 登记/上次复评时的 MEWS 评分（分诊台复评时的参照）
     */
    private Integer mewsScore;
}
