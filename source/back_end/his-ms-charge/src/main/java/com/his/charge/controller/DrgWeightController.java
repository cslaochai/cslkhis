package com.his.charge.controller;

import com.his.charge.dto.DrgRateUpsertDTO;
import com.his.charge.dto.DrgWeightPageQueryDTO;
import com.his.charge.dto.DrgWeightUpsertDTO;
import com.his.charge.service.DrgWeightService;
import com.his.charge.support.MedpayRoles;
import com.his.charge.vo.DrgCoverageVO;
import com.his.charge.vo.DrgRateVO;
import com.his.charge.vo.DrgWeightVO;
import com.his.common.base.PageResult;
import com.his.common.base.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * DRG 权重与费率维护控制器（biz_drg_group.weight / pay_standard + sys_config drg.rate）。
 *
 * <p>权重与费率由医保局下发，院内由医保办（医保结算员）落地维护。
 * 写接口沿用「权限码 + 医保经办岗」两道闸（同分组模拟），避免超管在角色管理里一勾就能改钱的口径。
 */
@Tag(name = "DRG 权重与费率")
@RestController
@RequestMapping("/report/drg/weight")
@RequiredArgsConstructor
public class DrgWeightController {

    private final DrgWeightService drgWeightService;

    @PreAuthorize("hasAuthority('report:drgWeight:list')")
    @Operation(summary = "DRG 组权重分页（按版本）")
    @PostMapping("/listPage")
    public Result<PageResult<DrgWeightVO>> listPage(@Valid @RequestBody DrgWeightPageQueryDTO dto) {
        return Result.success(drgWeightService.listPage(dto));
    }

    @PreAuthorize("hasAuthority('report:drgWeight:list')")
    @Operation(summary = "当前 DRG 结算费率（元/权重）")
    @GetMapping("/rate")
    public Result<DrgRateVO> rate() {
        return Result.success(drgWeightService.getRate());
    }

    @PreAuthorize("hasAuthority('report:drgWeight:list')")
    @Operation(summary = "DRG 权重覆盖度（当前生效版本，页面页头卡片）")
    @GetMapping("/coverage")
    public Result<DrgCoverageVO> coverage(@RequestParam(required = false) String version) {
        return Result.success(drgWeightService.coverage(version));
    }

    @PreAuthorize("hasAuthority('report:drgWeight:edit') and " + MedpayRoles.SETTLE_ROLE_EXPR)
    @Operation(summary = "维护 DRG 组权重（联动重算支付标准）")
    @PostMapping("/weightUpsert")
    public Result<Void> weightUpsert(@Valid @RequestBody DrgWeightUpsertDTO dto) {
        drgWeightService.updateWeight(dto);
        return Result.success("权重已保存", null);
    }

    @PreAuthorize("hasAuthority('report:drgWeight:edit') and " + MedpayRoles.SETTLE_ROLE_EXPR)
    @Operation(summary = "维护 DRG 结算费率（联动重算全部病组支付标准）")
    @PostMapping("/rateUpsert")
    public Result<Void> rateUpsert(@Valid @RequestBody DrgRateUpsertDTO dto) {
        drgWeightService.updateRate(dto);
        return Result.success("费率已保存", null);
    }
}