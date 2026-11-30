package com.his.platform.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.platform.dto.MaintainCreateDTO;
import com.his.platform.dto.MaintainPageQueryDTO;
import com.his.platform.service.EquipmentService;
import com.his.platform.vo.MaintainVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * 设备维保控制器。登记成功回写档案最近维保日期；录错可删（剩余记录重算）。
 * <p>
 * 维保是设备科的职责，权限码独立成 asset:equipment:maintain，不再借「新增设备」的写码：
 * 借用写码会让所有能建档的人都顺手能登记/删除维保，台账与维保两件事的授权混在一起。
 */
@Tag(name = "设备维保")
@RestController
@RequestMapping("/equipment/maintain")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('asset:equipment:maintain')")
public class EquipmentMaintainController {

    private final EquipmentService equipmentService;

    /**
     * 维保记录分页：按设备与维保日期区间筛选历史保养。
     * 供设备维保台账批量核查保养是否漏做时取数。
     */
    @Operation(summary = "维保记录分页")
    @PostMapping("/listPage")
    public Result<PageResult<MaintainVO>> listPage(@Valid @RequestBody MaintainPageQueryDTO dto) {
        var page = equipmentService.maintainListPage(dto);
        return Result.success(PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(),
                page.getRecords()));
    }

    /**
     * 登记一次设备维保：成功后回写档案「最近维保日期」，下次维保日期据此推算。
     * 用于「设备管理」页维保登记弹框保存。
     */
    @PreAuthorize("hasAuthority('asset:equipment:maintain')")
    @Operation(summary = "维保登记")
    @PostMapping("/create")
    public Result<MaintainVO> create(@Valid @RequestBody MaintainCreateDTO dto) {
        return Result.success("维保登记成功", equipmentService.maintainCreate(dto));
    }

    /**
     * 删除录错的维保记录：按剩余记录重算档案的最近维保日期。
     * 用于「设备管理」设备详情里维保记录行的删除。
     */
    @PreAuthorize("hasAuthority('asset:equipment:maintain')")
    @Operation(summary = "维保记录删除（录错可删，删除后重算档案最近维保日期）")
    @DeleteMapping("/deleteById")
    public Result<Void> deleteById(@RequestParam Long id) {
        equipmentService.maintainDelete(id);
        return Result.success("删除成功", null);
    }
}
