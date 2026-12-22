package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 手术申请审批层级（{@code biz_operation_apply.approval_level} / {@code biz_operation_approval.approval_level}）。
 *
 * <p>两级是上下游关系，不是「二选一」：一~三级手术科主任通过即完，四级手术须再过医务科一道，
 * 因此「谁有权发起哪一级」必须按当前岗位判定，不能只凭 {@code ipd:surgery:approve} 一个权限码
 * （该码同时授给科主任与医务科，只代表「能进审批动作」）。
 */
@Getter
public enum OperationApprovalLevelEnum {
    /** 科主任：只审本科室，一~三级到此即可定版 */
    DEPT(1, "科主任"),
    /** 医务科：只审四级手术与科主任已通过的单 */
    MEDICAL(2, "医务科");

    private final int code;
    private final String label;

    OperationApprovalLevelEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static OperationApprovalLevelEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (OperationApprovalLevelEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /** 展示：合法→label；null/脏值→空串 */
    public static String getLabel(Integer code) {
        OperationApprovalLevelEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /** 调用方自带缺省文案 */
    public static String getLabel(Integer code, String defaultValue) {
        OperationApprovalLevelEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /** 异常/审计：保留原始码值便于排查 */
    public static String getLabelOrUnknown(Integer code) {
        OperationApprovalLevelEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}
