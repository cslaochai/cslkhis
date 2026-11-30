package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 员工任职状态（sys_employee.employment_status）。
 *
 * <p>与账号状态（sys_employee.status，0-停用 1-启用）是两件事：
 * 停用只关账号，任职关系还在；离职/退休才是人事关系终止，办理时同步停账号并吊销签名证书。
 */
@Getter
public enum EmploymentStatusEnum {

    ON_JOB(1, "在职"),
    RESIGNED(2, "离职"),
    RETIRED(3, "退休");

    private final int code;
    private final String label;

    EmploymentStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static EmploymentStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (EmploymentStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /** 展示：合法→label；null/脏值→空串 */
    public static String getLabel(Integer code) {
        EmploymentStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /** 调用方自带缺省文案 */
    public static String getLabel(Integer code, String defaultValue) {
        EmploymentStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /** 异常/审计：null/脏值→未知(n) */
    public static String getLabelOrUnknown(Integer code) {
        EmploymentStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
