package com.his.common.enums;

import lombok.Getter;

/**
 * 体检报告状态（总检-终审两级签发）
 *
 * <p>与登记状态分离：登记 3 只管「结果齐了、等医生总检」，报告自己的流转在这里。
 * 4-已出报告只由「2-已签发」回写，草稿/待审核都不算出具。</p>
 */
@Getter
public enum CheckupReportStatusEnum {

    DRAFT(0, "草稿"),
    PENDING_AUDIT(1, "待审核"),
    ISSUED(2, "已签发"),
    RETURNED(3, "已退回");

    private final int code;
    private final String label;

    CheckupReportStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static CheckupReportStatusEnum fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (CheckupReportStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        CheckupReportStatusEnum item = fromCode(code);
        return item == null ? "" : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        CheckupReportStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未生成" : "未知(" + code + ")") : item.label;
    }
}