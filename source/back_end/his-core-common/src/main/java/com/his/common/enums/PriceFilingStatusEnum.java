package com.his.common.enums;

import org.apache.commons.lang3.StringUtils;

/**
 * 市场调节价备案件状态（备案 → 公示 → 可执行）。
 *
 * <p>状态机：草稿(0) → 备案登记(1) → 公示中(2) → 已生效(3) → 已失效(4)。
 * 「公示中」这一档是硬要求：湖南、安徽等地都要求经营场所与官网公示、公示期不少于 7 个工作日，
 * 公示期满才允许对外执行收费；没有这一档，公示就只剩一句话，飞检拿不出证据。
 */
public enum PriceFilingStatusEnum {

    DRAFT(0, "草稿"),
    FILED(1, "已备案"),
    PUBLISHING(2, "公示中"),
    EFFECTIVE(3, "已生效"),
    EXPIRED(4, "已失效");

    private final int code;
    private final String desc;

    PriceFilingStatusEnum(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public Integer getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static PriceFilingStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (PriceFilingStatusEnum item : values()) {
            if (code == item.code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        PriceFilingStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.desc;
    }

    public static String getLabelOrUnknown(Integer code) {
        PriceFilingStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.desc;
    }
}