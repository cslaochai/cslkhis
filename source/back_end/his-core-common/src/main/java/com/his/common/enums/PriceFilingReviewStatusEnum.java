package com.his.common.enums;

import org.apache.commons.lang3.StringUtils;

/**
 * 市场调节价备案件的财务复核状态（biz_price_filing.review_status）。
 *
 * <p>为什么要有这一列：备案登记是物价员的经办动作（录机关回执、成本测算、拟执行价），
 * 市场调节价虽由医院自主定价，但价格高低直接决定患者负担与院内毛利，内控上必须有一道非经办人的复核——
 * 由财务科负责人核对成本测算是否支撑得住备案价、是否低于成本销售。复核通过才允许对外公示。
 *
 * <p>与 PriceFilingStatusEnum 是两个维度，不要合并：备案状态是业务生命周期（登记/公示/生效/失效），
 * 复核状态是内控关卡（待复核/通过/驳回），一道备案件可以先被驳回再重新提交复核。
 */
public enum PriceFilingReviewStatusEnum {

    PENDING(0, "待复核"),
    APPROVED(1, "复核通过"),
    REJECTED(2, "复核驳回");

    private final int code;
    private final String desc;

    PriceFilingReviewStatusEnum(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public Integer getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static PriceFilingReviewStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (PriceFilingReviewStatusEnum item : values()) {
            if (code == item.code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        PriceFilingReviewStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.desc;
    }

    public static String getLabelOrUnknown(Integer code) {
        PriceFilingReviewStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.desc;
    }
}
