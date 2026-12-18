package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 权限申请单状态（1-待审批 2-已生效 3-已驳回 4-已撤销 5-已到期回收 6-已提前回收）。
 *
 * <p>只描述「这张申请单走到哪一步」，不描述岗位本身是否有效：
 * 岗位是否在岗恒等于 {@code sys_employee_post.expire_date} 与今天的比较。
 */
@Getter
public enum PermApplyStatusEnum {

    PENDING(1, "待审批"),
    EFFECTIVE(2, "已生效"),
    REJECTED(3, "已驳回"),
    CANCELLED(4, "已撤销"),
    EXPIRED(5, "已到期回收"),
    REVOKED(6, "已提前回收");

    private final int code;

    private final String label;

    PermApplyStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static PermApplyStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (PermApplyStatusEnum item : values()) {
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
        PermApplyStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /**
     * 调用方自带缺省文案
     */
    public static String getLabel(Integer code, String defaultValue) {
        PermApplyStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /**
     * 异常/审计：null/脏值→未知(n)，保留原始码值便于排查，不喂前端展示
     */
    public static String getLabelOrUnknown(Integer code) {
        PermApplyStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}