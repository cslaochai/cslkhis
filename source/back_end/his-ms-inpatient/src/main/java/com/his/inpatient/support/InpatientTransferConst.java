package com.his.inpatient.support;

/**
 * 换床的业务码与口径常量。
 */
public final class InpatientTransferConst {

    /**
     * 跨医疗组换床需要二次确认（与 {@code EmrSubmitConst.QC_CONFIRM_CODE} 同一语义：
     * 服务端已经算清「换到哪个组、会改谁」，界面要把这件事讲给操作员听，
     * 拿到同意后带 {@code changeTeam=true} 重发同一体，不是失败码）。
     */
    public static final int TEAM_CONFIRM_CODE = 409;

    private InpatientTransferConst() {
    }
}
