package com.his.inpatient.vo;

import lombok.Data;

/**
 * VTE 看板「本月事件」一次聚合的结果：院内新发 VTE 人数、出血人数。
 *
 * <p>两条计数原来各打一条 SQL 扫 {@code biz_vte_event}，只差 event_type 与 onset_type 条件；
 * 合并后同一次扫表里用两个 DISTINCT CASE 分别取去重人数（口径与合并前逐项一致：
 * VTE 认 event_type 1/2 且 onset_type=1，出血认 event_type=3 且不看 onset_type）。
 */
@Data
public class VteEventCountVO {

    /** 本月确诊的院内新发 VTE 人数 */
    private Long vteCount;

    /** 本月确诊的出血人数 */
    private Long bleedCount;
}
