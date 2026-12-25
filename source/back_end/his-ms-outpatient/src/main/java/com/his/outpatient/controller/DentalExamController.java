package com.his.outpatient.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.outpatient.dto.DentalExamPageQueryDTO;
import com.his.outpatient.dto.DentalExamUpsertDTO;
import com.his.outpatient.service.DentalExamService;
import com.his.outpatient.vo.DentalExamDetailVO;
import com.his.outpatient.vo.DentalExamListVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 口腔牙位图：口腔科专科记录单的接口入口。
 *
 * <p>菜单与三个权限码都带 {@code module_code='dental'}，只有开通该模块的科室（口腔科）能看到与调到；
 * 别的科室医师即使被授了码，也因科室未开通而被菜单侧过滤。
 */
@Tag(name = "口腔牙位图")
@RestController
@RequestMapping("/dental")
@RequiredArgsConstructor
public class DentalExamController {

    private final DentalExamService dentalExamService;

    @PreAuthorize("hasAuthority('opd:dental:list')")
    @Operation(summary = "牙位检查单分页查询")
    @PostMapping("/listPage")
    public Result<PageResult<DentalExamListVO>> listPage(@Valid @RequestBody DentalExamPageQueryDTO pageQueryDTO) {
        return Result.success(dentalExamService.listPage(pageQueryDTO));
    }

    @PreAuthorize("hasAuthority('opd:dental:list')")
    @Operation(summary = "牙位检查单详情（含牙位明细）")
    @GetMapping("/getDetailById")
    public Result<DentalExamDetailVO> getDetailById(@RequestParam Long id) {
        return Result.success(dentalExamService.getDetailById(id));
    }

    @PreAuthorize("hasAuthority('opd:dental:edit')")
    @Operation(summary = "新增或修改牙位检查单")
    @PostMapping("/upsert")
    public Result<String> upsert(@Valid @RequestBody DentalExamUpsertDTO upsertDTO) {
        // 主键出参走字符串：19 位雪花直接回数字，JS 侧会丢掉末几位
        return Result.success(String.valueOf(dentalExamService.upsert(upsertDTO)));
    }

    @PreAuthorize("hasAuthority('opd:dental:delete')")
    @Operation(summary = "删除牙位检查单")
    @DeleteMapping("/deleteById")
    public Result<Void> deleteById(@RequestParam Long id) {
        dentalExamService.deleteById(id);
        return Result.success();
    }
}
