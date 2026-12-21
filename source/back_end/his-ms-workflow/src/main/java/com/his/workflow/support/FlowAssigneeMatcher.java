package com.his.workflow.support;

import com.his.common.util.TextUtil;

/**
 * 待办候选人表达式匹配（{@code biz_flow_task.assignee_expr}）。
 *
 * <p>表达式由 {@code @@} 串起来的若干段组成，每段只有两种形状：
 * {@code user:<账号ID|员工ID>}、{@code role:<角色编码>}。
 * 匹配口径全仓只此一处：审批动作鉴权（{@code FlowRuntimeServiceImpl#canHandle}）、
 * 待办列表按人收口、顶栏铃铛的「待我处理」计数都调它，三处各写一份必然漂移——
 * 一旦漂移就会出现「待办页有这一条、铃铛数不到」这类查不出报错的静默不一致。
 */
public final class FlowAssigneeMatcher {

    private FlowAssigneeMatcher() {
    }

    /**
     * @param assigneeExpr 候选人表达式，可为空（空表达式不匹配任何人）
     * @param userId       账号ID（user: 段历史上两种 ID 都写过）
     * @param employeeId   员工ID
     * @param currentRole  本次生效的角色编码（role: 段只认它，不认员工持有的全部角色）
     */
    public static boolean matches(String assigneeExpr, Long userId, Long employeeId, String currentRole) {
        if (!TextUtil.hasText(assigneeExpr)) {
            return false;
        }
        String userIdText = userId == null ? "" : userId.toString();
        String employeeIdText = employeeId == null ? "" : employeeId.toString();
        String roleText = TextUtil.hasText(currentRole) ? currentRole : "";
        for (String entry : assigneeExpr.split("@@")) {
            String item = entry.trim();
            if (item.startsWith("user:") && (item.substring(5).equals(userIdText)
                    || item.substring(5).equals(employeeIdText))) {
                return true;
            }
            if (item.startsWith("role:") && item.substring(5).equals(roleText)) {
                return true;
            }
        }
        return false;
    }
}
