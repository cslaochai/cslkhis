package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 导诊台便民物品借出状态。
 *
 * <p>「超期」不落库，由 status=借出中 且 due_time &lt; now 现算，避免定时任务改状态。</p>
 */
@Getter
public enum FrontDeskLoanStatusEnum {

    OUT(1, "借出中"),
    RETURNED(2, "已归还");

    private final int code;
    private final String label;

    FrontDeskLoanStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static FrontDeskLoanStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (FrontDeskLoanStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /** 展示：合法→label；null/脏值→空串 */
    public static String getLabel(Integer code) {
        FrontDeskLoanStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }
}
