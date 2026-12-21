package com.his.common.enums;

import org.apache.commons.lang3.StringUtils;

/**
 * 签名场景：说明"这一次签名是因为什么业务动作产生的"。
 *
 * <p><b>PIN 分级（{@code pinRequired}）</b>：签名值一律要留（可验真、防篡改），但"要不要本人当场输 PIN"
 * 按场景分级——
 * <ul>
 *   <li><b>false（过程签）</b>：报告书写、结果录入、申请单开立。操作员正在写东西，署名对象还没定稿，
 *       凭登录态用证书签即可；每写一份都弹 PIN 只会把人卡在弹框上。</li>
 *   <li><b>true（责任签）</b>：提交、归档、校对、开方、审方、报告审核、告知签发、审批。
 *       这些是对外/不可逆结论的责任落款，必须由本人确认（PIN 或 PIN 免输入窗口）。</li>
 * </ul>
 */
public enum SignSceneEnum {

    /**
     * 病历提交时，书写医生签名
     */
    SUBMIT(1, "提交签名", true),

    /**
     * 病历归档时补签（仅当提交时未签过；归档签名人不一定是书写医生）
     */
    ARCHIVE(2, "归档签名", true),

    /**
     * 医嘱开立时，开立医生签名 —— 过程签：执行链内部动作，医令本身不是对外文书
     */
    ORDER_CREATE(3, "开立签名", false),

    /**
     * 医嘱校对时，校对护士签名 —— 过程签：核对动作，不弹 PIN
     */
    ORDER_VERIFY(4, "校对签名", false),

    /**
     * 事后补签（管理员在签名验签页发起，必须写明原因）
     */
    MAKEUP(5, "补签", true),

    /**
     * 处方开立时，开方医师签名
     */
    RX_CREATE(6, "开方签名", true),

    /**
     * 处方审核时，审方药师签名（《处方管理办法》要求审方由药师完成，与发药是两道手）
     */
    RX_AUDIT(7, "审方签名", true),

    /**
     * 检查/检验报告出结果时，报告医师签名 —— 过程签：报告尚未定稿，不弹 PIN
     */
    REPORT_ISSUE(8, "报告签名", false),

    /**
     * 检查/检验报告审核时，审核医师签名 —— 责任签：这一下才是对外签发
     */
    REPORT_AUDIT(9, "报告审核签名", true),

    /**
     * 检查/检验申请单开立（送检提交）时，开单医师签名 —— 过程签：申请单不是署名文书
     */
    APPLY_CREATE(10, "申请开立签名", false),

    /**
     * 病危重通知签发时，告知医师电子签名（法定告知落款，sql/161）
     */
    NOTICE_ISSUE(11, "告知签发签名", true),

    /**
     * 病危重通知作废签名后的补签（内容冻结后重新落款）
     */
    NOTICE_MAKEUP(12, "告知补签", true),

    /**
     * 住院请假单医师批准时电子签名 —— 过程签：行政审批放行，不是对外医疗文书
     */
    LEAVE_APPROVE(13, "请假审批签名", false),

    /**
     * 病危重通知上级审签：主治及以上上级医师复核签名（与告知医师分离，sql/547）
     */
    NOTICE_SENIOR_REVIEW(14, "上级审签签名", true),

    /**
     * 出院记录 / 死亡记录上级审签：主治医师及以上复核签名
     * （《病历书写基本规范》要求出院记录由经治医师书写、上级医师审签，与书写医师分离）
     */
    RECORD_SENIOR_REVIEW(15, "病历上级审签", true);

    private final int code;
    private final String label;

    /**
     * 本场景是否必须由签名人本人输 PIN 确认（false = 过程签，凭登录态签）
     */
    private final boolean pinRequired;

    SignSceneEnum(int code, String label, boolean pinRequired) {
        this.code = code;
        this.label = label;
        this.pinRequired = pinRequired;
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public boolean isPinRequired() {
        return pinRequired;
    }

    public static SignSceneEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (SignSceneEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        if (null == code) {
            return StringUtils.EMPTY;
        }
        SignSceneEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        SignSceneEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }
}
