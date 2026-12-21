package com.his.inpatient.vo;

import lombok.Data;

/**
 * VTE 看板「在院视角」一次聚合的结果：在院人数、已评估、中高危、中高危未落实。
 *
 * <p>原来这四个数分别打四条 SQL，每条都扫一遍 {@code biz_admission} 并用 EXISTS 子查询
 * 追护理评估表；合并后同一次扫表里用 CASE 各算一个，语义逐项保持：
 * ① inHospital = 在院住院记录数；② assessed = 存在任一 VTE 评估（assess_type=4）；
 * ③ highRisk = 最近一次 VTE 评估 risk_level ≥ 2；④ pending = ③ 且没有任何一条已执行的预防措施。
 */
@Data
public class VteInHospitalStatVO {

    /** 在院人数 */
    private Long inHospital;

    /** 已做过 VTE 评估的在院人数 */
    private Long assessed;

    /** 最近一次评估为中高危的在院人数 */
    private Long highRisk;

    /** 中高危且一条预防措施都没落实的在院人数 */
    private Long pending;
}
