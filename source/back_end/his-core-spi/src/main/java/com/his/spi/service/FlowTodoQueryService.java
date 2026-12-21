package com.his.spi.service;

/**
 * 流程待办窄端口：只回答「这个人手上还有几条待我签的待办」。
 *
 * <p>为什么需要它：审批动作已收口到统一待办，真正的待办条目落在 {@code biz_flow_task}，
 * 不是每条都落一份站内信（催办才发通知型消息）。而顶栏铃铛原来只数站内信未读——
 * 于是「只排了流程待办」的审批人登录后待办页有单、铃铛恒为 0，且没有任何报错。
 * 铃铛口径 = 未读站内信 + 本端口返回的待办数。
 *
 * <p>契约放 his-core-spi、实现放宿主模块 workflow：平台侧只依赖接口，
 * 不反向依赖工作流模块（Maven 不成环）。
 */
public interface FlowTodoQueryService {

    /**
     * 待我处理的流程待办条数。
     *
     * <p>口径与统一待办列表逐条对齐：{@code task_status=PENDING}、候选人表达式命中
     * 本人当前岗位、且不是本人发起的实例（引擎禁止自审，这种「点不动的待办」不计）。
     *
     * @param userId      账号ID（表达式 user: 段历史上两种 ID 都写过）
     * @param employeeId  员工ID
     * @param currentRole 本次生效角色编码（role: 段的匹配依据）
     */
    long countPendingTasks(Long userId, Long employeeId, String currentRole);
}
