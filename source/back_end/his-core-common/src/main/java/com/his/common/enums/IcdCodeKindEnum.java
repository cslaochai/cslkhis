package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * ICD 码类别：区分诊断码与手术操作码。
 *
 * <p>对照表 {@code sys_icd_mapping} 的 {@code src_kind} 列用它，因为两张码表（sys_icd10 / sys_icd9cm3）
 * 的编码空间互不重叠但形状相似（都可能出现 {@code x} 扩展位），不带类别时一条临床码无法判断该查哪张表。
 */
@Getter
public enum IcdCodeKindEnum {

    /**
     * 诊断码（ICD-10），宿主表 {@code sys_icd10}
     */
    DIAGNOSIS(1, "诊断"),

    /**
     * 手术操作码（ICD-9-CM-3），宿主表 {@code sys_icd9cm3}
     */
    OPERATION(2, "手术操作");

    private final int code;

    private final String label;

    IcdCodeKindEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static IcdCodeKindEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (IcdCodeKindEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /**
     * 展示：合法→label；null/脏值→空串，绝不返回 null
     */
    public static String getLabel(Integer code) {
        IcdCodeKindEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /**
     * 调用方自带缺省文案
     */
    public static String getLabel(Integer code, String defaultValue) {
        IcdCodeKindEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /**
     * 异常/审计：null/脏值→未知(n)，保留原始码值便于排查
     */
    public static String getLabelOrUnknown(Integer code) {
        IcdCodeKindEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
