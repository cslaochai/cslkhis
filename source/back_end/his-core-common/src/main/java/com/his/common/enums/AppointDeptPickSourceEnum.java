package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 挂号科室选择来源：这一格记的是「这个科是谁定的」，不是业务状态。
 *
 * <p>用途：统计就诊科室指引的采纳率（系统建议 2 vs 患者自述 1），复盘挂错科时能看出
 * 「窗口自己挑的」还是「患者报的」；复诊号 4 的科来自原病历，不属于窗口判断。
 */
@Getter
public enum AppointDeptPickSourceEnum {

    PATIENT(1, "患者自述"),
    SYSTEM_SUGGEST(2, "系统建议"),
    GUIDE(3, "导诊建议"),
    REVISIT(4, "复诊");

    private final int code;
    private final String label;

    AppointDeptPickSourceEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static AppointDeptPickSourceEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (AppointDeptPickSourceEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /**
     * 展示：合法→label；null/脏值→空串
     */
    public static String getLabel(Integer code) {
        AppointDeptPickSourceEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /**
     * 调用方自带缺省文案
     */
    public static String getLabel(Integer code, String defaultValue) {
        AppointDeptPickSourceEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }
}
