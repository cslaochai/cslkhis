package com.his.clinical.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.clinical.dto.PublicHealthAuditDTO;
import com.his.clinical.dto.PublicHealthCandidateQueryDTO;
import com.his.clinical.dto.PublicHealthCandidateSubmitDTO;
import com.his.clinical.dto.PublicHealthPageQueryDTO;
import com.his.clinical.dto.PublicHealthSubmitDTO;
import com.his.clinical.service.PublicHealthReportService;
import com.his.clinical.vo.BizPublicHealthReportVO;
import com.his.clinical.vo.PublicHealthCandidateVO;
import com.his.spi.vo.ReportPreviewVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * 公卫上报控制器（菜单 618 /public-health）。
 */
@Tag(name = "公卫上报")
@RestController
@RequestMapping("/charge/publicHealth")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('emr:publicHealth:list')")
public class PublicHealthReportController {

    private final PublicHealthReportService publicHealthReportService;

    /**
     * 上报台账分页：按上报类型、上报状态、患者与关键词收口。
     * 用于公卫上报页的查询卡与上报记录表格。
     */
    @Operation(summary = "分页查询上报记录")
    @PostMapping("/listPage")
    public Result<PageResult<BizPublicHealthReportVO>> listPage(@Valid @RequestBody PublicHealthPageQueryDTO queryDTO) {
        return Result.success(publicHealthReportService.selectReportPage(
                queryDTO.getPatientId(),
                queryDTO.getReportType(),
                queryDTO.getReportStatus(),
                queryDTO.getPatientName(),
                queryDTO.getKeyword(),
                queryDTO.getPageNum(),
                queryDTO.getPageSize()));
    }

    /**
     * 单条上报详情：按上报 id 取完整上报内容与审核结论。
     * 供上报审核环节回看待审上报时取数。
     */
    @Operation(summary = "获取上报详情")
    @GetMapping("/getById")
    public Result<BizPublicHealthReportVO> getById(@RequestParam Long id) {
        return Result.success(publicHealthReportService.getReportDetail(id));
    }

    /**
     * 提交上报：写入即置为已上报，上报人取当前登录态、不采信前端传值。
     * 用于公卫上报页的新增上报弹框保存。
     */
    @PreAuthorize("hasAuthority('emr:publicHealth:add')")
    @Operation(summary = "提交上报（提交即「已上报」，服务端回填上报人）")
    @PostMapping("/submitReport")
    public Result<BizPublicHealthReportVO> submitReport(@Valid @RequestBody PublicHealthSubmitDTO submitDTO) {
        return Result.success("提交成功", publicHealthReportService.submitReport(submitDTO));
    }

    /**
     * 审核上报：只对待审核的上报生效，通过与驳回都留审核人与审核意见。
     * 用于公卫上报页台账行的审核动作。
     */
    @PreAuthorize("hasAuthority('emr:publicHealth:edit')")
    @Operation(summary = "审核上报（仅「待审核」可审；通过置 2，驳回置 3，审核人服务端兜底）")
    @PostMapping("/auditReport")
    public Result<Void> auditReport(@Valid @RequestBody PublicHealthAuditDTO auditDTO) {
        boolean success = publicHealthReportService.auditReport(
                auditDTO.getId(), auditDTO.getApproved(), auditDTO.getAuditBy(), auditDTO.getRemark());
        return success ? Result.success("审核成功", null) : Result.error("审核失败");
    }

    /**
     * 报文预览：按上报类型给出患者、诊断、上报内容分段与缺失项提醒，供人工录入对方系统时照此抄录。
     * 只读，不改上报状态、不触发任何外发。
     */
    @PreAuthorize("hasAuthority('emr:publicHealth:list')")
    @Operation(summary = "报文预览（分段字段 + 缺失项提醒，不改状态）")
    @GetMapping("/preview")
    public Result<ReportPreviewVO> preview(@RequestParam Long id) {
        return Result.success(publicHealthReportService.preview(id));
    }

    /**
     * 慢病应报候选：门诊病历里命中慢病口径、且还没建过上报行的那一条。
     * 只读，用于「慢病发现」弹框的候选列表。
     */
    @PreAuthorize("hasAuthority('emr:publicHealth:list')")
    @Operation(summary = "慢病应报候选分页（门诊病历命中慢病口径且未上报）")
    @PostMapping("/listCandidate")
    public Result<PageResult<PublicHealthCandidateVO>> listCandidate(@Valid @RequestBody PublicHealthCandidateQueryDTO queryDTO) {
        return Result.success(publicHealthReportService.listCandidate(queryDTO));
    }

    /**
     * 候选批量转上报：按病历回查患者与诊断，逐条生成「慢性病」类型的待审核上报行。
     * 已报过的会被跳过，返回值是实际新建条数。
     */
    @PreAuthorize("hasAuthority('emr:publicHealth:add')")
    @Operation(summary = "慢病候选批量转上报（按病历回查，已报过的跳过）")
    @PostMapping("/batchSubmitCandidate")
    public Result<Integer> batchSubmitCandidate(@Valid @RequestBody PublicHealthCandidateSubmitDTO submitDTO) {
        int created = publicHealthReportService.batchSubmitCandidate(submitDTO.getRecordIds());
        return Result.success(created > 0 ? "已生成 " + created + " 条上报" : "所选病历均已上报过", created);
    }
}
