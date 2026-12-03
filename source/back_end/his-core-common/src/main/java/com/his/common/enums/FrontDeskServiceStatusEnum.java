package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 导诊台综合服务登记状态。
 *
 * <p>登记即待办，办结留「办结人/办结时间/领用人」，不物理删（误登可作废）。</p>
 */
@Getter
public enum FrontDeskServiceStatusEnum {

    PENDING(1, "待办"),
    DONE(2, "已办结"),
    CANCELED(3, "已作废");

    private final int code;
    private final String label;

    FrontDeskServiceStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static FrontDeskServiceStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (FrontDeskServiceStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /** 展示：合法→label；null/脏值→空串 */
    public static String getLabel(Integer code) {
        FrontDeskServiceStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }
}
