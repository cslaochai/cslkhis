package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 口腔牙位状态枚举：一颗牙当前处于什么状态，落库在 {@code biz_dental_exam.teeth_json} 的 status 字段。
 *
 * <p>码值按口腔科病历常见书写归并。**「正常」是显式码值而不是留空**：留空会让「检查过、牙是好的」
 * 和「还没检查这颗牙」混成同一个值，牙位图上分不出白区是正常还是未查。
 *
 * <p>牙位编码本身（FDI 二位数字，如 16/31）不是码值、不进枚举：它是解剖标识而非取值集合，
 * 前端牙位图按固定 32 格排布，后端只做字符串校验。
 */
@Getter
public enum DentalToothStatusEnum {

    NORMAL(1, "正常"),
    CARIES(2, "龋齿"),
    FILLED(3, "充填体"),
    MISSING(4, "缺失"),
    CROWN(5, "冠修复"),
    ROOT_CANAL(6, "根管治疗后"),
    IMPLANT(7, "种植体"),
    IMPACTED(8, "阻生"),
    TO_EXTRACT(9, "待拔除");

    private final int code;
    private final String label;

    DentalToothStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static DentalToothStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (DentalToothStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /**
     * 展示用：合法返回文案，null/脏值返回空串，绝不返回 null。
     */
    public static String getLabel(Integer code) {
        DentalToothStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /**
     * 调用方自带缺省文案（牙位图未检查的格子传「未查」）。
     */
    public static String getLabel(Integer code, String defaultValue) {
        DentalToothStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /**
     * 异常/审计/排查用：null 与脏值保留原始码值，禁止喂前端展示。
     */
    public static String getLabelOrUnknown(Integer code) {
        DentalToothStatusEnum item = fromCode(code);
        if (item != null) {
            return item.label;
        }
        return code == null ? "未知" : "未知(" + code + ")";
    }

    /**
     * 是否属于异常牙位（正常之外的都算，牙位图列表用来报「异常 n 颗」）。
     */
    public boolean isAbnormal() {
        return this != NORMAL;
    }
}
