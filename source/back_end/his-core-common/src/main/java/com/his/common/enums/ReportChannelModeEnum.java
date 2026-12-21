package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 上报方式：同一份报文由人工带到对方系统录入，还是走接口直发。
 * 通道未接入时一律按手工，接口接入后由配置切换，业务侧不改。
 */
@Getter
public enum ReportChannelModeEnum {

    MANUAL(1, "手工上报"),
    AUTO(2, "接口直报");

    private final int code;
    private final String label;

    ReportChannelModeEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static ReportChannelModeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (ReportChannelModeEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /** 展示：合法→label；null/脏值→空串，绝不返回 null */
    public static String getLabel(Integer code) {
        ReportChannelModeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /** 调用方自带缺省文案 */
    public static String getLabel(Integer code, String defaultValue) {
        ReportChannelModeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /** 异常/审计：null/脏值→未知(n) */
    public static String getLabelOrUnknown(Integer code) {
        ReportChannelModeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
