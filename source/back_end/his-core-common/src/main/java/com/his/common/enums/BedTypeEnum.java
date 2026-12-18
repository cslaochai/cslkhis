package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 床位类型枚举（normal-普通 RESCUE-抢救 OBSERVE-留观 MONITOR-监护 ICU-重症 VIP-特需）
 * 与 sys_dict_data.dict_type='his_bed_type' 逐项对应；抢救/留观为急诊科内功能区床位（卫医政发〔2009〕50 号），不是独立科室
 */
@Getter
public enum BedTypeEnum {

    NORMAL("normal", "普通"),
    RESCUE("RESCUE", "抢救"),
    OBSERVE("OBSERVE", "留观"),
    MONITOR("MONITOR", "监护"),
    ICU("ICU", "重症"),
    VIP("VIP", "特需");

    private final String code;
    private final String label;

    BedTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static BedTypeEnum fromCode(String code) {
        if (null == code) {
            return null;
        }
        for (BedTypeEnum item : values()) {
            if (code.equals(item.code)) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(String code) {
        BedTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(String code, String defaultValue) {
        BedTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }
}
