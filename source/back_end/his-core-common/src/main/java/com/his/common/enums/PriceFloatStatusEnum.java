package com.his.common.enums;

import org.apache.commons.lang3.StringUtils;

/**
 * 浮动定价申请单状态。
 *
 * <p>状态机：草稿(0) → 提交 → 待审批(1) → 通过(2) / 驳回(3)；草稿与待审批都可以撤回(4)。
 * 只有「已通过」才回写价表并写调价历史；驳回与撤回都不动价格——宁可价格没调成，
 * 也不能留下一条「审批没通过但价已经变了」的记录。
 */
public enum PriceFloatStatusEnum {

    DRAFT(0, "草稿"),
    PENDING(1, "待审批"),
    APPROVED(2, "已通过"),
    REJECTED(3, "已驳回"),
    WITHDRAWN(4, "已撤回");

    private final int code;
    private final String desc;

    PriceFloatStatusEnum(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public Integer getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static PriceFloatStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (PriceFloatStatusEnum item : values()) {
            if (code == item.code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        PriceFloatStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.desc;
    }

    public static String getLabelOrUnknown(Integer code) {
        PriceFloatStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.desc;
    }
}