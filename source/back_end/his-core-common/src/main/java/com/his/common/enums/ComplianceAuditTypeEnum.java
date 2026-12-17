package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 医保合规审核类型（对应 biz_yb_compliance_audit.audit_type）
 *
 * <p>码值口径与 05-医保领域 DDL 列注释逐字一致：
 * 1-结算前自查（人工点按钮或报盘前自动补审）、2-批量筛查、3-医保反馈复核。
 */
@Getter
public enum ComplianceAuditTypeEnum {

    SELF_CHECK(1, "结算前自查"),
    BATCH_SCREEN(2, "批量筛查"),
    INSURER_FEEDBACK(3, "医保反馈复核");

    private final int code;
    private final String label;

    ComplianceAuditTypeEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static ComplianceAuditTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (ComplianceAuditTypeEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /** 展示：合法→label；null/脏值→空串 */
    public static String getLabel(Integer code) {
        ComplianceAuditTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /** 调用方自带缺省文案 */
    public static String getLabel(Integer code, String defaultValue) {
        ComplianceAuditTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /** 异常/审计：null/脏值→未知(n)，保留原始码值便于排查 */
    public static String getLabelOrUnknown(Integer code) {
        ComplianceAuditTypeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
