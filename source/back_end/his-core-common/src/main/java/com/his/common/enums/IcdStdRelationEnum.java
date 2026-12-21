package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 临床码 → 医保贯标码的对照关系（对照表 {@code sys_icd_mapping} 的 {@code relation} 列）。
 *
 * <p>关系决定能不能自动换码，是本项目「绝不按字符串规则猜码」的落地口径：
 * 一对一才允许程序自动替换，一对多必须由编码员在候选里选，无对应码一律拦在院内。
 *
 * <p>与 {@link IcdCodeStdEnum} 不是同一件事：后者标记「这一行码本身属于哪套口径」，
 * 本枚举标记「一条临床码与一条医保码之间的对应关系」，同一对码上二者同时存在。
 */
@Getter
public enum IcdStdRelationEnum {

    /**
     * 一对一：临床码唯一对应一条医保贯标码，报盘前可自动换码
     */
    ONE_TO_ONE(1, "一对一"),

    /**
     * 一对多：同一临床码在国家医保目录里对应多条扩展码，必须由编码员选定，程序不得代选
     */
    ONE_TO_MANY(2, "一对多"),

    /**
     * 无对应码：国家医保目录里没有对应条目（或尚未下发），只能人工处理，不得默认放行
     */
    NO_MATCH(3, "无对应码");

    private final int code;

    private final String label;

    IcdStdRelationEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static IcdStdRelationEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (IcdStdRelationEnum item : values()) {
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
        IcdStdRelationEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /**
     * 调用方自带缺省文案
     */
    public static String getLabel(Integer code, String defaultValue) {
        IcdStdRelationEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /**
     * 异常/审计：null/脏值→未知(n)，保留原始码值便于排查
     */
    public static String getLabelOrUnknown(Integer code) {
        IcdStdRelationEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
