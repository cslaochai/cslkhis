package com.his.platform.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.platform.dto.MaintainIdsDTO;
import com.his.platform.dto.MaintainOrderAssignDTO;
import com.his.platform.dto.MaintainOrderFinishDTO;
import com.his.platform.dto.MaintainOrderPageQueryDTO;
import com.his.platform.dto.MaintainPlanGenerateDTO;
import com.his.platform.dto.MaintainPlanPageQueryDTO;
import com.his.platform.service.EquipmentMaintainPlanService;
import com.his.platform.vo.MaintainOrderVO;
import com.his.platform.vo.MaintainPlanGenerateVO;
import com.his.platform.vo.MaintainPlanVO;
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
 * 设备维保计划与派工单控制器（设备科 PM：计划 → 派工 → 完工）。
 * <p>权限码按动作拆开：看计划、生成计划、派工、完工、作废各一枚，
 * 设备科能排计划派工，班组只能看与完工。
 */
@Tag(name = "设备维保计划与派工")
@RestController
@RequestMapping("/equipment/maintain")
@RequiredArgsConstructor
public class EquipmentMaintainPlanController {

    private final EquipmentMaintainPlanService maintainPlanService;

    @PreAuthorize("hasAuthority('asset:equipment:plan:list')")
    @Operation(summary = "维保计划分页")
    @PostMapping("/plan/listPage")
    public Result<PageResult<MaintainPlanVO>> planListPage(@Valid @RequestBody MaintainPlanPageQueryDTO dto) {
        var page = maintainPlanService.planListPage(dto);
        return Result.success(PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(),
                page.getRecords()));
    }

    @PreAuthorize("hasAuthority('asset:equipment:plan:generate')")
    @Operation(summary = "生成年度维保计划")
    @PostMapping("/plan/generate")
    public Result<MaintainPlanGenerateVO> generate(@Valid @RequestBody MaintainPlanGenerateDTO dto) {
        return Result.success("计划生成完成", maintainPlanService.generate(dto));
    }

    @PreAuthorize("hasAuthority('asset:equipment:plan:generate')")
    @Operation(summary = "取消维保计划")
    @PostMapping("/plan/cancel")
    public Result<Void> cancel(@Valid @RequestBody MaintainIdsDTO dto) {
        maintainPlanService.cancelPlans(dto);
        return Result.success("已取消", null);
    }

    @PreAuthorize("hasAuthority('asset:equipment:plan:list')")
    @Operation(summary = "派工单分页")
    @PostMapping("/order/listPage")
    public Result<PageResult<MaintainOrderVO>> orderListPage(@Valid @RequestBody MaintainOrderPageQueryDTO dto) {
        var page = maintainPlanService.orderListPage(dto);
        return Result.success(PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(),
                page.getRecords()));
    }

    @PreAuthorize("hasAuthority('asset:equipment:order:assign')")
    @Operation(summary = "派工（计划转派工单）")
    @PostMapping("/order/assign")
    public Result<Integer> assign(@Valid @RequestBody MaintainOrderAssignDTO dto) {
        return Result.success("已派工", maintainPlanService.assign(dto));
    }

    @PreAuthorize("hasAuthority('asset:equipment:order:finish')")
    @Operation(summary = "完工登记")
    @PostMapping("/order/finish")
    public Result<MaintainOrderVO> finish(@Valid @RequestBody MaintainOrderFinishDTO dto) {
        return Result.success("完工登记成功", maintainPlanService.finish(dto));
    }

    @PreAuthorize("hasAuthority('asset:equipment:order:void')")
    @Operation(summary = "作废派工单")
    @PostMapping("/order/void")
    public Result<Void> voidOrder(@Valid @RequestBody MaintainIdsDTO dto) {
        maintainPlanService.voidOrders(dto);
        return Result.success("已作废", null);
    }
}
