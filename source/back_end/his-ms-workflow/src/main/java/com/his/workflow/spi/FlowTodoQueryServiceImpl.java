package com.his.workflow.spi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.common.enums.FlowTaskStatusEnum;
import com.his.spi.service.FlowTodoQueryService;
import com.his.workflow.entity.FlowInstance;
import com.his.workflow.entity.FlowTask;
import com.his.workflow.mapper.FlowInstanceMapper;
import com.his.workflow.mapper.FlowTaskMapper;
import com.his.workflow.support.FlowAssigneeMatcher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 待我处理的流程待办计数端口实现。
 *
 * <p>只注入本模块两个 mapper（叶子实现）：顶栏铃铛每 5 秒轮询一次会走到这里，
 * 一旦牵进 {@code FlowRuntimeService} 那张编排图，就是把整条引擎依赖挂在每个页面的顶栏上。
 *
 * <p>候选人表达式在内存里按人过滤，而不是写进 SQL：表达式是 {@code @@} 拼接的
 * {@code user:/role:} 串，SQL 侧只能靠 LIKE 拼前缀，容易把 {@code role:1005} 误配到
 * {@code role:10058}。PENDING 待办量是「压在人手上的活」，量级天然有限。
 */
@Service
@RequiredArgsConstructor
public class FlowTodoQueryServiceImpl implements FlowTodoQueryService {

    private final FlowTaskMapper taskMapper;
    private final FlowInstanceMapper instanceMapper;

    @Override
    public long countPendingTasks(Long userId, Long employeeId, String currentRole) {
        List<FlowTask> pending = taskMapper.selectList(new LambdaQueryWrapper<FlowTask>()
                .select(FlowTask::getId, FlowTask::getInstanceId, FlowTask::getAssigneeExpr)
                .eq(FlowTask::getTaskStatus, FlowTaskStatusEnum.PENDING.getCode()));
        if (pending.isEmpty()) {
            return 0L;
        }
        List<FlowTask> mine = pending.stream()
                .filter(task -> FlowAssigneeMatcher.matches(task.getAssigneeExpr(), userId, employeeId, currentRole))
                .toList();
        if (mine.isEmpty()) {
            return 0L;
        }
        // 自己发起的实例不能自己签（approve/reject 会拦），这种点了没反应的待办不计
        Set<Long> selfStarted = new LinkedHashSet<>();
        if (userId != null) {
            Set<Long> instanceIds = new LinkedHashSet<>();
            for (FlowTask task : mine) {
                if (task.getInstanceId() != null) {
                    instanceIds.add(task.getInstanceId());
                }
            }
            if (!instanceIds.isEmpty()) {
                for (FlowInstance instance : instanceMapper.selectList(new LambdaQueryWrapper<FlowInstance>()
                        .select(FlowInstance::getId)
                        .in(FlowInstance::getId, instanceIds)
                        .eq(FlowInstance::getStartedByUserId, userId))) {
                    selfStarted.add(instance.getId());
                }
            }
        }
        final Set<Long> exclude = selfStarted;
        return mine.stream()
                .filter(task -> !exclude.contains(task.getInstanceId()))
                .count();
    }
}
