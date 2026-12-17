package com.his.patient.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.common.exception.BusinessException;
import com.his.patient.dto.CheckupDTO;
import com.his.patient.service.CheckupReportService;
import com.his.patient.service.CheckupService;
import com.his.patient.vo.CheckupVO;
import com.his.spi.vo.ItemCatalogVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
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

    private final CheckupReportService checkupReportService;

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
    @PreAuthorize("hasAuthority('checkup:record:conclude')")
    @Operation(summary = "总检提交（兼容旧入口，等同 /report/submit）")
    @PostMapping("/record/conclude")
    public Result<CheckupVO.RecordVO> conclude(@Valid @RequestBody CheckupDTO.Conclusion dto) {
        return Result.success("已提交终审，等待审核签发", checkupService.conclude(dto));
    }

    /**
     * 总检提交：写结论与建议，报告进入待审核，等另一名医师终检签发。
     * 用于体检详情的「总检提交」弹框。
     */
    @PreAuthorize("hasAuthority('checkup:record:conclude')")
    @Operation(summary = "总检提交（3→报告待审核）")
    @PostMapping("/report/submit")
    public Result<CheckupVO.RecordVO> submitReport(@Valid @RequestBody CheckupDTO.Conclusion dto) {
        return Result.success("已提交终审，等待审核签发", checkupService.conclude(dto));
    }

    /**
     * 终检审核签发：报告待审核 → 已签发，登记回写 4-已出报告，并生成签名 PDF。
     * 用于体检管理页「报告待审核」列表的签发动作。
     */
    @PreAuthorize("hasAuthority('checkup:report:audit')")
    @Operation(summary = "终检签发（待审核 → 已签发）")
    @PostMapping("/report/audit")
    public Result<CheckupVO.RecordVO> auditReport(@Valid @RequestBody CheckupDTO.ReportAudit dto) {
        return Result.success("报告已签发", checkupReportService.audit(dto));
    }

    /**
     * 终检退回：报告待审核 → 已退回，意见必填，总检医师修改后重新提交。
     * 用于体检管理页「报告待审核」列表的退回动作。
     */
    @PreAuthorize("hasAuthority('checkup:report:reject')")
    @Operation(summary = "终检退回（待审核 → 已退回）")
    @PostMapping("/report/reject")
    public Result<CheckupVO.RecordVO> rejectReport(@Valid @RequestBody CheckupDTO.ReportReject dto) {
        return Result.success("已退回总检医师", checkupReportService.reject(dto));
    }

    /**
     * 取已签发报告 PDF（签名归档文件，不是浏览器打印）。
     * 用于体检报告页「打印」在新窗口打开归档 PDF；浏览器另存为 PDF 的默认文件名取
     * Content-Disposition：患者{姓名}_{套餐名}检查_{日期}.pdf。
     */
    @PreAuthorize("hasAuthority('checkup:record:list')")
    @Operation(summary = "体检报告 PDF 打开")
    @GetMapping("/report/pdf")
    public ResponseEntity<Resource> reportPdf(@RequestParam Long recordId) {
        File file = checkupReportService.pdfFile(recordId);
        if (file == null) {
            throw new BusinessException("报告 PDF 尚未生成，请确认报告已签发");
        }
        String fileName = URLEncoder.encode(checkupReportService.pdfDownloadName(recordId), StandardCharsets.UTF_8)
                .replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + fileName)
                .contentType(MediaType.APPLICATION_PDF)
                .body(new FileSystemResource(file));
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
     * 取一份已出报告的完整结果明细（只读，不推进单据状态）。
     * 用于「体检登记」列表查看/打印报告弹框。
     */
    @PreAuthorize("hasAuthority('checkup:record:list')")
    @Operation(summary = "体检报告详情（只读，仅已出报告）")
    @GetMapping("/report/getDetailById")
    public Result<CheckupVO.RecordVO> getReport(@RequestParam Long recordId) {
        return Result.success(checkupService.getReport(recordId));
    }
}
