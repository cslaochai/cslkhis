package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 采购单据业务类型（biz_purchase_order.biz_type / biz_drug_inbound.biz_type）
 */
@Getter
public enum PurchaseBizTypeEnum {

    DRUG(1, "药品"),
    CONSUMABLE(2, "耗材"),
    EQUIPMENT(3, "设备");

    private final int code;
    private final String label;

    PurchaseBizTypeEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    /**
     * 码值转枚举，未命中返回 null
     */
    public static PurchaseBizTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (PurchaseBizTypeEnum item : values()) {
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
        PurchaseBizTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /**
     * 调用方自带缺省文案
     */
    public static String getLabel(Integer code, String defaultValue) {
        PurchaseBizTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /**
     * 异常/审计：null/脏值→未知(n)，保留原始码值便于排查
     */
    public static String getLabelOrUnknown(Integer code) {
        PurchaseBizTypeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }

    /**
     * 是否设备类采购（设备不走库存批次，验收即建台账）
     */
    public static boolean isEquipment(Integer code) {
        return fromCode(code) == EQUIPMENT;
    }
}