package com.his.outpatient.support;

import com.his.common.exception.BusinessException;
import com.his.common.util.NumUtil;

/**
 * 门诊号源上限：一条排班能放多少号、一个医生一天最多多少号。
 *
 * <p>口径按真实门诊诊次定：**一条排班 = 一个出诊诊次 = 20 个号**
 * （15 分钟一个患者，08:00-12:00 正好 4 小时）；一个医生一天**最多 40 个号**，
 * 也就是「上午 20 + 下午 20」两条排班——不是一条全天班放 40。
 *
 * <p>为什么必须有上限：号源数是「这个医生允不允许被挂这么多患者」的闸门。
 * 没有闸门时，排班表单填 999 就真出 999 个号；仿真一路补号能把一条全天班加到 150 个，
 * 挂号看板上一个医生一天 90 个号——患者挂得进来、医生看不完，整条链路的数据都是假的。
 * 上限**不能靠加号突破**：加号只是把余量提前放出来，天花板仍是 20 / 40。
 */
public final class OpdSourceQuota {

    /** 一条排班（一个出诊诊次）的最大号源数：15 分钟一个患者 × 4 小时。 */
    public static final int PER_SHIFT_MAX = 20;

    /** 一个医生一天的最大号源数：上午 20 + 下午 20。 */
    public static final int PER_DAY_MAX = 40;

    private OpdSourceQuota() {
    }

    /**
     * 校验一条排班的号源数没超过诊次上限（20）。
     *
     * @param totalSource 总号源数（null 视为 0，不拦）
     * @param action      动作名（新增/修改/批量新增…），只用于报错文案
     */
    public static void checkShift(Integer totalSource, String action) {
        int total = NumUtil.orZero(totalSource);
        if (total > PER_SHIFT_MAX) {
            throw new BusinessException(action + "：一条排班最多放 " + PER_SHIFT_MAX
                    + " 个号（一个出诊诊次，15 分钟一个患者）。一天要放 40 个号，请拆成「上午门诊 + 下午门诊」两条排班");
        }
    }

    /**
     * 校验这位医生当天所有排班的号源合计没超过日上限（40）。
     *
     * @param otherDayTotal 同医生同一天**其它**排班已有的号源合计（修改时排除自己）
     * @param totalSource   本次这条排班的号源数
     * @param action        动作名，只用于报错文案
     */
    public static void checkDayTotal(int otherDayTotal, Integer totalSource, String action) {
        int total = otherDayTotal + NumUtil.orZero(totalSource);
        if (total > PER_DAY_MAX) {
            throw new BusinessException(action + "：该医生当天号源合计 " + total + " 个，超过上限 " + PER_DAY_MAX
                    + "（上午 " + PER_SHIFT_MAX + " + 下午 " + PER_SHIFT_MAX + "）：请减少号源或拆到别的日期");
        }
    }

    /** 该行还能不能再加号（加号不突破单条上限）。 */
    public static boolean canAddMore(Integer totalSource) {
        return NumUtil.orZero(totalSource) < PER_SHIFT_MAX;
    }
}