package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 医用气体监测点位层级。
 * <p>
 * 真实医院的医用气体监测是两级：区域报警器（装在护士站/麻醉值班室，监测该区域二级减压箱
 * 出口压力）与终端传感器（吊塔/治疗带内置，选配）。GB 50751 强制的是区域报警，因此台账户上
 * 区域点是主体、终端点只做抽样，两类点混在一张表里靠本枚举区分。
 */
@Getter
public enum GasPointLevelEnum {

    AREA(1, "区域报警"),
    TERMINAL(2, "终端监测");

    private final int code;
    private final String label;

    GasPointLevelEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static GasPointLevelEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (GasPointLevelEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    // 展示口径：脏码值出空串；要看原始码值走 getLabelOrUnknown
    public static String getLabel(Integer code) {
        GasPointLevelEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        GasPointLevelEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        GasPointLevelEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
