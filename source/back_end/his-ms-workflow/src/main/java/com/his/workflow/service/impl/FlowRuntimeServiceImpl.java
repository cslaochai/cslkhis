package com.his.workflow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.his.common.base.PageResult;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.BizTypeEnum;
import com.his.common.enums.FlowAiActionEnum;
import com.his.common.enums.FlowDefinitionStatusEnum;
import com.his.common.enums.FlowInstanceStatusEnum;
import com.his.common.enums.FlowNodeTypeEnum;
import com.his.common.enums.FlowRouteStepStateEnum;
import com.his.common.enums.FlowSkipTypeEnum;
import com.his.common.enums.FlowTaskStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.spi.dto.FlowAiNodeRequestDTO;
import com.his.spi.dto.FlowFinishedDTO;
import com.his.spi.dto.FlowIntentOptionDTO;
import com.his.spi.dto.FlowIntentRouteRequestDTO;
import com.his.spi.service.FlowAiGatewayService;
import com.his.spi.service.FlowResultHandler;
import com.his.spi.service.SysMessageService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.EmployeeBriefVO;
import com.his.spi.vo.FlowAiNodeResultVO;
import com.his.spi.vo.FlowIntentRouteResultVO;
import com.his.workflow.dto.FlowDispatchDTO;
import com.his.workflow.dto.FlowStartDTO;
import com.his.workflow.dto.FlowTaskHandleDTO;
import com.his.workflow.dto.FlowTaskPageQueryDTO;
import com.his.workflow.entity.FlowDefinition;
import com.his.workflow.entity.FlowHisTask;
import com.his.workflow.entity.FlowInstance;
import com.his.workflow.entity.FlowNode;
import com.his.workflow.entity.FlowSkip;
import com.his.workflow.entity.FlowTask;
import com.his.workflow.mapper.FlowDefinitionMapper;
import com.his.workflow.mapper.FlowHisTaskMapper;
import com.his.workflow.mapper.FlowInstanceMapper;
import com.his.workflow.mapper.FlowNodeMapper;
import com.his.workflow.mapper.FlowSkipMapper;
import com.his.workflow.mapper.FlowTaskMapper;
import com.his.workflow.service.FlowRuntimeService;
import com.his.workflow.support.FlowConditionEvaluator;
import com.his.workflow.vo.FlowDispatchResultVO;
import com.his.workflow.vo.FlowHistoryVO;
import com.his.workflow.vo.FlowInstanceVO;
import com.his.workflow.vo.FlowRouteStepVO;
import com.his.workflow.vo.FlowRouteVO;
import com.his.workflow.vo.FlowTaskVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class FlowRuntimeServiceImpl implements FlowRuntimeService {

    /**
     * 单次推进最多走多少步：防止配置成环把请求拖死
     */
    private static final int MAX_STEPS = 20;

    /**
     * 起始节点编码：审批路径从它开始正向推导（与 sys_flow_definition.model_json 的 nodes 首项一致）
     */
    private static final String START_NODE_CODE = "START";

    /**
     * 意图路由最低置信度，低于则拒绝启动（宁可让患者补充描述，也不猜）
     */
    private static final double ROUTE_MIN_CONFIDENCE = 0.5D;

    /**
     * AI 节点默认能力标识，与 his-ms-ai 的 AiCapabilityKeys.FLOW_AI_NODE 一致
     */
    private static final String DEFAULT_AI_CAPABILITY = "flow_ai_node";

    /**
     * 意图路由默认能力标识，与 AiCapabilityKeys.FLOW_INTENT_ROUTE 一致
     */
    private static final String ROUTE_CAPABILITY = "flow_intent_route";

    private static final String ROUTE_TEMPLATE = "flow-intent-route";

    private static final String VAR_TEXT = "_text";

    private static final String VAR_CHANNEL = "_channel";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * 催办紧急度：只跟催办类消息做重发判重，别把同单的通知型消息算进来
     */
    private static final String URGE_SEVERITY = "urgent";

    /**
     * 手动催办判重时窗（小时）：同一张单同一审批人 4 小时内只提醒一次
     */
    private static final int URGE_DEDUP_HOURS = 4;

    /**
     * 定时催办对同一张单的重发间隔（小时）：超时后每 24 小时提醒一次，不会只催一次就永远沉默
     */
    private static final int OVERDUE_REMIND_INTERVAL_HOURS = 24;

    /**
     * 单轮定时扫描上限：积压再多也不把一次任务拖成几分钟
     */
    private static final int OVERDUE_SCAN_LIMIT = 200;

    private final FlowDefinitionMapper definitionMapper;

    private final FlowNodeMapper nodeMapper;

    private final FlowSkipMapper skipMapper;

    private final FlowInstanceMapper instanceMapper;

    private final FlowTaskMapper taskMapper;

    private final FlowHisTaskMapper hisTaskMapper;

    private final FlowConditionEvaluator conditionEvaluator;

    private final FlowAiGatewayService flowAiGatewayService;

    /**
     * 流程结束的业务回调：按 bizType 分发。
     * <p>多实现收集是仓库既有形态（同 WorkbenchMetricService），
     * 方向为「工作流 → 业务」，实现方只依赖本模块 mapper，不构成 Bean 环。
     */
    private final List<FlowResultHandler> flowResultHandlers;

    /**
     * 站内信端口：催办要落到人的收件箱，不是只弹个 toast
     */
    private final SysMessageService sysMessageService;

    /**
     * 角色 → 在职员工：审批待办是按 role: 表达式建的，催办得先解析出「这一岗现在有谁」
     */
    private final SystemFacadeService systemFacadeService;

    // ---------------------------------------------------------------- 启动与分发

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FlowInstanceVO start(FlowStartDTO dto) {
        return toInstanceVO(doStart(dto));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FlowDispatchResultVO dispatch(FlowDispatchDTO dto) {
        String flowCode = dto.getFlowCode();
        FlowIntentRouteResultVO route = null;
        if (!TextUtil.hasText(flowCode)) {
            route = routeByText(dto.getText(), dto.getChannel());
            if (route == null || !TextUtil.hasText(route.getFlowCode())) {
                throw new BusinessException("没能识别出对应流程，请补充一句更具体的描述");
            }
            double confidence = route.getConfidence() == null ? 0D : route.getConfidence();
            if (confidence > 0D && confidence < ROUTE_MIN_CONFIDENCE) {
                throw new BusinessException("识别结果不确定（置信度 " + confidence + "），请补充一句更具体的描述");
            }
            flowCode = route.getFlowCode();
        }

        ObjectNode variables = (ObjectNode) conditionEvaluator.parse(dto.getVariableJson());
        variables.put(VAR_TEXT, dto.getText());
        if (TextUtil.hasText(dto.getChannel())) {
            variables.put(VAR_CHANNEL, dto.getChannel());
        }

        FlowStartDTO start = new FlowStartDTO();
        start.setFlowCode(flowCode);
        start.setBusinessId(dto.getBusinessId());
        start.setBizType(dto.getBizType());
        start.setVariableJson(conditionEvaluator.write(variables));
        start.setStartedByUserId(dto.getStartedByUserId());
        start.setStartedByName(dto.getStartedByName());

        FlowInstance instance = doStart(start);
        JsonNode finalVariables = conditionEvaluator.parse(instance.getVariableJson());

        FlowDispatchResultVO result = new FlowDispatchResultVO();
        result.setFlowCode(instance.getFlowCode());
        result.setFlowName(instance.getFlowName());
        result.setInstanceId(instance.getId());
        result.setNodeCode(instance.getNodeCode());
        result.setNodeName(instance.getNodeName());
        result.setNodeType(instance.getNodeType());
        result.setFlowStatus(instance.getFlowStatus());
        result.setStatusLabel(FlowInstanceStatusEnum.getLabel(instance.getFlowStatus()));
        result.setVariableJson(instance.getVariableJson());
        result.setAnswer(finalVariables.hasNonNull("answer") ? finalVariables.get("answer").asText() : "");
        if (route != null) {
            result.setRouteReason(route.getReason());
            result.setRouteConfidence(route.getConfidence());
        }
        return result;
    }

    private FlowIntentRouteResultVO routeByText(String text, String channel) {
        List<FlowDefinitionVOForRoute> published = definitionMapper.selectList(
                        new LambdaQueryWrapper<FlowDefinition>()
                                .eq(FlowDefinition::getStatus, FlowDefinitionStatusEnum.PUBLISHED.getCode())
                                .orderByAsc(FlowDefinition::getFlowCode))
                .stream().map(d -> new FlowDefinitionVOForRoute(d.getFlowCode(), d.getFlowName(), d.getFlowDesc()))
                .toList();
        if (published.isEmpty()) {
            throw new BusinessException("没有已发布的工作流，无法分发");
        }
        FlowIntentRouteRequestDTO request = new FlowIntentRouteRequestDTO();
        request.setText(text);
        request.setChannel(channel);
        request.setOptions(published.stream().map(p -> {
            FlowIntentOptionDTO option = new FlowIntentOptionDTO();
            option.setFlowCode(p.code());
            option.setFlowName(p.name());
            option.setDescription(TextUtil.hasText(p.desc()) ? p.desc() : p.name());
            return option;
        }).toList());
        return flowAiGatewayService.routeIntent(request);
    }

    private FlowInstance doStart(FlowStartDTO dto) {
        FlowDefinition definition = definitionMapper.selectOne(new LambdaQueryWrapper<FlowDefinition>()
                .eq(FlowDefinition::getFlowCode, dto.getFlowCode().trim())
                .eq(FlowDefinition::getStatus, FlowDefinitionStatusEnum.PUBLISHED.getCode())
                .last("LIMIT 1"));
        if (definition == null) {
            throw new BusinessException("流程不存在或未发布：" + dto.getFlowCode());
        }
        FlowNode startNode = nodeMapper.selectOne(new LambdaQueryWrapper<FlowNode>()
                .eq(FlowNode::getDefinitionId, definition.getId())
                .eq(FlowNode::getNodeType, FlowNodeTypeEnum.START.getCode())
                .last("LIMIT 1"));
        if (startNode == null) {
            throw new BusinessException("流程缺少开始节点：" + definition.getFlowCode());
        }

        Long starterId = dto.getStartedByUserId();
        String starterName = dto.getStartedByName();
        if (starterId == null) {
            CurrentUser user = UserUtils.getCurrentUser();
            if (user == null) {
                throw new BusinessException("无法确定流程发起人");
            }
            starterId = user.getEmployeeId() != null ? user.getEmployeeId() : user.getUserId();
            starterName = user.getRealName();
        }
        if (!TextUtil.hasText(starterName)) {
            throw new BusinessException("无法确定流程发起人姓名");
        }

        FlowInstance instance = new FlowInstance();
        instance.setDefinitionId(definition.getId());
        instance.setFlowCode(definition.getFlowCode());
        instance.setFlowName(definition.getFlowName());
        instance.setBusinessId(dto.getBusinessId());
        instance.setBizType(dto.getBizType());
        instance.setStartedByUserId(starterId);
        instance.setStartedByName(starterName);
        instance.setNodeCode(startNode.getNodeCode());
        instance.setNodeName(startNode.getNodeName());
        instance.setNodeType(startNode.getNodeType());
        instance.setFlowStatus(FlowInstanceStatusEnum.RUNNING.getCode());
        instance.setActivityStatus(1);
        instance.setVariableJson(conditionEvaluator.write(conditionEvaluator.parse(dto.getVariableJson())));
        instance.setCreateTime(LocalDateTime.now());
        instance.setUpdateTime(LocalDateTime.now());
        instanceMapper.insert(instance);

        insertHis(instance, null, startNode, "START", starterId, starterName, "发起流程");
        advance(instance, startNode, starterId, starterName, null);
        return instance;
    }

    // ---------------------------------------------------------------- 推进

    /**
     * 从当前节点往后推进，直到停在审批节点或结束。
     *
     * @param finishMessage 走到结束节点时带给业务回调的意见（取最后一笔审批通过意见；无审批节点时为 null）
     */
    private void advance(FlowInstance instance, FlowNode fromNode, Long operatorId, String operatorName,
                         String finishMessage) {
        FlowNode current = fromNode;
        for (int guard = 0; guard < MAX_STEPS; guard++) {
            int type = current.getNodeType() == null ? -1 : current.getNodeType();
            if (type == FlowNodeTypeEnum.END.getCode()) {
                finishInstance(instance, FlowInstanceStatusEnum.APPROVED, operatorId, operatorName,
                        TextUtil.hasText(finishMessage) ? finishMessage : "流程结束");
                return;
            }
            if (type == FlowNodeTypeEnum.APPROVAL.getCode()) {
                createTasks(instance, current);
                return;
            }

            JsonNode variables = conditionEvaluator.parse(instance.getVariableJson());
            FlowNode next;
            if (type == FlowNodeTypeEnum.AUTO.getCode()) {
                variables = runAiNode(instance, current, variables, operatorId, operatorName);
                instance.setVariableJson(conditionEvaluator.write(variables));
                next = passTarget(instance, current);
            } else if (type == FlowNodeTypeEnum.GATEWAY.getCode()) {
                if (Objects.equals(FlowAiActionEnum.ROUTE.getCode(), current.getAiAction())) {
                    variables = runRouteNode(instance, current, variables, operatorId, operatorName);
                    instance.setVariableJson(conditionEvaluator.write(variables));
                }
                next = pickByCondition(instance, current, variables);
            } else {
                next = passTarget(instance, current);
            }

            if (next == null) {
                throw new BusinessException("流程配置不完整：节点「" + current.getNodeName() + "」没有可用出口");
            }
            move(instance, current, next);
            current = next;
        }
        throw new BusinessException("流程推进超过 " + MAX_STEPS + " 步仍未结束，请检查是否存在环");
    }

    /**
     * 审批通过后的推进：审批节点本身已经处理完，从它的 PAS 出口继续往后走。
     * <p>不能直接复用 {@link #advance}——那里把传入节点当"还没处理"，遇到审批节点会再建一次待办，
     * 表现为"点了通过，单据还是待审批，待办里又多一条同样的"。
     */
    private void advanceAfterApproval(FlowInstance instance, FlowNode approvedNode, Long operatorId, String operatorName,
                                      String approveMessage) {
        FlowNode next = passTarget(instance, approvedNode);
        if (next == null) {
            throw new BusinessException("流程配置不完整：审批节点「" + approvedNode.getNodeName() + "」没有通过出口");
        }
        move(instance, approvedNode, next);
        // 从这里开始，后续节点都是"尚未处理"，交回常规推进；审批意见一路带到结束节点回调业务
        advance(instance, next, operatorId, operatorName, approveMessage);
    }

    private FlowNode passTarget(FlowInstance instance, FlowNode node) {
        FlowSkip skip = firstSkip(instance.getDefinitionId(), node.getNodeCode(), FlowSkipTypeEnum.PASS.getCode());
        return skip == null ? null : nodeByCode(instance.getDefinitionId(), skip.getNextNodeCode());
    }

    private FlowNode pickByCondition(FlowInstance instance, FlowNode node, JsonNode variables) {
        List<FlowSkip> skips = skipMapper.selectList(new LambdaQueryWrapper<FlowSkip>()
                .eq(FlowSkip::getDefinitionId, instance.getDefinitionId())
                .eq(FlowSkip::getNowNodeCode, node.getNodeCode())
                .eq(FlowSkip::getSkipType, FlowSkipTypeEnum.COND.getCode())
                .orderByAsc(FlowSkip::getSortNo));
        FlowSkip fallback = null;
        for (FlowSkip skip : skips) {
            if (conditionEvaluator.matches(skip.getConditionExpr(), variables)) {
                return nodeByCode(instance.getDefinitionId(), skip.getNextNodeCode());
            }
            if (fallback == null && !TextUtil.hasText(skip.getConditionExpr())) {
                fallback = skip;
            }
        }
        return fallback == null ? null : nodeByCode(instance.getDefinitionId(), fallback.getNextNodeCode());
    }

    private FlowSkip firstSkip(Long definitionId, String nodeCode, String skipType) {
        List<FlowSkip> skips = skipMapper.selectList(new LambdaQueryWrapper<FlowSkip>()
                .eq(FlowSkip::getDefinitionId, definitionId)
                .eq(FlowSkip::getNowNodeCode, nodeCode)
                .eq(FlowSkip::getSkipType, skipType)
                .orderByAsc(FlowSkip::getSortNo));
        return skips.isEmpty() ? null : skips.get(0);
    }

    private void move(FlowInstance instance, FlowNode from, FlowNode to) {
        String variableJson = instance.getVariableJson();
        int rows = instanceMapper.moveNode(instance.getId(), from.getNodeCode(), to.getNodeCode(),
                to.getNodeName(), to.getNodeType(), variableJson);
        if (rows == 0) {
            throw new BusinessException("流程已被其他操作推进，请刷新后重试");
        }
        instance.setNodeCode(to.getNodeCode());
        instance.setNodeName(to.getNodeName());
        instance.setNodeType(to.getNodeType());
        instance.setUpdateTime(LocalDateTime.now());
    }

    private void finishInstance(FlowInstance instance, FlowInstanceStatusEnum status,
                                Long operatorId, String operatorName, String message) {
        int rows = instanceMapper.finish(instance.getId(), status.getCode());
        if (rows == 0) {
            throw new BusinessException("流程已结束，请勿重复操作");
        }
        instance.setFlowStatus(status.getCode());
        instance.setActivityStatus(0);
        instance.setUpdateTime(LocalDateTime.now());
        insertHis(instance, null, currentNode(instance), status.getCode(),
                operatorId, operatorName, message);
        notifyBusiness(instance, status, operatorId, operatorName, message);
    }

    /**
     * 流程进入终态后回传业务模块。只回调 APPROVED / REJECTED；
     * CANCELED 是业务侧自己发起的终止，不需要回写。
     * <p>回调与审批在同一事务：回写失败则整笔审批回滚，不会出现「流程批了、单据还停在待审批」。
     */
    private void notifyBusiness(FlowInstance instance, FlowInstanceStatusEnum status,
                                Long operatorId, String operatorName, String message) {
        if (status != FlowInstanceStatusEnum.APPROVED && status != FlowInstanceStatusEnum.REJECTED) {
            return;
        }
        if (!TextUtil.hasText(instance.getBizType()) || !TextUtil.hasText(instance.getBusinessId())) {
            return;
        }
        FlowFinishedDTO result = new FlowFinishedDTO();
        result.setFlowCode(instance.getFlowCode());
        result.setBizType(instance.getBizType());
        result.setBusinessId(instance.getBusinessId());
        result.setFlowStatus(status.getCode());
        result.setOperatorId(operatorId);
        result.setOperatorName(operatorName);
        result.setMessage(message);
        for (FlowResultHandler handler : flowResultHandlers) {
            if (!instance.getBizType().equals(handler.bizType())) {
                continue;
            }
            log.info("[流程回调] flowCode={} bizType={} businessId={} status={}",
                    instance.getFlowCode(), instance.getBizType(), instance.getBusinessId(), status.getCode());
            handler.onFinished(result);
        }
    }

    private FlowNode currentNode(FlowInstance instance) {
        FlowNode node = nodeByCode(instance.getDefinitionId(), instance.getNodeCode());
        return node == null ? new FlowNode() : node;
    }

    // ---------------------------------------------------------------- AI 节点

    private JsonNode runAiNode(FlowInstance instance, FlowNode node, JsonNode variables,
                               Long operatorId, String operatorName) {
        ObjectNode input = (ObjectNode) conditionEvaluator.parse(node.getAiInputJson());
        input.set("variables", variables);

        FlowAiNodeRequestDTO request = new FlowAiNodeRequestDTO();
        request.setCapabilityKey(TextUtil.hasText(node.getAiCapabilityKey())
                ? node.getAiCapabilityKey() : DEFAULT_AI_CAPABILITY);
        request.setTemplateName(node.getAiTemplateName());
        request.setBizType(instance.getBizType());
        request.setBizId(parseLong(instance.getBusinessId()));
        request.setInputJson(conditionEvaluator.write(input));

        FlowAiNodeResultVO result = flowAiGatewayService.executeNode(request);
        if (result == null || !result.isSucceeded()) {
            String reason = result == null ? "AI 节点无返回" : result.getDegradeReason();
            insertHis(instance, null, node, "AUTO", operatorId, operatorName, "AI 节点降级：" + reason);
            return variables;
        }
        JsonNode merged = conditionEvaluator.mergeNodeOutput(variables, node.getNodeCode(), result.getPayload());
        insertHis(instance, null, node, "AUTO", operatorId, operatorName,
                TextUtil.cut(result.getPayload(), 200, ""));
        return merged;
    }

    private JsonNode runRouteNode(FlowInstance instance, FlowNode node, JsonNode variables,
                                  Long operatorId, String operatorName) {
        List<FlowIntentOptionDTO> options = new ArrayList<>();
        List<FlowSkip> condSkips = skipMapper.selectList(new LambdaQueryWrapper<FlowSkip>()
                .eq(FlowSkip::getDefinitionId, instance.getDefinitionId())
                .eq(FlowSkip::getNowNodeCode, node.getNodeCode())
                .eq(FlowSkip::getSkipType, FlowSkipTypeEnum.COND.getCode())
                .orderByAsc(FlowSkip::getSortNo));
        for (FlowSkip skip : condSkips) {
            FlowNode target = nodeByCode(instance.getDefinitionId(), skip.getNextNodeCode());
            if (target == null || !TextUtil.hasText(skip.getConditionExpr())
                    || "DEFAULT".equalsIgnoreCase(skip.getConditionExpr().trim())) {
                continue;
            }
            FlowIntentOptionDTO option = new FlowIntentOptionDTO();
            option.setFlowCode(target.getNodeCode());
            option.setFlowName(target.getNodeName());
            option.setDescription(target.getNodeName());
            options.add(option);
        }
        if (options.isEmpty()) {
            return variables;
        }

        FlowIntentRouteRequestDTO request = new FlowIntentRouteRequestDTO();
        request.setText(variables.hasNonNull(VAR_TEXT) ? variables.get(VAR_TEXT).asText() : "");
        request.setChannel(variables.hasNonNull(VAR_CHANNEL) ? variables.get(VAR_CHANNEL).asText() : "");
        request.setOptions(options);

        FlowIntentRouteResultVO result = flowAiGatewayService.routeIntent(request);
        if (result == null || !TextUtil.hasText(result.getFlowCode())) {
            insertHis(instance, null, node, "AUTO", operatorId, operatorName, "意图未识别，走兜底分支");
            return variables;
        }
        ObjectNode output = MAPPER.createObjectNode();
        output.put("flowCode", result.getFlowCode());
        output.put("confidence", result.getConfidence() == null ? 0D : result.getConfidence());
        output.put("reason", result.getReason());
        JsonNode merged = conditionEvaluator.mergeNodeOutput(variables, node.getNodeCode(),
                conditionEvaluator.write(output));
        insertHis(instance, null, node, "AUTO", operatorId, operatorName,
                "意图路由：" + result.getFlowCode() + "，" + TextUtil.cut(result.getReason(), 120, ""));
        return merged;
    }

    // ---------------------------------------------------------------- 待办

    private void createTasks(FlowInstance instance, FlowNode node) {
        String flag = node.getPermissionFlag();
        if (!TextUtil.hasText(flag)) {
            throw new BusinessException("审批节点「" + node.getNodeName() + "」未配置审批人");
        }
        int ratio = parseInt(node.getNodeRatio());
        List<String> assignees = new ArrayList<>();
        if (ratio <= 0) {
            // 或签：一个待办，任意候选人处理即完成
            assignees.add(flag.trim());
        } else {
            for (String entry : flag.split("@@")) {
                if (TextUtil.hasText(entry)) {
                    assignees.add(entry.trim());
                }
            }
        }
        for (String assignee : assignees) {
            FlowTask task = new FlowTask();
            task.setDefinitionId(instance.getDefinitionId());
            task.setInstanceId(instance.getId());
            task.setFlowCode(instance.getFlowCode());
            task.setFlowName(instance.getFlowName());
            task.setBusinessId(instance.getBusinessId());
            task.setNodeCode(node.getNodeCode());
            task.setNodeName(node.getNodeName());
            task.setNodeType(node.getNodeType());
            task.setTaskStatus(FlowTaskStatusEnum.PENDING.getCode());
            task.setAssigneeExpr(assignee);
            // 时限：节点配了 timeout_hours 才有到期时间；没配的节点继续显示「无时限」
            if (node.getTimeoutHours() != null && node.getTimeoutHours() > 0) {
                task.setDueTime(LocalDateTime.now().plusHours(node.getTimeoutHours()));
            }
            task.setCreateTime(LocalDateTime.now());
            task.setUpdateTime(LocalDateTime.now());
            taskMapper.insert(task);
        }
        insertHis(instance, null, node, "TASK", null, null, "生成待办 " + assignees.size() + " 条");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(FlowTaskHandleDTO dto) {
        FlowTask task = mustPendingTask(dto.getTaskId());
        CurrentUser user = requireUser();
        assertCanHandle(task, user);
        FlowInstance instance = mustRunningInstance(task.getInstanceId());
        // 内控：发起人不能审批自己发起的实例。放在引擎层而不是业务层，
        // 是因为审批动作发生在「统一待办」，业务页面拦不住。
        if (Objects.equals(instance.getStartedByUserId(), operatorId(user))) {
            throw new BusinessException("不能审批自己发起的流程，请交由他人审批");
        }
        if (taskMapper.passTask(task.getId(), operatorId(user), user.getRealName()) == 0) {
            throw new BusinessException("待办已被处理，请刷新");
        }

        FlowNode node = mustNode(task.getDefinitionId(), task.getNodeCode());
        insertHis(instance, task, node, "PASS", operatorId(user), user.getRealName(),
                TextUtil.cut(dto.getMessage(), 200, ""));

        int passed = countTasks(task.getInstanceId(), task.getNodeCode(), FlowTaskStatusEnum.PASS);
        if (passed >= requiredPassCount(task, node)) {
            advanceAfterApproval(instance, node, operatorId(user), user.getRealName(), dto.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(FlowTaskHandleDTO dto) {
        FlowTask task = mustPendingTask(dto.getTaskId());
        CurrentUser user = requireUser();
        assertCanHandle(task, user);
        FlowInstance instance = mustRunningInstance(task.getInstanceId());
        if (Objects.equals(instance.getStartedByUserId(), operatorId(user))) {
            throw new BusinessException("不能审批自己发起的流程，请交由他人审批");
        }
        if (taskMapper.rejectTask(task.getId(), operatorId(user), user.getRealName()) == 0) {
            throw new BusinessException("待办已被处理，请刷新");
        }
        taskMapper.cancelPendingByInstance(instance.getId());
        FlowNode node = mustNode(task.getDefinitionId(), task.getNodeCode());
        insertHis(instance, task, node, "REJECT", operatorId(user), user.getRealName(),
                TextUtil.cut(dto.getMessage(), 200, ""));

        // 驳回即终止：实例置已驳回，后续在业务侧发起新一轮流程
        int rows = instanceMapper.finish(instance.getId(), FlowInstanceStatusEnum.REJECTED.getCode());
        if (rows == 0) {
            throw new BusinessException("流程已结束，请勿重复操作");
        }
        instance.setFlowStatus(FlowInstanceStatusEnum.REJECTED.getCode());
        instance.setActivityStatus(0);
        notifyBusiness(instance, FlowInstanceStatusEnum.REJECTED, operatorId(user), user.getRealName(),
                dto.getMessage());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void withdraw(Long instanceId) {
        FlowInstance instance = mustRunningInstance(instanceId);
        CurrentUser user = requireUser();
        if (!Objects.equals(instance.getStartedByUserId(), operatorId(user))) {
            throw new BusinessException("只有发起人可以撤回");
        }
        taskMapper.cancelPendingByInstance(instanceId);
        FlowNode node = currentNode(instance);
        insertHis(instance, null, node, "CANCELED", operatorId(user), user.getRealName(), "发起人撤回");
        if (instanceMapper.finish(instanceId, FlowInstanceStatusEnum.CANCELED.getCode()) == 0) {
            throw new BusinessException("流程已结束，请勿重复操作");
        }
        instance.setFlowStatus(FlowInstanceStatusEnum.CANCELED.getCode());
        instance.setActivityStatus(0);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelRunningByBusiness(String flowCode, String businessId, String reason) {
        if (!TextUtil.hasText(flowCode) || !TextUtil.hasText(businessId)) {
            return;
        }
        List<FlowInstance> running = instanceMapper.selectList(new LambdaQueryWrapper<FlowInstance>()
                .eq(FlowInstance::getFlowCode, flowCode)
                .eq(FlowInstance::getBusinessId, businessId)
                .eq(FlowInstance::getActivityStatus, 1));
        for (FlowInstance instance : running) {
            taskMapper.cancelPendingByInstance(instance.getId());
            insertHis(instance, null, currentNode(instance), "CANCELED", null, null,
                    TextUtil.cut(reason, 200, "业务侧终止"));
            if (instanceMapper.finish(instance.getId(), FlowInstanceStatusEnum.CANCELED.getCode()) > 0) {
                instance.setFlowStatus(FlowInstanceStatusEnum.CANCELED.getCode());
                instance.setActivityStatus(0);
            }
        }
    }

    private FlowTask mustPendingTask(Long taskId) {
        FlowTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException("待办不存在");
        }
        if (!Objects.equals(FlowTaskStatusEnum.PENDING.getCode(), task.getTaskStatus())) {
            throw new BusinessException("待办已处理");
        }
        return task;
    }

    private FlowInstance mustRunningInstance(Long instanceId) {
        FlowInstance instance = instanceMapper.selectById(instanceId);
        if (instance == null) {
            throw new BusinessException("流程实例不存在");
        }
        if (!Objects.equals(FlowInstanceStatusEnum.RUNNING.getCode(), instance.getFlowStatus())) {
            throw new BusinessException("流程已结束");
        }
        return instance;
    }

    private FlowNode mustNode(Long definitionId, String nodeCode) {
        FlowNode node = nodeByCode(definitionId, nodeCode);
        if (node == null) {
            throw new BusinessException("节点不存在：" + nodeCode);
        }
        return node;
    }

    private FlowNode nodeByCode(Long definitionId, String nodeCode) {
        return nodeMapper.selectOne(new LambdaQueryWrapper<FlowNode>()
                .eq(FlowNode::getDefinitionId, definitionId)
                .eq(FlowNode::getNodeCode, nodeCode)
                .last("LIMIT 1"));
    }

    /**
     * 候选人表达式匹配：user 侧同时认员工ID与账号ID，role 只认本次生效角色。
     */
    private void assertCanHandle(FlowTask task, CurrentUser user) {
        if (!canHandle(task.getAssigneeExpr(), user)) {
            throw new BusinessException("该待办不属于当前用户");
        }
    }

    private boolean canHandle(String assigneeExpr, CurrentUser user) {
        if (!TextUtil.hasText(assigneeExpr) || user == null) {
            return false;
        }
        String userId = user.getUserId() == null ? "" : user.getUserId().toString();
        String employeeId = user.getEmployeeId() == null ? "" : user.getEmployeeId().toString();
        String role = user.getCurrentRole() == null ? "" : user.getCurrentRole();
        for (String entry : assigneeExpr.split("@@")) {
            String item = entry.trim();
            if (item.startsWith("user:") && (item.substring(5).equals(userId)
                    || item.substring(5).equals(employeeId))) {
                return true;
            }
            if (item.startsWith("role:") && item.substring(5).equals(role)) {
                return true;
            }
        }
        return false;
    }

    private int requiredPassCount(FlowTask task, FlowNode node) {
        int total = countTasks(task.getInstanceId(), task.getNodeCode(), null);
        int ratio = parseInt(node.getNodeRatio());
        if (ratio >= 100) {
            return total;
        }
        if (ratio <= 0) {
            return 1;
        }
        return Math.max(1, (int) Math.ceil(total * ratio / 100.0));
    }

    /**
     * @param status 为 null 时统计该节点全部待办
     */
    private int countTasks(Long instanceId, String nodeCode, FlowTaskStatusEnum status) {
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<FlowTask>()
                .eq(FlowTask::getInstanceId, instanceId)
                .eq(FlowTask::getNodeCode, nodeCode);
        if (status != null) {
            wrapper.eq(FlowTask::getTaskStatus, status.getCode());
        }
        return taskMapper.selectCount(wrapper).intValue();
    }

    // ---------------------------------------------------------------- 查询

    @Override
    public PageResult<FlowTaskVO> listMyTasks(FlowTaskPageQueryDTO query) {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException("未登录");
        }
        LambdaQueryWrapper<FlowTask> wrapper = new LambdaQueryWrapper<FlowTask>()
                .eq(FlowTask::getTaskStatus, FlowTaskStatusEnum.PENDING.getCode())
                .orderByDesc(FlowTask::getCreateTime);
        if (TextUtil.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(FlowTask::getFlowName, kw).or().like(FlowTask::getNodeName, kw));
        }
        Page<FlowTask> page = taskMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        // 候选人表达式要先按人过滤再分页，否则页内条数不稳；待办量按人收口后可控
        // 同角色互审（收费员→收费处复核）时发起人自己也命中审批人表达式，但引擎禁止自审（approve/reject 会拦），
        // 这种「点不动的待办」不能出现在发起人的待办列表里
        Set<Long> selfStartedInstanceIds = selfStartedInstanceIds(page.getRecords(), operatorId(user));
        Map<String, List<String>> nameCache = new LinkedHashMap<>();
        List<FlowTaskVO> mine = page.getRecords().stream()
                .filter(task -> canHandle(task.getAssigneeExpr(), user))
                .filter(task -> !selfStartedInstanceIds.contains(task.getInstanceId()))
                .map(task -> {
                    FlowTaskVO vo = toTaskVO(task);
                    vo.setHandlerNames(handlerNamesOf(task.getAssigneeExpr(), nameCache));
                    return vo;
                })
                .toList();
        return PageResult.of(mine.size(), page.getCurrent(), page.getSize(), page.getPages(), mine);
    }

    /**
     * 我发起的流程：发起人看自己的单走到哪一步、现在压在谁手上。
     *
     * <p>和「待办」是两件事：待办是「要我签字的」，这里是我发起、等别人签的。发起人唯一能做的动作是催办，
     * 所以每行带上当前 PENDING 任务的 taskId（urge 按 taskId 找人）；已终结的实例没有任务行，也就没有可催的对象。
     */
    @Override
    public PageResult<FlowTaskVO> listMyStarted(FlowTaskPageQueryDTO query) {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException("未登录");
        }
        LambdaQueryWrapper<FlowInstance> wrapper = new LambdaQueryWrapper<FlowInstance>()
                .eq(FlowInstance::getStartedByUserId, operatorId(user))
                .orderByDesc(FlowInstance::getCreateTime);
        if (TextUtil.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(FlowInstance::getFlowName, kw).or().like(FlowInstance::getBusinessId, kw));
        }
        Page<FlowInstance> page = instanceMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        List<FlowInstance> instances = page.getRecords();
        if (instances.isEmpty()) {
            return PageResult.of(0, page.getCurrent(), page.getSize(), page.getPages(), List.of());
        }
        // 当前压在谁手上：一次批量取这批实例的待办行，同实例多行时取最早建的那条
        Map<Long, FlowTask> pendingOf = taskMapper.selectList(new LambdaQueryWrapper<FlowTask>()
                        .in(FlowTask::getInstanceId, instances.stream().map(FlowInstance::getId).toList())
                        .eq(FlowTask::getTaskStatus, FlowTaskStatusEnum.PENDING.getCode())
                        .orderByAsc(FlowTask::getCreateTime))
                .stream().collect(Collectors.toMap(FlowTask::getInstanceId, t -> t, (a, b) -> a));
        Map<String, List<String>> nameCache = new LinkedHashMap<>();
        List<FlowTaskVO> rows = instances.stream().map(instance -> {            FlowTaskVO vo = new FlowTaskVO();
            vo.setInstanceId(instance.getId());
            vo.setFlowCode(instance.getFlowCode());
            vo.setFlowName(instance.getFlowName());
            vo.setBusinessId(instance.getBusinessId());
            vo.setNodeCode(instance.getNodeCode());
            vo.setNodeName(instance.getNodeName());
            vo.setNodeType(instance.getNodeType());
            vo.setStatusLabel(FlowInstanceStatusEnum.getLabel(instance.getFlowStatus()));
            vo.setCreateTime(instance.getCreateTime());
            FlowTask pending = pendingOf.get(instance.getId());
            if (pending == null) {
                // 已通过/驳回/撤回：没有待办行，前端据此不给催办
                vo.setTaskStatus(instance.getFlowStatus());
                return vo;
            }
            vo.setTaskId(pending.getId());
            vo.setTaskStatus(pending.getTaskStatus());
            vo.setDueTime(pending.getDueTime());
            vo.setRemindTime(pending.getRemindTime());
            vo.setAssigneeName(TextUtil.hasText(pending.getAssigneeName())
                    ? pending.getAssigneeName() : handlersOf(nodeByCode(instance.getDefinitionId(), instance.getNodeCode())));
            vo.setHandlerNames(handlerNamesOf(pending.getAssigneeExpr(), nameCache));
            return vo;
        }).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), rows);
    }

    /** 本页待办里由当前用户自己发起的实例 ID（这些待办不可由本人审批） */
    private Set<Long> selfStartedInstanceIds(List<FlowTask> tasks, Long currentUserId) {
        List<Long> instanceIds = tasks.stream()
                .map(FlowTask::getInstanceId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (instanceIds.isEmpty() || currentUserId == null) {
            return Set.of();
        }
        return instanceMapper.selectList(new LambdaQueryWrapper<FlowInstance>()
                        .in(FlowInstance::getId, instanceIds)
                        .eq(FlowInstance::getStartedByUserId, currentUserId))
                .stream()
                .map(FlowInstance::getId)
                .collect(Collectors.toSet());
    }

    @Override
    public FlowInstanceVO getInstance(Long id) {
        FlowInstance instance = instanceMapper.selectById(id);
        if (instance == null) {
            throw new BusinessException("流程实例不存在");
        }
        return toInstanceVO(instance);
    }

    @Override
    public List<FlowHistoryVO> listHistory(Long instanceId) {
        return hisTaskMapper.selectList(new LambdaQueryWrapper<FlowHisTask>()
                        .eq(FlowHisTask::getInstanceId, instanceId)
                        .orderByAsc(FlowHisTask::getCreateTime))
                .stream().map(this::toHistoryVO).toList();
    }

    /**
     * 审批路径：沿流程配置把这条单据的整条链路走一遍，标出每一步办到哪、下一步交给谁。
     *
     * <p>为什么不直接返回历史轨迹：轨迹只记"已经走过的"，审批人要判断该不该签，缺的是**还没到的**——
     * 尤其是网关后面的分档审批（采购超 5 万才到院领导），不把整条链摆出来，他根本不知道签完字会不会
     * 到自己上级那里。这里按当前实例变量把网关也算出实际分支，候选人按节点 permission_flag 实时解析。
     *
     * <p>只读：不推进实例、不建待办、不发消息。
     */
    @Override
    public FlowRouteVO getRoute(Long instanceId) {
        FlowInstance instance = instanceId == null ? null : instanceMapper.selectById(instanceId);
        if (instance == null) {
            // 实例被清理（历史补数单据常这样）：路径没法推，返回空让前端不渲染，不当成接口错误
            return null;
        }
        FlowRouteVO vo = new FlowRouteVO();
        vo.setInstanceId(instance.getId());
        vo.setFlowCode(instance.getFlowCode());
        vo.setFlowName(instance.getFlowName());
        vo.setBusinessId(instance.getBusinessId());
        vo.setFlowStatus(instance.getFlowStatus());
        vo.setStatusLabel(FlowInstanceStatusEnum.getLabel(instance.getFlowStatus()));
        vo.setCurrentNodeCode(instance.getNodeCode());
        vo.setCurrentNodeName(instance.getNodeName());

        boolean running = Objects.equals(FlowInstanceStatusEnum.RUNNING.getCode(), instance.getFlowStatus());
        // 已签字的节点以流转轨迹为准：biz_flow_task 只留终态行，撤回/作废会翻 CANCELED，签字人只剩轨迹记得
        Map<String, FlowHisTask> signedOf = new LinkedHashMap<>();
        for (FlowHisTask his : hisTaskMapper.selectList(new LambdaQueryWrapper<FlowHisTask>()
                .eq(FlowHisTask::getInstanceId, instance.getId())
                .orderByAsc(FlowHisTask::getCreateTime))) {
            if (Objects.equals(FlowTaskStatusEnum.PASS.getCode(), his.getAction())) {
                signedOf.put(his.getNodeCode(), his);
            }
        }

        JsonNode variables = conditionEvaluator.parse(instance.getVariableJson());
        List<FlowRouteStepVO> steps = new ArrayList<>();
        FlowNode node = nodeByCode(instance.getDefinitionId(), START_NODE_CODE);
        for (int guard = 0; node != null && guard < MAX_STEPS; guard++) {
            steps.add(routeStepOf(node, instance, signedOf, running));
            if (Objects.equals(FlowNodeTypeEnum.END.getCode(), node.getNodeType())) {
                break;
            }
            node = Objects.equals(FlowNodeTypeEnum.GATEWAY.getCode(), node.getNodeType())
                    ? pickByCondition(instance, node, variables)
                    : passTarget(instance, node);
        }
        vo.setSteps(steps);
        // 当前节点名以配置为准：实例上的 node_name 是流转那一刻的快照，配置改名后不回填就永远显示旧名
        steps.stream().filter(s -> Objects.equals(s.getNodeCode(), instance.getNodeCode())).findFirst()
                .ifPresent(s -> vo.setCurrentNodeName(s.getNodeName()));
        // 下一步交给谁：从当前节点往后找第一个审批节点。当前节点本身就是"这一步"，不算下一步，
        // 否则每个审批人看到的都是"下一步还是我"。
        int currentIdx = -1;
        for (int i = 0; i < steps.size(); i++) {
            if (Objects.equals(steps.get(i).getNodeCode(), instance.getNodeCode())) {
                currentIdx = i;
                break;
            }
        }
        if (running) {
            for (int i = Math.max(currentIdx, 0) + 1; i < steps.size(); i++) {
                FlowRouteStepVO step = steps.get(i);
                boolean pending = FlowRouteStepStateEnum.CURRENT.getCode().equals(step.getState())
                        || FlowRouteStepStateEnum.WAITING.getCode().equals(step.getState());
                if (pending && Objects.equals(FlowNodeTypeEnum.APPROVAL.getCode(), step.getNodeType())) {
                    vo.setNextNodeName(step.getNodeName());
                    vo.setNextHandlers(step.getExpectedHandlers());
                    break;
                }
            }
            // 后面没有审批节点了：签字当场完事，别让审批人以为还要等谁
            vo.setEndingAfterSubmit(!TextUtil.hasText(vo.getNextNodeName()));
        }
        return vo;
    }

    /**
     * 单个节点在路径上的展示形态：签过字的带人和意见，当前节点带候选我，没到的带候选人。
     */
    private FlowRouteStepVO routeStepOf(FlowNode node, FlowInstance instance,
                                        Map<String, FlowHisTask> signedOf, boolean running) {
        FlowRouteStepVO step = new FlowRouteStepVO();
        step.setNodeCode(node.getNodeCode());
        step.setNodeName(node.getNodeName());
        step.setNodeType(node.getNodeType());
        step.setNodeTypeLabel(FlowNodeTypeEnum.getLabel(node.getNodeType()));
        int type = node.getNodeType() == null ? -1 : node.getNodeType();
        FlowHisTask signed = signedOf.get(node.getNodeCode());
        boolean isCurrent = running && Objects.equals(node.getNodeCode(), instance.getNodeCode());
        if (signed != null) {
            // 节点名取签字当时的快照：配置后来改过名（科室审批→药事复核），历史单据要显示当时叫什么
            step.setNodeName(TextUtil.hasText(signed.getNodeName()) ? signed.getNodeName() : node.getNodeName());
            step.setState(FlowRouteStepStateEnum.FINISHED.getCode());
            step.setStateLabel(FlowRouteStepStateEnum.FINISHED.getLabel());
            step.setApproverName(signed.getApproverName());
            step.setHandleTime(signed.getCreateTime());
            step.setMessage(signed.getMessage());
        } else if (isCurrent) {
            step.setState(FlowRouteStepStateEnum.CURRENT.getCode());
            step.setStateLabel(FlowRouteStepStateEnum.CURRENT.getLabel());
            step.setExpectedHandlers(handlersOf(node));
        } else if (type == FlowNodeTypeEnum.START.getCode()) {
            // 开始节点不一定有轨迹行（历史补数实例没记），用实例的发起人兜底
            step.setState(FlowRouteStepStateEnum.FINISHED.getCode());
            step.setStateLabel("已发起");
            step.setApproverName(instance.getStartedByName());
            step.setHandleTime(instance.getCreateTime());
        } else if (type == FlowNodeTypeEnum.END.getCode()) {
            // 结束节点没有"人"，走到它就是流程终态
            step.setState(running ? FlowRouteStepStateEnum.WAITING.getCode()
                    : FlowRouteStepStateEnum.FINISHED.getCode());
            step.setStateLabel(running ? "结束" : "已结束");
        } else if (!running) {
            // 实例已终结：网关/自动节点必定已走过，剩下的审批节点才不会到了
            if (type == FlowNodeTypeEnum.AUTO.getCode() || type == FlowNodeTypeEnum.GATEWAY.getCode()) {
                step.setState(FlowRouteStepStateEnum.FINISHED.getCode());
                step.setStateLabel("自动通过");
            } else {
                step.setState(FlowRouteStepStateEnum.UNREACHED.getCode());
                step.setStateLabel(FlowRouteStepStateEnum.UNREACHED.getLabel());
            }
        } else {
            step.setState(FlowRouteStepStateEnum.WAITING.getCode());
            step.setStateLabel(type == FlowNodeTypeEnum.APPROVAL.getCode()
                    ? FlowRouteStepStateEnum.WAITING.getLabel() : "自动通过");
            step.setExpectedHandlers(handlersOf(node));
        }
        return step;
    }

    /**
     * 节点候选处理人的全名单（不只是「前 5 个 + 等 N 人」）：列表里那一栏被列宽一截就只剩两个人名，
     * 审批人说不出「到底谁该办」、发起人也说不出「在催谁」。同一个表达式在页内只解析一次。
     */
    private List<String> handlerNamesOf(String assigneeExpr, Map<String, List<String>> cache) {
        if (!TextUtil.hasText(assigneeExpr)) {
            return List.of();
        }
        return cache.computeIfAbsent(assigneeExpr, expr -> receiversOf(expr).stream()
                .map(EmployeeBriefVO::getEmpName).filter(TextUtil::hasText).distinct().toList());
    }

    /**
     * 节点候选处理人：审批节点才解析 permission_flag，取前 5 个姓名；超过就带总数，避免一屏人名。
     */
    private String handlersOf(FlowNode node) {
        if (!Objects.equals(FlowNodeTypeEnum.APPROVAL.getCode(), node.getNodeType())
                || !TextUtil.hasText(node.getPermissionFlag())) {
            return null;
        }
        List<EmployeeBriefVO> receivers = receiversOf(node.getPermissionFlag());
        if (receivers.isEmpty()) {
            return null;
        }
        String names = receivers.stream().limit(5)
                .map(EmployeeBriefVO::getEmpName).filter(TextUtil::hasText)
                .collect(Collectors.joining("、"));
        return receivers.size() > 5 ? names + " 等 " + receivers.size() + " 人" : names;
    }

    @Override
    public List<FlowInstanceVO> listByBusinessId(String businessId) {        if (!TextUtil.hasText(businessId)) {
            throw new BusinessException("业务单据ID不能为空");
        }
        return instanceMapper.selectList(new LambdaQueryWrapper<FlowInstance>()
                        .eq(FlowInstance::getBusinessId, businessId)
                        .orderByDesc(FlowInstance::getCreateTime))
                .stream().map(this::toInstanceVO).toList();
    }

    /**
     * 我处理过的流程（已办）：事实取流转轨迹 biz_flow_his_task 的 PASS/REJECT 行，
     * 不能取 biz_flow_task 的终态行——按角色候选建的行里还有别人签的那一份，
     * 且撤回/作废会把待办行翻成 CANCELED，已办要看的是「我签过字」这件事。
     */
    @Override
    public PageResult<FlowTaskVO> listMyHandled(FlowTaskPageQueryDTO query) {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException("未登录");
        }
        Long me = operatorId(user);
        LambdaQueryWrapper<FlowHisTask> wrapper = new LambdaQueryWrapper<FlowHisTask>()
                .eq(FlowHisTask::getApproverId, me)
                .in(FlowHisTask::getAction,
                        FlowTaskStatusEnum.PASS.getCode(), FlowTaskStatusEnum.REJECT.getCode())
                .orderByDesc(FlowHisTask::getCreateTime);
        if (TextUtil.hasText(query.getKeyword())) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(FlowHisTask::getFlowCode, kw)
                    .or().like(FlowHisTask::getNodeName, kw)
                    .or().like(FlowHisTask::getBusinessId, kw));
        }
        Page<FlowHisTask> page = hisTaskMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        // 流程名按页内实例一次捞齐（每行 selectById 是 N+1）；实例已清理时退回流程定义名，再退回流程编码
        Set<Long> instanceIds = page.getRecords().stream()
                .map(FlowHisTask::getInstanceId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> flowNameOf = instanceIds.isEmpty() ? Map.of()
                : instanceMapper.selectBatchIds(instanceIds).stream()
                        .collect(Collectors.toMap(FlowInstance::getId, FlowInstance::getFlowName, (a, b) -> a));
        Set<String> flowCodes = page.getRecords().stream()
                .map(FlowHisTask::getFlowCode).filter(TextUtil::hasText).collect(Collectors.toSet());
        Map<String, String> defNameOf = flowCodes.isEmpty() ? Map.of()
                : definitionMapper.selectList(new LambdaQueryWrapper<FlowDefinition>()
                        .in(FlowDefinition::getFlowCode, flowCodes))
                        .stream().collect(Collectors.toMap(FlowDefinition::getFlowCode,
                                FlowDefinition::getFlowName, (a, b) -> a));
        List<FlowTaskVO> rows = page.getRecords().stream().map(his -> {
            FlowTaskVO vo = new FlowTaskVO();
            vo.setTaskId(his.getTaskId());
            vo.setInstanceId(his.getInstanceId());
            vo.setFlowCode(his.getFlowCode());
            // 定义名优先：实例上的 flow_name 是建单时快照，历史/补数实例可能只存了编码
            String flowName = defNameOf.get(his.getFlowCode());
            if (!TextUtil.hasText(flowName)) {
                flowName = flowNameOf.get(his.getInstanceId());
            }
            vo.setFlowName(TextUtil.hasText(flowName) ? flowName : his.getFlowCode());
            vo.setBusinessId(his.getBusinessId());
            vo.setNodeCode(his.getNodeCode());
            vo.setNodeName(his.getNodeName());
            vo.setNodeType(his.getNodeType());
            vo.setTaskStatus(his.getAction());
            vo.setStatusLabel(FlowTaskStatusEnum.getLabel(his.getAction()));
            vo.setAssigneeName(his.getApproverName());
            // 已办行的“收到时间”没有单独列，createTime 直接给处理时间，列表时间列才不会空
            vo.setCreateTime(his.getCreateTime());
            vo.setHandleTime(his.getCreateTime());
            vo.setHandleMessage(his.getMessage());
            return vo;
        }).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), rows);
    }

    // ---------------------------------------------------------------- 催办

    @Override
    public int urge(Long taskId) {
        if (taskId == null) {
            throw new BusinessException("待办ID不能为空");
        }
        FlowTask task = mustPendingTask(taskId);
        CurrentUser user = requireUser();
        FlowInstance instance = mustRunningInstance(task.getInstanceId());
        Long me = operatorId(user);
        boolean starter = Objects.equals(instance.getStartedByUserId(), me);
        if (!starter && !canHandle(task.getAssigneeExpr(), user)) {
            throw new BusinessException("只有流程发起人或当前待办人可以催办");
        }
        List<EmployeeBriefVO> receivers = receiversOf(task.getAssigneeExpr());
        if (receivers.isEmpty()) {
            throw new BusinessException("该审批节点未找到在职审批人，无法催办");
        }
        List<EmployeeBriefVO> others = receivers.stream()
                .filter(r -> !Objects.equals(r.getId(), me))
                .toList();
        if (others.isEmpty()) {
            throw new BusinessException("该待办只有你自己，无需催办");
        }
        int pushed = pushUrge(task, others, operatorName(user), URGE_DEDUP_HOURS);
        if (pushed == 0) {
            throw new BusinessException("已催办过，同一审批人 " + URGE_DEDUP_HOURS + " 小时内不重复提醒");
        }
        markReminded(task.getId());
        return pushed;
    }

    /**
     * 超时催办：只催「已过到期时间」且 24 小时内没提醒过的待办，每次扫描有上限。
     * <p>不清扫就不催是旧毛病：待办列表那列写着「无时限」，单据挂 44 小时也没人知道。
     * <p>按「收件人 + 流程 + 节点」归组：一个药师名下 12 张入库单只收 1 条提醒。
     * 按单条发过一次就把 18 个人的收件箱刷成 200 条同样的话，催办立刻变成噪音。
     */
    @Override
    public int remindOverdueTasks() {
        LocalDateTime now = LocalDateTime.now();
        List<FlowTask> overdue = taskMapper.selectList(new LambdaQueryWrapper<FlowTask>()
                .eq(FlowTask::getTaskStatus, FlowTaskStatusEnum.PENDING.getCode())
                .isNotNull(FlowTask::getDueTime)
                .lt(FlowTask::getDueTime, now)
                .and(w -> w.isNull(FlowTask::getRemindTime)
                        .or().lt(FlowTask::getRemindTime, now.minusHours(OVERDUE_REMIND_INTERVAL_HOURS)))
                .orderByAsc(FlowTask::getDueTime)
                .last("LIMIT " + OVERDUE_SCAN_LIMIT));
        Map<String, List<FlowTask>> groupOf = new LinkedHashMap<>();
        Map<String, EmployeeBriefVO> receiverOf = new LinkedHashMap<>();
        for (FlowTask task : overdue) {
            try {
                FlowInstance instance = instanceMapper.selectById(task.getInstanceId());
                if (instance == null
                        || !Objects.equals(FlowInstanceStatusEnum.RUNNING.getCode(), instance.getFlowStatus())) {
                    // 实例已结束/撤回，待办行没来得及关：不催，也不回头改它的状态
                    continue;
                }
                for (EmployeeBriefVO receiver : receiversOf(task.getAssigneeExpr())) {
                    if (receiver.getId() == null) {
                        continue;
                    }
                    String key = receiver.getId() + "|" + task.getFlowCode() + "|" + task.getNodeName();
                    groupOf.computeIfAbsent(key, k -> new ArrayList<>()).add(task);
                    receiverOf.put(key, receiver);
                }
            } catch (Exception e) {
                log.error("[流程催办] 待办 {} 超时提醒失败：{}", task.getId(), e.getMessage(), e);
            }
        }
        int pushed = 0;
        Set<Long> reminded = new HashSet<>();
        for (Map.Entry<String, List<FlowTask>> entry : groupOf.entrySet()) {
            try {
                if (pushUrgeBatch(entry.getValue(), receiverOf.get(entry.getKey()))) {
                    pushed++;
                    // 只有真发出去才盖提醒时间：被 24 小时判重挡下时，上一轮那条才代表事实
                    entry.getValue().forEach(task -> reminded.add(task.getId()));
                }
            } catch (Exception e) {
                log.error("[流程催办] 归组提醒失败 {}：{}", entry.getKey(), e.getMessage(), e);
            }
        }
        reminded.forEach(this::markReminded);
        return pushed;
    }

    /**
     * 归组提醒：同一收件人同一节点下超时的多张单合成一条，24 小时内不重发。
     *
     * @return 是否真的发出
     */
    private boolean pushUrgeBatch(List<FlowTask> tasks, EmployeeBriefVO receiver) {
        if (receiver == null || receiver.getId() == null || tasks.isEmpty()) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        // 归组顺序必须稳定：判重键取组内首张单的 id，首张随扫描顺序漂移就会把「同一组」认成两条，
        // 24 小时节流形同虚设（13:10、13:25 各发一遍）。按「due_time 早的在前，同刻按 id」排死。
        List<FlowTask> sorted = new ArrayList<>(tasks);
        sorted.sort(Comparator.comparing(FlowTask::getDueTime, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(FlowTask::getId));
        FlowTask first = sorted.get(0);
        long maxOverdue = sorted.stream()
                .filter(t -> t.getDueTime() != null)
                .mapToLong(t -> Math.max(0, Duration.between(t.getDueTime(), now).toHours()))
                .max().orElse(0);
        String flowName = TextUtil.hasText(first.getFlowName()) ? first.getFlowName() : first.getNodeName();
        String title = "待办催办：" + flowName;
        String content = sorted.size() == 1
                ? "「" + first.getNodeName() + "」已等待 "
                    + (first.getCreateTime() == null ? 0 : Duration.between(first.getCreateTime(), now).toHours())
                    + " 小时，已超时 " + maxOverdue + " 小时。单据：" + first.getBusinessId() + "。请在统一待办处理。"
                : "「" + first.getNodeName() + "」有 " + sorted.size() + " 张单超时未处理（最长 " + maxOverdue
                    + " 小时，最早单号 " + first.getBusinessId() + "）。请在统一待办处理。";
        String payload = batchPayload(sorted, maxOverdue);
        return sendUrge(receiver, first.getId(), title, content, payload,
                OVERDUE_REMIND_INTERVAL_HOURS);
    }

    private String batchPayload(List<FlowTask> tasks, long maxOverdue) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("flowCode", tasks.get(0).getFlowCode());
            payload.put("nodeName", tasks.get(0).getNodeName());
            // 值自带单位：收件箱摘要只渲染值不渲染键，光给「6」「20」读不出是什么
            payload.put("count", tasks.size() + " 张单");
            payload.put("overdueHours", maxOverdue + " 小时");
            payload.put("taskIds", tasks.stream().map(t -> t.getId().toString()).toList());
            return MAPPER.writeValueAsString(payload);
        } catch (Exception e) {
            log.warn("[流程催办] 归组负载序列化失败：{}", e.getMessage());
            return null;
        }
    }

    /**
     * 把待办推给候选人：每人一条 urgent 消息，dedupHours 内对同一人同一待办不重发。
     */
    private int pushUrge(FlowTask task, List<EmployeeBriefVO> receivers, String urgeByName, int dedupHours) {
        LocalDateTime now = LocalDateTime.now();
        long waitedHours = task.getCreateTime() == null ? 0
                : Duration.between(task.getCreateTime(), now).toHours();
        Long overdueHours = task.getDueTime() == null ? null
                : Math.max(0, Duration.between(task.getDueTime(), now).toHours());
        String flowName = TextUtil.hasText(task.getFlowName()) ? task.getFlowName() : task.getNodeName();
        String title = "待办催办：" + flowName;
        StringBuilder content = new StringBuilder()
                .append("「").append(task.getNodeName()).append("」已等待 ").append(waitedHours).append(" 小时");
        if (overdueHours != null) {
            content.append("，已超时 ").append(overdueHours).append(" 小时");
        }
        content.append("。单据：").append(task.getBusinessId())
                .append("。催办人：").append(urgeByName)
                .append("。请在统一待办处理。");
        String payload = urgePayload(task, overdueHours);
        int pushed = 0;
        for (EmployeeBriefVO receiver : receivers) {
            if (sendUrge(receiver, task.getId(), title, content.toString(), payload, dedupHours)) {
                pushed++;
            }
        }
        return pushed;
    }

    /**
     * 单条投递：判重 + 落站内信。
     * <p>通知型（handleStatus=null）：真正的待办条目在统一待办里，催办只是把「卡了多久」推给审批人，
     * 收件人已读即闭环；再发一条待办型消息只会让同一件事在收件箱里挂两份。
     */
    private boolean sendUrge(EmployeeBriefVO receiver, Long dedupBizId, String title, String content,
                             String payload, int dedupHours) {
        if (receiver == null || receiver.getId() == null || dedupBizId == null) {
            return false;
        }
        if (sysMessageService.sentWithinHours(BizTypeEnum.FLOW_TASK.getType(), dedupBizId,
                receiver.getId(), URGE_SEVERITY, dedupHours)) {
            return false;
        }
        return sysMessageService.sendSystemMessage(receiver.getId(), receiver.getEmpName(), title,
                content, BizTypeEnum.FLOW_TASK.getType(), dedupBizId, URGE_SEVERITY, payload, null);
    }

    private String urgePayload(FlowTask task, Long overdueHours) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("taskId", task.getId() == null ? null : task.getId().toString());
            payload.put("instanceId", task.getInstanceId() == null ? null : task.getInstanceId().toString());
            payload.put("flowCode", task.getFlowCode());
            payload.put("nodeName", task.getNodeName());
            payload.put("businessId", task.getBusinessId());
            payload.put("overdueHours", overdueHours);
            return MAPPER.writeValueAsString(payload);
        } catch (Exception e) {
            log.warn("[流程催办] 待办 {} 负载序列化失败：{}", task.getId(), e.getMessage());
            return null;
        }
    }

    /**
     * 催办记录时间：定时扫描与前端「已催办」标记都看它。
     */
    private void markReminded(Long taskId) {
        LocalDateTime now = LocalDateTime.now();
        taskMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<FlowTask>()
                .eq(FlowTask::getId, taskId)
                .set(FlowTask::getRemindTime, now)
                .set(FlowTask::getUpdateTime, now));
    }

    /**
     * 审批人表达式 → 在职收件人。role 取该角色全部在职员工；user 侧值按员工ID解析
     * （库里 permission_flag 的 user: 段写的是员工ID，与 canHandle 两个都认的口径不同，这里只认员工ID）。
     */
    private List<EmployeeBriefVO> receiversOf(String assigneeExpr) {
        if (!TextUtil.hasText(assigneeExpr)) {
            return List.of();
        }
        Map<Long, EmployeeBriefVO> byId = new LinkedHashMap<>();
        for (String entry : assigneeExpr.split("@@")) {
            String item = entry.trim();
            try {
                if (item.startsWith("role:")) {
                    for (EmployeeBriefVO employee : systemFacadeService.listActiveEmployeesByPost(
                            null, null, item.substring(5).trim())) {
                        if (employee.getId() != null) {
                            byId.putIfAbsent(employee.getId(), employee);
                        }
                    }
                } else if (item.startsWith("user:")) {
                    Long employeeId = parseLong(item.substring(5));
                    if (employeeId != null) {
                        for (EmployeeBriefVO employee : systemFacadeService.listEmployeesByIds(List.of(employeeId))) {
                            if (employee.getId() != null) {
                                byId.putIfAbsent(employee.getId(), employee);
                            }
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("[流程催办] 审批人解析失败 {}：{}", item, e.getMessage());
            }
        }
        return new ArrayList<>(byId.values());
    }

    // ---------------------------------------------------------------- 公共

    private CurrentUser requireUser() {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException("未登录");
        }
        return user;
    }

    private Long operatorId(CurrentUser user) {
        return user.getEmployeeId() != null ? user.getEmployeeId() : user.getUserId();
    }

    /**
     * 显示名：员工姓名优先（落库「操作人」口径），没有员工档案时才退账号真名/账号
     */
    private String operatorName(CurrentUser user) {
        if (user == null) {
            return "系统";
        }
        if (TextUtil.hasText(user.getEmployeeName())) {
            return user.getEmployeeName();
        }
        return TextUtil.hasText(user.getRealName()) ? user.getRealName() : user.getUsername();
    }

    private int parseInt(String text) {
        if (!TextUtil.hasText(text)) {
            return 0;
        }
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private Long parseLong(String text) {
        if (!TextUtil.hasText(text) || text.trim().length() > 19) {
            return null;
        }
        try {
            return Long.valueOf(text.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private void insertHis(FlowInstance instance, FlowTask task, FlowNode node, String action,
                           Long operatorId, String operatorName, String message) {
        FlowHisTask his = new FlowHisTask();
        his.setDefinitionId(instance.getDefinitionId());
        his.setInstanceId(instance.getId());
        his.setTaskId(task == null ? null : task.getId());
        his.setBusinessId(instance.getBusinessId());
        his.setFlowCode(instance.getFlowCode());
        his.setNodeCode(node.getNodeCode());
        his.setNodeName(node.getNodeName());
        his.setNodeType(node.getNodeType());
        his.setAction(action);
        his.setApproverId(operatorId);
        his.setApproverName(operatorName);
        his.setMessage(message);
        his.setCreateTime(LocalDateTime.now());
        hisTaskMapper.insert(his);
    }

    private FlowInstanceVO toInstanceVO(FlowInstance instance) {
        FlowInstanceVO vo = new FlowInstanceVO();
        vo.setId(instance.getId());
        vo.setFlowCode(instance.getFlowCode());
        vo.setFlowName(instance.getFlowName());
        vo.setBusinessId(instance.getBusinessId());
        vo.setBizType(instance.getBizType());
        vo.setStartedByUserId(instance.getStartedByUserId());
        vo.setStartedByName(instance.getStartedByName());
        vo.setNodeCode(instance.getNodeCode());
        vo.setNodeName(instance.getNodeName());
        vo.setNodeType(instance.getNodeType());
        vo.setFlowStatus(instance.getFlowStatus());
        vo.setStatusLabel(FlowInstanceStatusEnum.getLabel(instance.getFlowStatus()));
        vo.setVariableJson(instance.getVariableJson());
        vo.setCreateTime(instance.getCreateTime());
        vo.setUpdateTime(instance.getUpdateTime());
        return vo;
    }

    private FlowTaskVO toTaskVO(FlowTask task) {
        FlowTaskVO vo = new FlowTaskVO();
        vo.setTaskId(task.getId());
        vo.setInstanceId(task.getInstanceId());
        vo.setFlowCode(task.getFlowCode());
        vo.setFlowName(task.getFlowName());
        vo.setBusinessId(task.getBusinessId());
        vo.setNodeCode(task.getNodeCode());
        vo.setNodeName(task.getNodeName());
        vo.setNodeType(task.getNodeType());
        vo.setTaskStatus(task.getTaskStatus());
        vo.setStatusLabel(FlowTaskStatusEnum.getLabel(task.getTaskStatus()));
        vo.setCreateTime(task.getCreateTime());
        vo.setDueTime(task.getDueTime());
        vo.setRemindTime(task.getRemindTime());
        return vo;
    }

    private FlowHistoryVO toHistoryVO(FlowHisTask his) {
        FlowHistoryVO vo = new FlowHistoryVO();
        vo.setNodeCode(his.getNodeCode());
        vo.setNodeName(his.getNodeName());
        vo.setNodeType(his.getNodeType());
        vo.setNodeTypeLabel(FlowNodeTypeEnum.getLabel(his.getNodeType()));
        vo.setAction(his.getAction());
        vo.setApproverId(his.getApproverId());
        vo.setApproverName(his.getApproverName());
        vo.setMessage(his.getMessage());
        vo.setCreateTime(his.getCreateTime());
        return vo;
    }

    /**
     * 意图候选的只读投影：避免在 router 里直接抓实体。
     */
    private record FlowDefinitionVOForRoute(String code, String name, String desc) {
    }
}
