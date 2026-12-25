package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 手术团队角色（改派与团队派齐校验共用的角色码值）
 *
 * <p>码值 = biz_operation_apply 上承载该角色的字段：主刀 surgeon_id、助手 assistant_ids、
 * 麻醉 anesthetist_id、巡回 circulating_nurse_id、洗手 scrub_nurse_id。
 */
@Getter
public enum OperationTeamRoleEnum {
    SURGEON(1, "主刀医师"),
    ASSISTANT(2, "助手"),
    ANESTHETIST(3, "麻醉医师"),
    CIRCULATING_NURSE(4, "巡回护士"),
    SCRUB_NURSE(5, "洗手（器械）护士");

    private final int code;
    private final String label;

    OperationTeamRoleEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static OperationTeamRoleEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (OperationTeamRoleEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /** 展示：合法→label；null/脏值→空串，绝不返回 null */
    public static String getLabel(Integer code) {
        OperationTeamRoleEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /** 调用方自带缺省文案 */
    public static String getLabel(Integer code, String defaultValue) {
        OperationTeamRoleEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    public static boolean isValid(Integer code) {
        return fromCode(code) != null;
    }
}
