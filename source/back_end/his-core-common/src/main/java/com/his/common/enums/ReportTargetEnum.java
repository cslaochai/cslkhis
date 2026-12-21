package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 对外报文目标方：一份报文的法定收件单位，一单只面向一个目标方。
 * 码值与 biz_report 系列台账的 target_code 列对齐。
 */
@Getter
public enum ReportTargetEnum {

    CDC_INFECTIOUS(1, "疾控中心（传染病直报）"),
    CDC_DEATH(2, "疾控中心（死因监测）"),
    HEALTH_COMMISSION(3, "卫生健康委"),
    INSURANCE(4, "医疗保障局"),
    NMPA(5, "药品监督管理局"),
    PUBLIC_SECURITY(6, "公安局"),
    CIVIL_AFFAIRS(7, "民政局"),
    ECO_ENVIRONMENT(8, "生态环境局");

    private final int code;
    private final String label;

    ReportTargetEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static ReportTargetEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (ReportTargetEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /** 展示：合法→label；null/脏值→空串，绝不返回 null */
    public static String getLabel(Integer code) {
        ReportTargetEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /** 调用方自带缺省文案 */
    public static String getLabel(Integer code, String defaultValue) {
        ReportTargetEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /** 异常/审计：null/脏值→未知(n)，保留原始码值便于排查，绝不喂前端展示 */
    public static String getLabelOrUnknown(Integer code) {
        ReportTargetEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
