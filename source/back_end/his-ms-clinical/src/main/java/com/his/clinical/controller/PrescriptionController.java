package com.his.clinical.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.clinical.dto.PrescriptionAuditDTO;
import com.his.clinical.dto.PrescriptionQueryDTO;
import com.his.clinical.dto.PrescriptionPageQueryDTO;
import com.his.clinical.dto.PrescriptionRationalQueryDTO;
import com.his.clinical.dto.DrugRationalDraftQueryDTO;
import com.his.clinical.service.PrescriptionService;
import com.his.clinical.vo.BizPrescriptionVO;
import com.his.clinical.vo.PrescriptionRationalVO;
import com.his.spi.service.PatientFacadeService;
import com.his.spi.vo.DrugRationalCheckHitVO;
import com.his.common.entity.CurrentUser;
import com.his.common.utils.UserUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 医生工作站 - 处方管理控制器
 */
@Tag(name = "医生工作站-处方")
@RestController
@RequestMapping("/prescription")
@RequiredArgsConstructor
@PreAuthorize("hasAnyAuthority('opd:doctorWorkstation:list', 'pharmacy:prescriptionAudit:list', 'opd:emergencyDoctor:list')")
public class PrescriptionController {

    private final PrescriptionService prescriptionService;
    private final PatientFacadeService patientFacadeService;

    /**
     * 取一名患者本次挂号下的处方清单：越权访问该就诊人时直接拒绝。
     * 用于医生工作站接诊面板展示与回看已开处方。
     */
    @Operation(summary = "查询处方列表")
    @GetMapping("/getByPatientId")
    public Result<List<BizPrescriptionVO>> getByPatientId(@Valid PrescriptionQueryDTO queryDTO) {
        if (patientFacadeService.patientScopeViolated(queryDTO.getPatientId())) {
            return Result.error("无权查询该就诊人的处方");
        }
        List<BizPrescriptionVO> resultList = prescriptionService.getByPatientId(queryDTO);
        return Result.success(resultList);
    }

    /**
     * 处方分页：关键字命中处方号/患者姓名/患者号，只看未审方时以审方签名缺失为准。
     * 用于药师审方工作台的查询卡与处方表格。
     */
    @Operation(summary = "处方分页查询（审方工作台；unauditedOnly=true 只看未审方）")
    @GetMapping("/listPage")
    public Result<PageResult<BizPrescriptionVO>> listPage(@Valid PrescriptionPageQueryDTO query) {
        return Result.success(prescriptionService.listPage(query));
    }

    /**
     * 处方审核：签审方意见并落药师电子签名，通过置已审核、退回带意见通知开方医生。
     * 用于审方工作台表格行的「审方」通过与退回两个动作；签名后处方内容锁定。
     */
    // 审方动作两套码并存：药师用审方菜单自己的 pharmacy:prescriptionAudit:edit（与前端按钮 v-perm 同源），
    // 医生站回看处方时若从工作站侧触发审方动作仍走 opd:doctorWorkstation:edit。只认后者会把「有审方菜单、
    // 无工作站编辑权」的临床药师挡在 403。
    @PreAuthorize("hasAnyAuthority('pharmacy:prescriptionAudit:edit', 'opd:doctorWorkstation:edit')")
    @Operation(summary = "处方审核（审方药师签名；处方状态置「已审核」）")
    @PostMapping("/audit")
    public Result<BizPrescriptionVO> audit(@Valid @RequestBody PrescriptionAuditDTO dto) {
        CurrentUser user = UserUtils.getCurrentUser();
        return Result.success(prescriptionService.auditPrescription(
                dto,
                UserUtils.getCurrentUser().getEmployeeId(),
                UserUtils.getCurrentUser().getRealName(),
                user == null ? null : user.getDeptId(),
                user == null ? null : user.getDeptName(),
                dto.getPin()));
    }

    /**
     * 处方合理用药批量审查：相互作用与剂量上限核查结果只作行内标注，不写库、不改状态。
     * 用于审方工作台列表加载后给整页处方补一轮风险提示。
     */
    @PreAuthorize("hasAnyAuthority('opd:doctorWorkstation:list', 'pharmacy:prescriptionAudit:list')")
    @Operation(summary = "处方合理用药批量审查（只读标注，不落库）")
    @PostMapping("/rationalCheck")
    public Result<List<PrescriptionRationalVO>> rationalCheck(@Valid @RequestBody PrescriptionRationalQueryDTO queryDTO) {
        return Result.success(prescriptionService.rationalCheck(queryDTO.getPrescriptionIds()));
    }

    /**
     * 开方实时审方（前置审方）：医生工作台处方行未保存时按行数据即时比对，命中实时提示。
     * 只读、不落库，与 rationalCheck 共用药品域同一套判定。
     */
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "开方实时审方（处方行数据，不落库）")
    @PostMapping("/rationalCheckDraft")
    public Result<List<DrugRationalCheckHitVO>> rationalCheckDraft(
            @Valid @RequestBody DrugRationalDraftQueryDTO queryDTO) {
        return Result.success(prescriptionService.rationalCheckDraft(queryDTO.getItems()));
    }
}
