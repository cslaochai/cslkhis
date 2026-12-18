package com.his.workflow.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.workflow.dto.FlowDispatchDTO;
import com.his.workflow.dto.FlowStartDTO;
import com.his.workflow.dto.FlowTaskHandleDTO;
import com.his.workflow.dto.FlowTaskPageQueryDTO;
import com.his.workflow.service.FlowRuntimeService;
import com.his.workflow.vo.FlowDispatchResultVO;
import com.his.workflow.vo.FlowHistoryVO;
import com.his.workflow.vo.FlowInstanceVO;
import com.his.workflow.vo.FlowRouteVO;
import com.his.workflow.vo.FlowTaskVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 流程运行时：启动/分发、待办处理、轨迹查询。
 */
@RestController
@RequestMapping("/workflow/runtime")
@RequiredArgsConstructor
public class FlowRuntimeController {

    private final FlowRuntimeService flowRuntimeService;

    @PostMapping("/start")
    @PreAuthorize("hasAuthority('workflow:task:handle')")
    public Result<FlowInstanceVO> start(@RequestBody @Valid FlowStartDTO dto) {
        return Result.success(flowRuntimeService.start(dto));
    }

    /**
     * 统一入口：患者在小程序里说一句话，先过 AI 意图识别，再走不同流程
     */
    @PostMapping("/dispatch")
    @PreAuthorize("isAuthenticated()")
    public Result<FlowDispatchResultVO> dispatch(@RequestBody @Valid FlowDispatchDTO dto) {
        return Result.success(flowRuntimeService.dispatch(dto));
    }

    @GetMapping("/listMyTasks")
    @PreAuthorize("hasAuthority('workflow:task:handle')")
    public Result<PageResult<FlowTaskVO>> listMyTasks(@Valid FlowTaskPageQueryDTO query) {
        return Result.success(flowRuntimeService.listMyTasks(query));
    }

    /**
     * 我已处理的流程（已办）：审批人签完字之后仍要能回看这张单，否则待办一处理就彻底消失。
     */
    @GetMapping("/listMyStarted")
    @PreAuthorize("isAuthenticated()")
    public Result<PageResult<FlowTaskVO>> listMyStarted(@Valid FlowTaskPageQueryDTO query) {
        return Result.success(flowRuntimeService.listMyStarted(query));
    }

    @GetMapping("/listMyHandled")
    @PreAuthorize("hasAuthority('workflow:task:handle')")
    public Result<PageResult<FlowTaskVO>> listMyHandled(@Valid FlowTaskPageQueryDTO query) {
        return Result.success(flowRuntimeService.listMyHandled(query));
    }

    /**
     * 催办：审批单挂在某个节点上不动，发起人/当前待办人推一条提醒到审批人收件箱。
     */
    @PostMapping("/urge")
    @PreAuthorize("hasAuthority('workflow:task:handle')")
    public Result<Integer> urge(@RequestBody @Valid FlowTaskHandleDTO dto) {
        return Result.success(flowRuntimeService.urge(dto.getTaskId()));
    }

    @PostMapping("/approve")
    @PreAuthorize("hasAuthority('workflow:task:handle')")
    public Result<Void> approve(@RequestBody @Valid FlowTaskHandleDTO dto) {
        flowRuntimeService.approve(dto);
        return Result.success();
    }

    @PostMapping("/reject")
    @PreAuthorize("hasAuthority('workflow:task:handle')")
    public Result<Void> reject(@RequestBody @Valid FlowTaskHandleDTO dto) {
        flowRuntimeService.reject(dto);
        return Result.success();
    }

    @PostMapping("/withdraw")
    @PreAuthorize("hasAuthority('workflow:task:handle')")
    public Result<Void> withdraw(@RequestParam Long instanceId) {
        flowRuntimeService.withdraw(instanceId);
        return Result.success();
    }

    @GetMapping("/getInstance")
    @PreAuthorize("isAuthenticated()")
    public Result<FlowInstanceVO> getInstance(@RequestParam Long id) {
        return Result.success(flowRuntimeService.getInstance(id));
    }

    @GetMapping("/listHistory")
    @PreAuthorize("isAuthenticated()")
    public Result<List<FlowHistoryVO>> listHistory(@RequestParam Long instanceId) {
        return Result.success(flowRuntimeService.listHistory(instanceId));
    }

    /**
     * 审批路径：走哪些节点、走到哪、下一步交给谁。待办处置框里展示，审批人据此判断该不该签。
     */
    @GetMapping("/getRoute")
    @PreAuthorize("isAuthenticated()")
    public Result<FlowRouteVO> getRoute(@RequestParam Long instanceId) {
        return Result.success(flowRuntimeService.getRoute(instanceId));
    }

    @GetMapping("/listByBusinessId")
    @PreAuthorize("isAuthenticated()")
    public Result<List<FlowInstanceVO>> listByBusinessId(@RequestParam String businessId) {
        return Result.success(flowRuntimeService.listByBusinessId(businessId));
    }
}
