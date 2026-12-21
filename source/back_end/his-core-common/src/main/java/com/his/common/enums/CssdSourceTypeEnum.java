package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * CSSD 器械包来源单据类型（码值口径 = biz_cssd_pack.source_type 列注释）。
 *
 * <p>0-无来源单据：临床常规回收（护士手填包名，不挂手术/处置单）；
 * 1-手术申请：护士站按台次发起回收申请，落 0-待回收，供应室核销后转 1-已回收；
 * 2-供应室直收：备用包周转、临时加包、外来器械、新购首次建档，收货方当场建户并确认收货。
 */
@Getter
public enum CssdSourceTypeEnum {

    NONE(0, "无来源单据"),
    OPERATION(1, "手术申请"),
    DIRECT(2, "供应室直收");

    private final int code;
    private final String label;

    CssdSourceTypeEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    /** Integer 码值判定：null 安全，语义同 == 比较 int 常量 */
    public boolean is(Integer code) {
        return code != null && code == this.code;
    }

    public static CssdSourceTypeEnum fromCode(Integer code) {        if (null == code) {
            return null;
        }
        for (CssdSourceTypeEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(Integer code) {
        CssdSourceTypeEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    public static String getLabel(Integer code, String defaultValue) {
        CssdSourceTypeEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static String getLabelOrUnknown(Integer code) {
        CssdSourceTypeEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
