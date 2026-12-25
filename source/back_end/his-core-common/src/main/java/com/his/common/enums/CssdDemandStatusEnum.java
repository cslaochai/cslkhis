package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * CSSD 器械包需求单状态（码值口径 = biz_cssd_demand.status 列注释）。
 *
 * <p>与 {@link CssdNodeStatusEnum} 分工：包状态（0-7）表达「这只包物理走到哪一步」，
 * 需求状态表达「这台手术要的包到了没有、谁签的」。一张需求单只走一遍
 * 待配包 → 已配包 → 已发放 → 已签收 → 已回收，包实例状态在配包后由 pack_id 关联跟踪。
 */
@Getter
public enum CssdDemandStatusEnum {

    PENDING_PREP(0, "待配包"),
    PREPARED(1, "已配包"),
    ISSUED(2, "已发放"),
    SIGNED(3, "已签收"),
    RECEIVED(4, "已回收"),
    CANCELLED(5, "已取消");

    private final int code;
    private final String label;

    CssdDemandStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public boolean is(Integer code) {
        return code != null && code == this.code;
    }

    public static CssdDemandStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (CssdDemandStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        CssdDemandStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        CssdDemandStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        CssdDemandStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
