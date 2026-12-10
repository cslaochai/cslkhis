package com.his.inpatient.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.inpatient.dto.DischargeCertificateIssueDTO;
import com.his.inpatient.dto.DischargeCertificatePageQueryDTO;
import com.his.inpatient.dto.DischargeCertificatePrintDTO;
import com.his.inpatient.dto.DischargeCertificateVoidDTO;
import com.his.inpatient.service.DischargeCertificateService;
import com.his.inpatient.vo.DischargeCertificateVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 出院证明（诊断证明 / 出院证）。
 */
@Tag(name = "出院证明")
@RestController
@RequestMapping("/patient/dischargeCertificate")
@RequiredArgsConstructor
public class DischargeCertificateController {

    private static final String READ = "hasAnyAuthority('ipd:inpatient:list', 'ipd:settlement:list')";
    private static final String WRITE = "hasAuthority('ipd:inpatient:edit')";

    private final DischargeCertificateService dischargeCertificateService;

    /**
     * 开具诊断证明 / 出院证：开证即留痕，病人信息按开证时点快照。
     */
    @PreAuthorize(WRITE)
    @Operation(summary = "开具出院证明（诊断证明 / 出院证）")
    @PostMapping("/issue")
    public Result<DischargeCertificateVO> issue(@Valid @RequestBody DischargeCertificateIssueDTO dto) {
        return Result.success("证明已开具", dischargeCertificateService.issue(dto));
    }

    /**
     * 证明详情：出具与补打前回显。
     */
    @PreAuthorize(READ)
    @Operation(summary = "出院证明详情")
    @GetMapping("/getDetailById")
    public Result<DischargeCertificateVO> getDetailById(@RequestParam Long id) {
        return Result.success(dischargeCertificateService.detail(id));
    }

    /**
     * 证明分页：按入院、患者、类型与状态筛。
     */
    @PreAuthorize(READ)
    @Operation(summary = "出院证明分页")
    @PostMapping("/listPage")
    public Result<PageResult<DischargeCertificateVO>> listPage(
            @Valid @RequestBody DischargeCertificatePageQueryDTO query) {
        var page = dischargeCertificateService.listPage(query);
        return Result.success(PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(),
                page.getRecords()));
    }

    /**
     * 某次住院的全部证明：出院办理页回显已开证明。
     */
    @PreAuthorize(READ)
    @Operation(summary = "按入院次列出全部出院证明")
    @GetMapping("/selectList")
    public Result<List<DischargeCertificateVO>> selectList(@RequestParam Long admissionId) {
        return Result.success(dischargeCertificateService.listByAdmission(admissionId));
    }

    /**
     * 作废证明：只改状态不删行，作废原因必填。
     */
    @PreAuthorize(WRITE)
    @Operation(summary = "作废出院证明")
    @PostMapping("/void")
    public Result<DischargeCertificateVO> voidCert(@Valid @RequestBody DischargeCertificateVoidDTO dto) {
        return Result.success("证明已作废", dischargeCertificateService.voidCert(dto));
    }

    /**
     * 打印证明：写打印台账，第 2 次起必须填补打原因。
     */
    @PreAuthorize(WRITE)
    @Operation(summary = "打印出院证明（写打印台账）")
    @PostMapping("/print")
    public Result<DischargeCertificateVO> print(@Valid @RequestBody DischargeCertificatePrintDTO dto) {
        return Result.success("已记录打印", dischargeCertificateService.print(dto));
    }
}