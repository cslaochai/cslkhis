package com.his.inpatient.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 出院前护理核查（<b>只提醒不拦截</b>）。
 * <p>
 * 出院本身的两道硬闸是「先结算」和「已签出院评估」，护理侧不再加闸 ——
 * 这张单子回答的是「这次住院护理上有没有明显没留下痕迹的地方」，
 * 由病区自己决定补不补，不阻断出院。
 */
@Data
public class NursingDischargeCheckVO {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long admissionId;

    /**
     * 护理专项评估单总数（5 类合计）
     */
    private Integer assessmentCount;

    /**
     * 最近一次护理评估时间
     */
    private LocalDateTime lastAssessTime;

    /**
     * 最近一次护理评估距今的小时数（无评估时为 null）
     */
    private Integer lastAssessHours;

    /**
     * 超过复评间隔还没复评的高风险量表（如「Braden 压疮、Morse 跌倒」），无则空串
     */
    private String highRiskPendingTypes;

    /**
     * 护理文书条数（三测单 / 护理记录 / 生命体征）
     */
    private Integer nursingRecordCount;

    /**
     * 最近一条护理文书时间
     */
    private LocalDateTime lastRecordTime;

    /**
     * 提示语（前端按条渲染，空数组 = 护理侧无异常）
     */
    private List<String> hints;
}