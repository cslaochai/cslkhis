package com.his.platform.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.platform.dto.PermApplyApproveDTO;
import com.his.platform.dto.PermApplyPageQueryDTO;
import com.his.platform.dto.PermApplyUpsertDTO;
import com.his.platform.service.SysPermApplyService;
import com.his.platform.vo.PermApplyDetailVO;
import com.his.platform.vo.PermApplyEmployeeVO;
import com.his.platform.vo.PermApplyListVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 权限申请控制器：临时授权的申请、审批、撤销与到期回收入口。
 */
@Tag(name = "权限申请")
@RestController
@RequestMapping("/system/permApply")
@RequiredArgsConstructor
public class PermApplyController {

    private final SysPermApplyService sysPermApplyService;

    /**
     * 申请单分页：scope 区分全部 / 待我审批 / 我发起的 / 30 天内到期。
     */
    @Operation(summary = "查询权限申请分页")
    @PreAuthorize("hasAuthority('system:permApply:list')")
    @PostMapping("/listPage")
    public Result<PageResult<PermApplyListVO>> listPage(@Valid @RequestBody PermApplyPageQueryDTO queryDTO) {
        return Result.success(sysPermApplyService.listPage(queryDTO));
    }

    /**
     * 申请单详情：审批人看理由与历史意见，申请人看审批结果。
     */
    @Operation(summary = "获取权限申请详情")
    @PreAuthorize("hasAuthority('system:permApply:list')")
    @GetMapping("/getDetailById")
    public Result<PermApplyDetailVO> getDetailById(@RequestParam Long id) {
        return Result.success(sysPermApplyService.getDetailById(id));
    }

    /**
     * 员工候选：按申请人科室收口，审批岗可见全院；只回在职启用账号。
     */
    @Operation(summary = "权限申请员工候选")
    @PreAuthorize("hasAuthority('system:permApply:add')")
    @GetMapping("/employeeSelectList")
    public Result<List<PermApplyEmployeeVO>> employeeSelectList(@RequestParam(required = false) String keyword) {
        return Result.success(sysPermApplyService.selectEmployeeCandidates(keyword));
    }

    /**
     * 提交申请：落单并通知审批岗（待办型站内信）。
     */
    @Operation(summary = "提交权限申请")
    @PreAuthorize("hasAuthority('system:permApply:add')")
    @PostMapping("/upsert")
    public Result<Long> upsert(@Valid @RequestBody PermApplyUpsertDTO upsertDTO) {
        return Result.success(sysPermApplyService.submit(upsertDTO));
    }

    /**
     * 审批：通过即落临时岗位（带失效日期），驳回必须写意见。
     */
    @Operation(summary = "审批权限申请")
    @PreAuthorize("hasAuthority('system:permApply:approve')")
    @PostMapping("/approve")
    public Result<Void> approve(@Valid @RequestBody PermApplyApproveDTO approveDTO) {
        sysPermApplyService.approve(approveDTO);
        return Result.success("审批完成", null);
    }

    /**
     * 撤销/回收：待审批可由申请人撤回，已生效只能由审批岗提前回收。
     * 两个动作共用这一个入口：谁能做哪一步由 service 按单据状态判定。
     */
    @Operation(summary = "撤销或回收权限申请")
    @PreAuthorize("hasAnyAuthority('system:permApply:revoke', 'system:permApply:approve')")
    @PostMapping("/revoke")
    public Result<Void> revoke(@RequestParam Long id) {
        sysPermApplyService.revoke(id);
        return Result.success("操作成功", null);
    }

    /**
     * 手动扫一次到期单：与定时任务同一逻辑，给信息科在核对台账后立即收口用。
     */
    @Operation(summary = "立即回收已到期临时授权")
    @PreAuthorize("hasAuthority('system:permApply:approve')")
    @PostMapping("/expireScan")
    public Result<Integer> expireScan() {
        return Result.success(sysPermApplyService.expireAndRecycle());
    }
}