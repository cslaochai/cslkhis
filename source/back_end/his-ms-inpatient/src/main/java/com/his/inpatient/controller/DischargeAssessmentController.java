package com.his.inpatient.controller;

import com.his.common.base.Result;
import com.his.inpatient.dto.DischargeAssessmentSaveDTO;
import com.his.inpatient.entity.BizDischargeAssessment;
import com.his.inpatient.service.DischargeAssessmentService;
import com.his.inpatient.vo.DischargeCriteriaItemVO;
import com.his.inpatient.vo.DischargeDraftVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 出院评估：标准项、草稿预判、签名、上级复签。
 * <p>
 * 出院办理本身仍在 {@link InpatientController#discharge}，本类只负责「该不该出」的记录与签名。
 */
@Tag(name = "住院出院评估")
@RestController
@RequestMapping("/patient/inpatient/discharge")
@RequiredArgsConstructor
public class DischargeAssessmentController {

    private final DischargeAssessmentService dischargeAssessmentService;

    @Operation(summary = "按主要诊断取出院标准项模板")
    @GetMapping("/criteria")
    @PreAuthorize("hasAnyAuthority('ipd:record:list', 'ipd:record:edit', 'ipd:order:list')")
    public Result<List<DischargeCriteriaItemVO>> criteria(@RequestParam Long admissionId) {
        return Result.success(dischargeAssessmentService.criteria(admissionId));
    }

    @Operation(summary = "生成出院评估草稿（按当前数据算达标项，不落库）")
    @PostMapping("/assessment/draft")
    @PreAuthorize("hasAnyAuthority('ipd:record:edit', 'ipd:order:add')")
    public Result<DischargeDraftVO> draft(@RequestParam Long admissionId) {
        return Result.success(dischargeAssessmentService.draft(admissionId));
    }

    @Operation(summary = "保存并签名出院评估单")
    @PostMapping("/assessment/save")
    @PreAuthorize("hasAuthority('ipd:record:edit')")
    public Result<String> save(@Valid @RequestBody DischargeAssessmentSaveDTO dto) {
        return Result.success("评估已签名", String.valueOf(dischargeAssessmentService.save(dto)));
    }

    @Operation(summary = "查询最近一张出院评估单")
    @GetMapping("/assessment/latest")
    @PreAuthorize("hasAnyAuthority('ipd:record:list', 'ipd:record:edit', 'ipd:inpatient:list')")
    public Result<BizDischargeAssessment> latest(@RequestParam Long admissionId) {
        return Result.success(dischargeAssessmentService.latest(admissionId));
    }

    @Operation(summary = "上级医师复签（结论「需上级确认」转「符合/不符合」）")
    @PostMapping("/assessment/senior-review")
    @PreAuthorize("hasAuthority('ipd:record:edit')")
    public Result<Void> seniorReview(@RequestParam Long id,
                                     @RequestParam Integer conclusion) {
        dischargeAssessmentService.seniorReview(id, conclusion);
        return Result.success();
    }
}
