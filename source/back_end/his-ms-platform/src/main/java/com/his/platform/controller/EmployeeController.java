package com.his.platform.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.platform.dto.EmployeeLeaveDTO;
import com.his.platform.dto.EmployeePostUpsertDTO;
import com.his.platform.dto.EmployeeQueryDTO;
import com.his.platform.dto.EmployeeSignUpsertDTO;
import com.his.platform.dto.EmployeeUpsertDTO;
import com.his.platform.service.SysEmployeeService;
import com.his.platform.vo.EmployeeVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 员工档案控制器：员工名册查询与档案维护的接口入口；身份（角色×科室）由岗位配置写入，本域只维护人的基本事实。
 */
@Tag(name = "员工管理")
@RestController
@RequestMapping("/system/employee")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class EmployeeController {

    private final SysEmployeeService sysEmployeeService;

    /**
     * 员工档案分页：按姓名、工号、科室、在职状态筛选。
     * 用于「员工管理」页查询卡与名册表格。
     */
    @Operation(summary = "分页查询员工列表")
    @GetMapping("/listPage")
    public Result<PageResult<EmployeeVO>> listPage(@Valid EmployeeQueryDTO queryDTO) {
        return Result.success(sysEmployeeService.listPage(queryDTO));
    }

    /**
     * 员工下拉候选：一次取回可用名册，不分页。
     * 用于排班、手术、预约、值班、转诊等页面选「哪位员工」的下拉。
     */
    @Operation(summary = "分页查询员工列表")
    @GetMapping("/selectList")
    public Result<List<EmployeeVO>> selectList(@Valid EmployeeQueryDTO queryDTO) {
        return Result.success(sysEmployeeService.selectList(queryDTO));
    }

    /**
     * 单条员工档案详情：字段明文回显，供表单回填后整对象提交。
     * 用于「员工管理」编辑弹框回显与医生档案页取数。
     */
    @Operation(summary = "获取员工详情")
    @GetMapping("/getById")
    public Result<EmployeeVO> getInfo(@RequestParam Long id) {
        return Result.success(sysEmployeeService.getInfo(id));
    }

    /**
     * 办理离职/退休：停用账号、吊销有效签名证书、通知医务科备案。
     * 与「停用账号」分开，停用不走这里。
     */
    @Operation(summary = "办理员工离职/退休")
    @PostMapping("/leave")
    @PreAuthorize("hasAuthority('org:employee:add')")
    public Result<String> leave(@RequestBody @Valid EmployeeLeaveDTO leaveDTO) {
        return Result.success(sysEmployeeService.leave(leaveDTO));
    }

    /**
     * 当前登录员工的档案详情（含签名笔迹）：结诊处方签名、检查检验报告审核弹框引用笔迹时取数。
     * employeeId 由后端从 token 取，前端不传；非员工账号（患者等）返回 data=null。
     */
    @Operation(summary = "获取当前登录员工详情（含签名笔迹）")
    @GetMapping("/current")
    public Result<EmployeeVO> current() {
        return Result.success(sysEmployeeService.currentInfo());
    }

    /**
     * 新增或修改员工档案：主岗位科室快照随岗位配置一并归一。
     * 用于「员工管理」页新增/编辑弹框保存。
     */
    @Operation(summary = "新增或修改员工")
    @PreAuthorize("hasAuthority('org:employee:add')")
    @PostMapping("/employeeUpsert")
    public Result<Void> employeeUpsert(@RequestBody @Valid EmployeeUpsertDTO upsertDTO) {
        return Result.success(sysEmployeeService.upsert(upsertDTO), null);
    }

    /**
     * 删除员工档案。
     * 用于「员工管理」页操作列删除。
     */
    @Operation(summary = "删除员工")
    @PreAuthorize("hasAuthority('org:employee:delete')")
    @DeleteMapping("/deleteById")
    public Result<Void> remove(@RequestParam Long id) {
        sysEmployeeService.delete(id);
        return Result.success("删除成功", null);
    }

    /**
     * 岗位调配：只整体替换某员工的岗位（角色 × 科室），不更新档案其他字段。
     * 用于「员工管理 → 岗位调配」独立弹框保存。
     * 权限独立于 org:employee:add：调配员只改岗位归属，不开档案新增/编辑（583 起）。
     *
     * <p>data 带回排班影响提示（被移出/失效的科室里还挂着未来排班）：只提示不拦截，
     * 前端据此在保存成功后追加一条 warning。
     */
    @Operation(summary = "保存员工岗位调配")
    @PreAuthorize("hasAuthority('org:employee:post')")
    @PostMapping("/postsUpsert")
    public Result<String> postsUpsert(@RequestBody @Valid EmployeePostUpsertDTO upsertDTO) {
        return Result.success("岗位保存成功", sysEmployeeService.savePosts(upsertDTO.getId(), upsertDTO.getPosts()));
    }

    /**
     * 签名笔迹：只更新某员工的手写签名图样，不更新档案其他字段。
     * 用于「员工管理 → 签名笔迹」独立弹框保存。
     */
    @Operation(summary = "保存员工签名笔迹")
    @PreAuthorize("hasAuthority('org:employee:add')")
    @PostMapping("/signUpsert")
    public Result<Void> signUpsert(@RequestBody @Valid EmployeeSignUpsertDTO upsertDTO) {
        sysEmployeeService.saveSignImage(upsertDTO.getId(), upsertDTO.getSignImage());
        return Result.success("签名保存成功", null);
    }
}
