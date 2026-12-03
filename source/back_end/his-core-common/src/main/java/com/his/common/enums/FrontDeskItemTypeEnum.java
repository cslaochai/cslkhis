package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 导诊台便民借还物品类别。
 *
 * <p>对应 biz_frontdesk_loan.item_type；与「物品编号」无关，只是类别。</p>
 */
@Getter
public enum FrontDeskItemTypeEnum {

    WHEELCHAIR(1, "轮椅"),
    STRETCHER(2, "平车"),
    CRUTCH(3, "拐杖"),
    UMBRELLA(4, "雨伞"),
    POWER_BANK(5, "充电宝"),
    STORAGE(6, "小件寄存"),
    OTHER(9, "其他");

    private final int code;
    private final String label;

    FrontDeskItemTypeEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static FrontDeskItemTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (FrontDeskItemTypeEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /** 展示：合法→label；null/脏值→空串 */
    public static String getLabel(Integer code) {
        FrontDeskItemTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }
}
