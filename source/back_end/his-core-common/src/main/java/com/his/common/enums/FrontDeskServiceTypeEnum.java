package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 导诊台综合服务登记类型。
 *
 * <p>覆盖失物招领、诊断证明/病假条盖章、报告补打邮寄、陪诊与志愿者登记；
 * 导诊不办挂号收费、医保结算、检查预约（那些归对应窗口）。</p>
 */
@Getter
public enum FrontDeskServiceTypeEnum {

    LOST(1, "失物招领"),
    CERT(2, "证明盖章"),
    REPORT(3, "报告补打/邮寄"),
    ESCORT(4, "陪诊/志愿者");

    private final int code;
    private final String label;

    FrontDeskServiceTypeEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static FrontDeskServiceTypeEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (FrontDeskServiceTypeEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /** 展示：合法→label；null/脏值→空串 */
    public static String getLabel(Integer code) {
        FrontDeskServiceTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }
}
