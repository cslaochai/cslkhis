package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 手术申请审批状态。
 *
 * <p>与 {@link OperationScheduleStageEnum} 分开两列：审批是「能不能做」，占位/定版是「排在哪」，
 * 两者并行推进（先占位后审批、审批驳回释放占位），不能压成一个状态机。
 */
@Getter
public enum OperationApprovalStatusEnum {
    /** 待审批（新提交/修改后重新回此态） */
    PENDING(0, "待审批"),
    /** 科主任已通过（一~三级手术到此即可定版） */
    DEPT_APPROVED(1, "科主任已通过"),
    /** 医务科已通过（四级/新技术/外请等例外必须到此） */
    APPROVED(2, "医务科已通过"),
    /** 已驳回（占位随之释放） */
    REJECTED(3, "已驳回");

    private final int code;
    private final String label;

    OperationApprovalStatusEnum(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static OperationApprovalStatusEnum fromCode(Integer code) {
        if (null == code) {
            return null;
        }
        for (OperationApprovalStatusEnum item : values()) {
            if (item.code == code) {
                return item;
            }
        }
        return null;
    }

    /** 展示：合法→label；null/脏值→空串 */
    public static String getLabel(Integer code) {
        OperationApprovalStatusEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }

    /** 调用方自带缺省文案 */
    public static String getLabel(Integer code, String defaultValue) {
        OperationApprovalStatusEnum item = fromCode(code);
        return item == null ? defaultValue : item.label;
    }

    /** 异常/审计：保留原始码值便于排查 */
    public static String getLabelOrUnknown(Integer code) {
        OperationApprovalStatusEnum item = fromCode(code);
        return item == null ? (code == null ? "未知" : "未知(" + code + ")") : item.label;
    }
}