package com.his.inpatient.support;

import com.his.common.enums.NursingAssessRiskLevelEnum;
import com.his.common.enums.NursingAssessTypeEnum;

/**
 * 护理量表复评间隔（小时）。
 * <p>
 * 集中一处是为了跟护理部的制度文件对齐，不要在调用点散写数字：
 * <ul>
 *   <li>Braden / Morse / 管路滑脱：高风险及以上<b>每班</b>（8h）、中风险每日（24h）、低风险 72h；</li>
 *   <li>NRS 疼痛：≥4 分（中风险起）每班 8h，≤3 分每日 24h；</li>
 *   <li>Caprini：高危及以上每日 24h，中低危 72h（入院评一次，术后、病情变化再评）。</li>
 * </ul>
 * 这里只做「隔多久该复评」的判定，不判断该不该评 —— 哪个患者要做哪几类量表
 * 由入院路径与病情决定（无管路不做管路评估、非手术不常规做 Caprini），
 * 所以护士站待办只对「已经评过的类型」催复评。
 */
public final class NursingAssessmentReviewRules {

    /** 每班 8 小时（高风险及以上） */
    public static final int SHIFT_HOURS = 8;

    /** 每日 24 小时 */
    public static final int DAY_HOURS = 24;

    /** 三天 72 小时（低风险） */
    public static final int LOW_RISK_HOURS = 72;

    private NursingAssessmentReviewRules() {
    }

    /**
     * 该类量表在当前风险等级下的复评间隔（小时）。
     *
     * @param assessType 评估类型码值，空按每日兜底
     * @param riskLevel  风险等级码值，空按低风险兜底
     */
    public static int reviewHours(Integer assessType, Integer riskLevel) {
        NursingAssessTypeEnum type = NursingAssessTypeEnum.fromCode(assessType);
        NursingAssessRiskLevelEnum risk = NursingAssessRiskLevelEnum.fromCode(riskLevel);
        int level = risk == null ? NursingAssessRiskLevelEnum.LOW.getCode() : risk.getCode();
        boolean high = level >= NursingAssessRiskLevelEnum.HIGH.getCode();
        boolean medium = level == NursingAssessRiskLevelEnum.MEDIUM.getCode();
        if (type == null) {
            return DAY_HOURS;
        }
        return switch (type) {
            case PRESSURE_ULCER, FALL, TUBE -> high ? SHIFT_HOURS : (medium ? DAY_HOURS : LOW_RISK_HOURS);
            case PAIN -> level >= NursingAssessRiskLevelEnum.MEDIUM.getCode() ? SHIFT_HOURS : DAY_HOURS;
            case VTE -> high ? DAY_HOURS : LOW_RISK_HOURS;
        };
    }
}