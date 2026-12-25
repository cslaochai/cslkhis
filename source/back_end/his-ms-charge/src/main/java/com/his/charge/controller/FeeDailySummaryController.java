package com.his.charge.controller;

import com.his.charge.dto.FeeDailySummaryRebuildDTO;
import com.his.charge.service.FeeDailySummaryService;
import com.his.common.base.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 费用日汇总维护接口。
 */
@Tag(name = "费用日汇总")
@RestController
@RequestMapping("/feeDailySummary")
@RequiredArgsConstructor
public class FeeDailySummaryController {

    private final FeeDailySummaryService feeDailySummaryService;

    @PreAuthorize("hasAuthority('finance:settlement:edit')")
    @Operation(summary = "按日期重算费用日汇总")
    @PostMapping("/rebuildDay")
    public Result<Integer> rebuildDay(@Valid @RequestBody FeeDailySummaryRebuildDTO dto) {
        int rows = feeDailySummaryService.rebuildDay(dto.getStatDate());
        return Result.success("重算完成", rows);
    }
}
