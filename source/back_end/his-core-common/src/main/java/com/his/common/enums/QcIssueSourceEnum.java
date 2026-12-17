package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 质控缺陷来源枚举（biz_quality_control_issue.source）
 * <p>
 * 机器规则跑出来的缺陷与人审补录的缺陷同表同列，靠这一列区分：
 * 机器条目随质控单（qc_id）归属，人工条目随三级流转单（flow_id）归属。
 */
@Getter
public enum QcIssueSourceEnum {

    MACHINE(1, "机器规则"),
    MANUAL(2, "人工录入");

    private final int code;
    private final String label;

    QcIssueSourceEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static QcIssueSourceEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (QcIssueSourceEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串
    public static String getLabel(Integer code) {
        QcIssueSourceEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        QcIssueSourceEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        QcIssueSourceEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
