package com.his.inpatient.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.inpatient.dto.DischargeHandoverPageQueryDTO;
import com.his.inpatient.dto.DischargeHandoverSaveDTO;
import com.his.inpatient.service.DischargeHandoverService;
import com.his.inpatient.vo.DischargeHandoverVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * 出院交接单（护士站办理离院、物品清点、陪送与床位终末处理）。
 */
@Tag(name = "出院交接")
@RestController
@RequestMapping("/patient/dischargeHandover")
@RequiredArgsConstructor
public class DischargeHandoverController {

    private static final String READ = "hasAnyAuthority('ipd:inpatient:list', 'ipd:settlement:list')";
    private static final String WRITE = "hasAuthority('ipd:inpatient:edit')";

    private final DischargeHandoverService dischargeHandoverService;

    /**
     * 保存交接单：同一入院只保留一张，重复保存即更新。
     */
    @PreAuthorize(WRITE)
    @Operation(summary = "保存出院交接单")
    @PostMapping("/save")
    public Result<DischargeHandoverVO> save(@Valid @RequestBody DischargeHandoverSaveDTO dto) {
        return Result.success("交接单已保存", dischargeHandoverService.save(dto));
    }

    /**
     * 某次住院的交接单（没有返回 null）。
     */
    @PreAuthorize(READ)
    @Operation(summary = "按入院次取出院交接单")
    @GetMapping("/getByAdmission")
    public Result<DischargeHandoverVO> getByAdmission(@RequestParam Long admissionId) {
        return Result.success(dischargeHandoverService.getByAdmission(admissionId));
    }

    /**
     * 交接单分页。
     */
    @PreAuthorize(READ)
    @Operation(summary = "出院交接单分页")
    @PostMapping("/listPage")
    public Result<PageResult<DischargeHandoverVO>> listPage(@Valid @RequestBody DischargeHandoverPageQueryDTO query) {
        var page = dischargeHandoverService.listPage(query);
        return Result.success(PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(),
                page.getRecords()));
    }
}