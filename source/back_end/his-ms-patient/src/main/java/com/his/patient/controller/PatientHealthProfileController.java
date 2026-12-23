package com.his.patient.controller;

import com.his.common.base.Result;
import com.his.patient.service.PatientHealthProfileService;
import com.his.patient.vo.PatientHealthProfileVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 患者健康档案聚合控制器：过敏史、既往病史、手术外伤史、家族史、用药史、联系人六组档案的读接口入口。
 */
@Tag(name = "患者健康档案")
@RestController
@RequestMapping("/patient/profile")
@RequiredArgsConstructor
public class PatientHealthProfileController {

    /**
     * 六组档案（过敏史/既往病史/手术外伤史/家族史/用药史/联系人）的读权。
     * 除「健康档案」页岗位外，必须同时放各临床工作站：门诊医生工作站的病史带入直接依赖本接口，
     * 只认 patient:profile:list 会让医生 403（菜单 705 只授给管理员/临床药师/患者）。
     * 不含 patient:list——收费、导诊、药房不是临床岗，本接口出参未做临床裁剪。
     */
    private static final String PROFILE_READ = "hasAnyAuthority('patient:profile:list', 'opd:doctorWorkstation:list', 'ipd:inpatient:list', 'opd:emergencyDoctor:list', 'opd:triage:list')";

    private final PatientHealthProfileService patientHealthProfileService;

    /**
     * 一次带回一名患者健康档案的六组明细、主档文本投影与「只有文本没有明细」的分叉标记。
     * 用于「健康档案」页的唯一数据源，以及门诊/住院/急诊医生工作站的病史带入。
     */
    @Operation(summary = "查询患者健康档案（六组）")
    @PreAuthorize(PROFILE_READ)
    @GetMapping("/getDetail")
    public Result<PatientHealthProfileVO> getDetail(@RequestParam Long patientId) {
        return Result.success(patientHealthProfileService.getProfile(patientId));
    }
}
