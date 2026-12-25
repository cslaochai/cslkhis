package com.his.pharmacy.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.common.base.Result;
import com.his.pharmacy.dto.CssdDemandIssueDTO;
import com.his.pharmacy.dto.CssdDemandPageQueryDTO;
import com.his.pharmacy.dto.CssdDemandPrepDTO;
import com.his.pharmacy.service.CssdDemandService;
import com.his.pharmacy.vo.CssdDemandVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 器械包需求单控制器（按台次带出的备包任务）。
 *
 * <p>权限按岗位分三段：供应室流转岗（{@code asset:cssd:edit}）配包与发放；
 * 手术间护士（{@code asset:cssd:apply}）签收；{@code asset:cssd:list} 是消毒供应台账的读码，
 * 手术间与供应室都能进列表，数据范围在 service 按科室二次收口。
 */
@Tag(name = "器械包需求单")
@RestController
@RequestMapping("/cssd/demand")
@RequiredArgsConstructor
public class CssdDemandController {

    private final CssdDemandService cssdDemandService;

    @PreAuthorize("hasAnyAuthority('asset:cssd:list','asset:cssd:apply')")
    @Operation(summary = "需求单分页（供应室待配包/已发放）")
    @PostMapping("/listPage")
    public Result<IPage<CssdDemandVO>> listPage(@Valid @RequestBody CssdDemandPageQueryDTO query) {
        return Result.success(cssdDemandService.listPage(query));
    }

    @PreAuthorize("hasAnyAuthority('asset:cssd:list','asset:cssd:apply')")
    @Operation(summary = "某台手术的器械包清单")
    @GetMapping("/listByApply")
    public Result<List<CssdDemandVO>> listByApply(@RequestParam Long applyId) {
        return Result.success(cssdDemandService.listByApply(applyId));
    }

    @PreAuthorize("hasAnyAuthority('asset:cssd:list','asset:cssd:apply')")
    @Operation(summary = "需求单详情")
    @GetMapping("/getDetailById")
    public Result<CssdDemandVO> getDetailById(@RequestParam Long id) {
        return Result.success(cssdDemandService.getDetailById(id));
    }

    @PreAuthorize("hasAuthority('asset:cssd:edit')")
    @Operation(summary = "配包（生成器械包实例并绑到这台手术）")
    @PostMapping("/prep")
    public Result<CssdDemandVO> prep(@Valid @RequestBody CssdDemandPrepDTO dto) {
        return Result.success("已配包，等待发放", cssdDemandService.prep(dto));
    }

    @PreAuthorize("hasAuthority('asset:cssd:edit')")
    @Operation(summary = "发放至手术间")
    @PostMapping("/issue")
    public Result<CssdDemandVO> issue(@Valid @RequestBody CssdDemandIssueDTO dto) {
        return Result.success("已发放", cssdDemandService.issue(dto));
    }

    @PreAuthorize("hasAuthority('asset:cssd:apply')")
    @Operation(summary = "手术间签收")
    @PostMapping("/sign")
    public Result<CssdDemandVO> sign(@RequestParam Long id) {
        return Result.success("已签收", cssdDemandService.sign(id));
    }
}

