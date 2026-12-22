package com.his.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 急诊交班类型 —— 一张交班单到底是「班次交接」还是「班内责任过户」的唯一码值（0-1）。
 *
 * <p>这两种事在临床上不是一回事，混在一张表里读出来的结果就是「节拍乱」：
 * <ul>
 *   <li><b>班次交班</b>：班次边界（08:00 / 16:00 / 00:00）的制度性交接，科室级、一班一张，
 *       接班人必须是下一班在岗医生，台账上应当一天三行、跨度 8 小时；</li>
 *   <li><b>班内过户</b>：抢救分身、同班互助、提前下班时把责任转给同班同事，
 *       事件性、随时发生、只约束「接班人此刻在岗」，不参与节拍统计。</li>
 * </ul>
 */
@Getter
@AllArgsConstructor
public enum EmergencyHandoverTypeEnum {

    /**
     * 0-班次交班（班次边界，科室级，一班一张）
     */
    SHIFT(0, "班次交班"),

    /**
     * 1-班内过户（随时发生，个人级，一人可多张）
     */
    TRANSFER(1, "班内过户");

    /**
     * 类型码
     */
    private final int code;

    /**
     * 类型文案
     */
    private final String label;

    public static EmergencyHandoverTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (EmergencyHandoverTypeEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /**
     * 展示：合法→label；null/脏值→空串，绝不返回 null
     */
    public static String getLabel(Integer code) {
        EmergencyHandoverTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        EmergencyHandoverTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /**
     * 异常/审计：null/脏值→未知(n)，保留原始码值便于排查，绝不喂前端展示
     */
    public static String getLabelOrUnknown(Integer code) {
        EmergencyHandoverTypeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}