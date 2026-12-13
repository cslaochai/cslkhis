package com.his.patient.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.patient.dto.CheckupDTO;
import com.his.patient.dto.CheckupReportQueryDTO;
import com.his.patient.service.CheckupService;
import com.his.patient.vo.CheckupReportVO;
import com.his.patient.vo.CheckupVO;
import com.his.spi.vo.ItemCatalogVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 体检控制器（套餐 / 登记 / 结果 / 总检）。
 */
@Tag(name = "体检管理")
@RestController
@RequestMapping("/patient/checkup")
@RequiredArgsConstructor
public class CheckupController {

    private final CheckupService checkupService;

    /**
     * 新增或修改体检套餐，项目明细按整单替换写入。
     * 用于体检套餐页「新增/修改套餐」弹框保存。
     */
    @PreAuthorize("hasAuthority('checkup:package:add')")
    @Operation(summary = "套餐保存（新增/更新，整单替换明细）")
    @PostMapping("/package/save")
    public Result<CheckupVO.PackageVO> savePackage(@Valid @RequestBody CheckupDTO.PackageSave dto) {
        return Result.success("套餐已保存", checkupService.savePackage(dto));
    }

    /**
     * 体检套餐分页查询。
     * 用于体检套餐页查询表格，也用于体检登记时拉可选套餐清单。
     */
    @PreAuthorize("hasAuthority('checkup:package:list')")
    @Operation(summary = "套餐分页")
    @PostMapping("/package/listPage")
    public Result<PageResult<CheckupVO.PackageVO>> packagePage(@Valid @RequestBody CheckupDTO.PackageQuery dto) {
        var page = checkupService.packagePage(dto);
        return Result.success(PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(),
                page.getRecords()));
    }

    /**
     * 取单个套餐及其项目明细。
     * 用于体检套餐编辑弹框的回显取数。
     */
    @PreAuthorize("hasAuthority('checkup:package:list')")
    @Operation(summary = "套餐详情")
    @GetMapping("/package/getDetailById")
    public Result<CheckupVO.PackageVO> getPackage(@RequestParam Long id) {
        return Result.success(checkupService.getPackage(id));
    }

    /**
     * 体检套餐明细可选的项目目录：检验（sys_laboratory_item）/ 检查（sys_inspection_item）/
     * 一般检查（sys_treatment_item）三段，可按编码或名称过滤。
     * 套餐明细只能从这份目录里选，名称与价格以目录为准。
     * 用于体检套餐编辑弹框的项目下拉。
     */
    @PreAuthorize("hasAuthority('checkup:package:list')")
    @Operation(summary = "套餐项目目录下拉")
    @GetMapping("/package/selectItemList")
    public Result<List<ItemCatalogVO>> selectItemList(@RequestParam(required = false) Integer itemSource,
                                                      @RequestParam(required = false) String keyword) {
        return Result.success(checkupService.selectItemList(itemSource, keyword));
    }

    /**
     * 停用一份体检套餐，停用后不再出现在登记可选清单。
     * 用于体检套餐页操作列的停用动作。
     */
    @PreAuthorize("hasAuthority('checkup:package:edit')")
    @Operation(summary = "套餐停用")
    @PostMapping("/package/disable")
    public Result<Void> disablePackage(@RequestParam Long id) {
        checkupService.disablePackage(id);
        return Result.success("套餐已停用", null);
    }

    /**
     * 提交定价审核：草稿/已驳回 → 待审核。提交后价格与明细锁定，审批通过前不参与登记。
     * 用于体检套餐页操作列「提交审核」。
     */
    @PreAuthorize("hasAuthority('checkup:package:add')")
    @Operation(summary = "套餐提交审核（草稿/驳回 → 待审核）")
    @PostMapping("/package/submitReview")
    public Result<CheckupVO.PackageVO> submitReview(@RequestParam Long id) {
        return Result.success("已提交审核", checkupService.submitReview(id));
    }

    /**
     * 撤回审核：待审核 → 草稿，仅提交人本人可撤回。
     * 用于体检套餐页操作列「撤回」。
     */
    @PreAuthorize("hasAuthority('checkup:package:add')")
    @Operation(summary = "套餐撤回审核（待审核 → 草稿）")
    @PostMapping("/package/withdrawReview")
    public Result<CheckupVO.PackageVO> withdrawReview(@RequestParam Long id) {
        return Result.success("已撤回审核", checkupService.withdrawReview(id));
    }

    /**
     * 审批通过：待审核 → 已生效，通过后套餐进入体检登记可选清单。
     * 用于体检套餐页操作列「通过」。
     */
    @PreAuthorize("hasAuthority('checkup:package:approve')")
    @Operation(summary = "套餐审批通过（待审核 → 已生效）")
    @PostMapping("/package/approve")
    public Result<CheckupVO.PackageVO> approvePackage(@Valid @RequestBody CheckupDTO.PackageReview dto) {
        return Result.success("已审批通过，套餐生效", checkupService.approve(dto));
    }

    /**
     * 审批驳回：待审核 → 已驳回，意见必填。
     * 用于体检套餐页操作列「驳回」。
     */
    @PreAuthorize("hasAuthority('checkup:package:approve')")
    @Operation(summary = "套餐审批驳回（待审核 → 已驳回）")
    @PostMapping("/package/reject")
    public Result<CheckupVO.PackageVO> rejectPackage(@Valid @RequestBody CheckupDTO.PackageReview dto) {
        return Result.success("已驳回，退回修改", checkupService.reject(dto));
    }

    /**
     * 为患者建立一次体检登记，并按所选套餐项目预生成待录入的结果空行。
     * 用于体检管理页「新增登记」弹框保存。
     */
    @PreAuthorize("hasAuthority('checkup:record:add')")
    @Operation(summary = "体检登记（按套餐项目预生成结果空行）")
    @PostMapping("/record/create")
    public Result<CheckupVO.RecordVO> createRecord(@Valid @RequestBody CheckupDTO.RecordCreate dto) {
        return Result.success("体检登记成功", checkupService.createRecord(dto));
    }

    /**
     * 体检登记分页查询。
     * 用于体检管理页查询卡与登记表格。
     */
    @PreAuthorize("hasAuthority('checkup:record:list')")
    @Operation(summary = "体检登记分页")
    @PostMapping("/record/listPage")
    public Result<PageResult<CheckupVO.RecordVO>> recordPage(@Valid @RequestBody CheckupDTO.RecordQuery dto) {
        var page = checkupService.recordPage(dto);
        return Result.success(PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(),
                page.getRecords()));
    }

    /**
     * 取一次体检登记及其全部结果明细；读取时顺带把明细已录完的登记状态推进为已完成。
     * 用于体检详情弹框与总检弹框的取数。
     */
    @PreAuthorize("hasAuthority('checkup:record:list')")
    @Operation(summary = "体检登记详情（含结果明细；顺带判定明细录完→已完成）")
    @GetMapping("/record/getDetailById")
    public Result<CheckupVO.RecordVO> getRecord(@RequestParam Long recordId) {
        return Result.success(checkupService.refreshFinishStatus(recordId));
    }

    /**
     * 把登记为已登记的受检者置为检查中，状态机的前进动作。
     * 用于体检管理页操作列「开始体检」。
     */
    @PreAuthorize("hasAuthority('checkup:record:edit')")
    @Operation(summary = "开始体检（1→2）")
    @PostMapping("/record/start")
    public Result<Void> start(@RequestParam Long recordId) {
        checkupService.startCheckup(recordId);
        return Result.success("已开始体检", null);
    }

    /**
     * 保存体检登记下单个项目的检查结果。
     * 用于体检详情弹框的逐项结果录入。
     */
    @PreAuthorize("hasAuthority('checkup:result:save')")
    @Operation(summary = "单项结果录入")
    @PostMapping("/result/save")
    public Result<CheckupVO.ResultVO> saveResult(@Valid @RequestBody CheckupDTO.ResultSave dto) {
        return Result.success("结果已保存", checkupService.saveResult(dto));
    }

    /**
     * 出具总检结论并把登记推进到已出报告。
     * 用于体检详情的「总检出报告」弹框提交。
     */
    @PreAuthorize("hasAuthority('checkup:record:edit')")
    @Operation(summary = "总检出报告（3→4）")
    @PostMapping("/record/conclude")
    public Result<CheckupVO.RecordVO> conclude(@Valid @RequestBody CheckupDTO.Conclusion dto) {
        return Result.success("体检报告已出", checkupService.conclude(dto));
    }

    /**
     * 删除一次体检登记，只有尚未开始检查的登记可删。
     * 用于体检管理页操作列的删除动作。
     */
    @PreAuthorize("hasAuthority('checkup:record:delete')")
    @Operation(summary = "删除登记（仅已登记可删）")
    @PostMapping("/record/deleteById")
    public Result<Void> deleteRecord(@RequestParam Long recordId) {
        checkupService.deleteRecord(recordId);
        return Result.success("登记已删除", null);
    }

    /**
     * 体检结果分页：只列已出报告（4）的体检单，行上带项目数与异常/待查项数。
     * 用于「体检结果」页查询卡与结果列表。
     */
    @PreAuthorize("hasAuthority('checkup:result:list')")
    @Operation(summary = "体检结果分页（仅已出报告）")
    @PostMapping("/report/listPage")
    public Result<PageResult<CheckupReportVO>> reportPage(@Valid @RequestBody CheckupReportQueryDTO dto) {
        var page = checkupService.reportPage(dto);
        return Result.success(PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(),
                page.getRecords()));
    }

    /**
     * 取一份已出报告的完整结果明细（只读，不推进单据状态）。
     * 用于「体检结果」页查看/打印报告弹框。
     */
    @PreAuthorize("hasAuthority('checkup:result:list')")
    @Operation(summary = "体检报告详情（只读，仅已出报告）")
    @GetMapping("/report/getDetailById")
    public Result<CheckupVO.RecordVO> getReport(@RequestParam Long recordId) {
        return Result.success(checkupService.getReport(recordId));
    }
}
