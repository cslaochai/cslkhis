package com.his.operation.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.common.base.Result;
import com.his.operation.dto.*;
import com.his.operation.service.OperationApplyService;
import com.his.operation.vo.OperationApplyVO;
import com.his.operation.vo.OperationMyCaseVO;
import com.his.operation.vo.OperationScheduleCandidatesVO;
import com.his.operation.vo.OperationScheduleMatrixVO;
import com.his.operation.vo.OperationTeamChangeVO;
import com.his.operation.vo.AiSuggestResultVO;
import com.his.operation.vo.RoomUtilizationVO;
import com.his.spi.service.DeptScopeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 住院手术闭环端点
 */
@Tag(name = "住院手术闭环")
@RestController
@RequestMapping("/patient/inpatient/operationApply")
@RequiredArgsConstructor
@PreAuthorize("hasAnyAuthority('ipd:anesthesia:list', 'ipd:surgery:list', 'ipd:operationCount:list')")
public class OperationApplyController {

    private final OperationApplyService operationApplyService;
    private final DeptScopeService deptScopeService;

    @Operation(summary = "手术申请分页（状态/术式/主刀/手术间/日期范围/关键字）")
    @GetMapping("/listPage")
    public Result<IPage<OperationApplyVO>> listPage(@Valid OperationApplyPageQueryDTO query) {
        return Result.success(operationApplyService.listPage(query));
    }

    /**
     * 手术室公告屏（走廊电视 /board/or）专用：全院今日台次，登录即可读。
     * <p>类上的权限按「谁能排台/看麻醉」收，主刀医生与病房护士都没有这枚码，
     * 屏上就是 403；这里把口径收到登录即可，只读，且按全院返回（不分科室）。
     * 排台、审批、定版等写操作仍在各自方法上按原权限码收口。
     */
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "手术室公告屏：今日台次（全院，登录可读）")
    @GetMapping("/board/listPage")
    public Result<IPage<OperationApplyVO>> boardListPage(@Valid OperationApplyPageQueryDTO query) {
        return Result.success(deptScopeService.withBoardScope(() -> operationApplyService.listPage(query)));
    }

    /**
     * 我的台次：主刀 / 助手 / 麻醉 / 巡回 / 洗手五类身份按当前登录人自匹配，不分角色。
     * 方法级权限覆盖类级的「手术排期可见」，护士只需这枚码就能看自己今天站哪台。
     */
    @PreAuthorize("hasAuthority('ipd:surgery:myList')")
    @Operation(summary = "我的手术台次（五类身份合一；date 空按今天，含上一台/下一台交接人）")
    @GetMapping("/listMyCases")
    public Result<List<OperationMyCaseVO>> listMyCases(@RequestParam(required = false) String date) {
        return Result.success(operationApplyService.listMyCases(date));
    }

    @PreAuthorize("hasAuthority('ipd:surgery:detail')")
    @Operation(summary = "手术申请详情")
    @GetMapping("/getDetailById")
    public Result<OperationApplyVO> getDetailById(@RequestParam Long applyId) {
        return Result.success(operationApplyService.getDetailById(applyId));
    }

    @Operation(summary = "某次住院的全部手术申请（按发生顺序升序）")
    @GetMapping("/listByAdmission")
    public Result<List<OperationApplyVO>> listByAdmission(@RequestParam Long admissionId) {
        return Result.success(operationApplyService.listByAdmission(admissionId));
    }

    @PreAuthorize("hasAuthority('ipd:surgery:add')")
    @Operation(summary = "发起/修改手术申请（返回手术申请单号；修改仅限「待排期」）")
    @PostMapping("/save")
    public Result<String> save(@RequestBody @Valid OperationApplyUpsertDTO dto) {
        return Result.success("手术申请已提交（等待手术室排台）", operationApplyService.save(dto));
    }

    @PreAuthorize("hasAuthority('ipd:surgery:schedule')")
    @Operation(summary = "排台（占位：锁手术间与时段，24 小时内需审批并定版）")
    @PostMapping("/schedule")
    public Result<Void> schedule(@RequestBody @Valid OperationScheduleDTO dto) {
        operationApplyService.schedule(dto);
        return Result.success("已排台占位，24 小时内需完成审批与定版", null);
    }

    @PreAuthorize("hasAuthority('ipd:surgery:schedule')")
    @Operation(summary = "排台人员候选（申请科室 + 术式级别 + 技术授权收口）")
    @GetMapping("/scheduleCandidates")
    public Result<OperationScheduleCandidatesVO> scheduleCandidates(@RequestParam Long applyId) {
        return Result.success(operationApplyService.scheduleCandidates(applyId));
    }

    /**
     * 改派只换人不动时段：人员临时来不了（急诊手术、身体原因、外出会议）走这里；
     * 换时段仍走停台重排。资质按排台同一候选池校验，换完留痕并退回重新核对。
     */
    @PreAuthorize("hasAuthority('ipd:surgery:reassign')")
    @Operation(summary = "手术人员改派（换主刀/助手/麻醉/巡回/洗手护士，不动手术间与时段）")
    @PostMapping("/reassignTeam")
    public Result<String> reassignTeam(@RequestBody @Valid OperationTeamReassignDTO dto) {
        return Result.success(operationApplyService.reassignTeam(dto));
    }

    /**
     * 改派留痕（医务科、病案质控事后审计：这台手术换过谁、什么原因、谁操作的）
     */
    @PreAuthorize("hasAnyAuthority('ipd:surgery:list', 'ipd:surgery:reassign')")
    @Operation(summary = "手术人员改派留痕列表")
    @GetMapping("/listTeamChanges")
    public Result<List<OperationTeamChangeVO>> listTeamChanges(@RequestParam Long applyId) {
        return Result.success(operationApplyService.listTeamChanges(applyId));
    }

    /**
     * 两级审批各持一码：科主任 {@code ipd:surgery:approveDept} 签本科一~三级，医务科 {@code ipd:surgery:approve} 只复核四级。
     * 层级、级别、先后顺序在 service 里校验，这里只把「不是审批人」挡在门外。
     */
    @PreAuthorize("hasAnyAuthority('ipd:surgery:approveDept', 'ipd:surgery:approve')")
    @Operation(summary = "审批（科主任审本科一~三级 / 医务科复核四级；驳回释放占位）")
    @PostMapping("/approve")
    public Result<Void> approve(@RequestBody @Valid OperationApproveDTO dto) {
        operationApplyService.approve(dto);
        return Result.success("审批已记录", null);
    }

    @PreAuthorize("hasAuthority('ipd:surgery:confirm')")
    @Operation(summary = "排台定版（审批通过且已派麻醉才可定版）")
    @PostMapping("/confirmSchedule")
    public Result<Void> confirmSchedule(@RequestBody @Valid OperationScheduleConfirmDTO dto) {
        operationApplyService.confirmSchedule(dto);
        return Result.success("已定版", null);
    }

    @PreAuthorize("hasAuthority('ipd:surgery:preopCheck')")
    @Operation(summary = "术前核对（已排期→术前核对完成；4 项必核项缺一不可）")
    @PostMapping("/preopCheck")
    public Result<Void> preopCheck(@RequestBody @Valid OperationPreopCheckDTO dto) {
        operationApplyService.preopCheck(dto);
        return Result.success("术前核对已完成", null);
    }

    @PreAuthorize("hasAuthority('ipd:surgery:start')")
    @Operation(summary = "手术开始（记实际开始时间，公告屏转「进行中」）")
    @PostMapping("/start")
    public Result<Void> start(@RequestBody @Valid OperationStartDTO dto) {
        operationApplyService.start(dto);
        return Result.success("已登记开台时间", null);
    }

    @PreAuthorize("hasAuthority('ipd:surgery:finish')")
    @Operation(summary = "手术完成（回写病案首页手术明细 + 手术记录病历）")
    @PostMapping("/finish")
    public Result<Void> finish(@RequestBody @Valid OperationFinishDTO dto) {
        operationApplyService.finish(dto);
        return Result.success("手术已完成（已回写病案首页手术明细与手术记录病历）", null);
    }

    @PreAuthorize("hasAuthority('ipd:surgery:delete')")
    @Operation(summary = "取消手术（仅「待排期/已排期」可取消；已核对不可取消）")
    @PostMapping("/cancel")
    public Result<Void> cancel(@RequestBody @Valid OperationCancelDTO dto) {
        operationApplyService.cancel(dto);
        return Result.success("手术申请已取消", null);
    }

    @Operation(summary = "未完成手术数（工作台角标）")
    @GetMapping("/countUnfinished")
    public Result<Long> countUnfinished(@RequestParam(required = false) Long admissionId) {
        return Result.success(operationApplyService.countUnfinished(admissionId));
    }

    @PreAuthorize("hasAuthority('ipd:surgery:matrix')")
    @Operation(summary = "排台总表（某天 × 手术间矩阵；date 为空按今天）")
    @GetMapping("/scheduleMatrix")
    public Result<OperationScheduleMatrixVO> scheduleMatrix(
            @RequestParam(required = false) String date) {
        return Result.success(operationApplyService.scheduleMatrix(date));
    }

    @PreAuthorize("hasAuthority('ipd:surgery:utilization')")
    @Operation(summary = "手术间利用率（区间内各启用手术间台数/急诊/占用/利用率，末行全院合计；from/to 为空按今天）")
    @GetMapping("/roomUtilization")
    public Result<List<RoomUtilizationVO>> roomUtilization(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        return Result.success(operationApplyService.roomUtilization(from, to));
    }

    @Operation(summary = "AI 排台建议（贪心+约束，只出建议不落库；date 空按今天，roomIds 空=全部启用手术间）")
    @PostMapping("/aiSuggest")
    public Result<AiSuggestResultVO> aiSuggest(@RequestBody AiSuggestQueryDTO dto) {
        return Result.success(operationApplyService.aiSuggest(dto));
    }

    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "已用过的手术间（下拉候选）")
    @GetMapping("/room/selectList")
    public Result<List<String>> selectRoomList() {
        return Result.success(operationApplyService.roomList());
    }

    @Operation(summary = "术前核对要点字典（前端渲染勾选框）")
    @GetMapping("/checkItemList")
    public Result<List<OperationApplyVO.CheckItem>> checkItemList() {
        return Result.success(operationApplyService.checkItems());
    }
}

