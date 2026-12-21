package com.his.common.enums;

import org.apache.commons.lang3.StringUtils;

/**
 * 欠费处置申请状态枚举（落在欠费处置申请单的申请状态列）。
 *
 * <p>流转：1-待审批（审批中）→ 2-待核销（审批通过，等财务科执行落账）→ 3-已核销；
 * 审批被驳回落 4-已驳回，申请人可改单重提；1/2 态可作废，作废后落 5-已作废。
 * 只有 3-已核销 的金额才会从欠费口径里扣减，其余状态都不动欠费额。
 */
public enum ArrearsDisposalStatusEnum {

    PENDING_AUDIT(1, "待审批"),
    PENDING_WRITE_OFF(2, "待核销"),
    WRITTEN_OFF(3, "已核销"),
    REJECTED(4, "已驳回"),
    DISCARDED(5, "已作废");

    private final Integer code;
    private final String label;

    ArrearsDisposalStatusEnum(Integer code, String label) {
        this.code = code;
        this.label = label;
    }

    public Integer getCode() {
        return code;
    }

    /**
     * 还"活着"的申请（未驳回、未作废、未核销）：改单重提与作废只允许作用在这两态
     */
    public static boolean isInflight(Integer code) {
        return PENDING_AUDIT.getCode().equals(code) || PENDING_WRITE_OFF.getCode().equals(code);
    }

    /**
     * 展示：合法→文案；null/脏值→空串，绝不返回 null
     */
    public static String getLabel(Integer code) {
        ArrearsDisposalStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        ArrearsDisposalStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /**
     * 异常/审计口径：null/脏值→未知(n)，保留原始码值便于排查
     */
    public static String getLabelOrUnknown(Integer code) {
        ArrearsDisposalStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }

    public static ArrearsDisposalStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (ArrearsDisposalStatusEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }
}
