package com.his.common.enums;

import lombok.Getter;
import org.apache.commons.lang3.StringUtils;

/**
 * 审批路径上单个节点的状态（出参展示用）。
 *
 * <p>只描述「这一步办到哪了」，不描述动作类型：步骤类型看 {@link FlowNodeTypeEnum}，
 * 动作结果看 {@link FlowTaskStatusEnum}。
 */
@Getter
public enum FlowRouteStepStateEnum {

    FINISHED("FINISHED", "已通过"),
    CURRENT("CURRENT", "当前节点"),
    WAITING("WAITING", "待处理"),
    UNREACHED("UNREACHED", "未到达");

    private final String code;
    private final String label;

    FlowRouteStepStateEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public static FlowRouteStepStateEnum fromCode(String code) {
        if (null == code) {
            return null;
        }
        for (FlowRouteStepStateEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static String getLabel(String code) {
        FlowRouteStepStateEnum item = fromCode(code);
        return item == null ? StringUtils.EMPTY : item.label;
    }
}
