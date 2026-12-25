package com.his.medicaltech.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.medicaltech.dto.OperationCatalogPageQueryDTO;
import com.his.medicaltech.dto.OperationCatalogUpsertDTO;
import com.his.medicaltech.service.OperationCatalogService;
import com.his.medicaltech.vo.OperationCatalogVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 手术分级管理目录控制器：术式级别的维护与选择入口。
 *
 * <p>维护归口医务科（{@code org:operationCatalog:edit}），病案质控只读（{@code org:operationCatalog:list}）。
 * 目录是三、四级手术「逐项授权」的授予对象来源，也是手术申请单级别的唯一口径。
 */
@Tag(name = "手术分级管理目录")
@RestController
@RequestMapping("/system/operationCatalog")
@RequiredArgsConstructor
public class OperationCatalogController {

    private final OperationCatalogService operationCatalogService;

    /**
     * 目录分页：按编码、名称、级别、科室、限制类技术、状态筛选。
     */
    @Operation(summary = "分页查询手术分级目录")
    @PreAuthorize("hasAuthority('org:operationCatalog:list')")
    @PostMapping("/listPage")
    public Result<PageResult<OperationCatalogVO>> listPage(@Valid @RequestBody OperationCatalogPageQueryDTO query) {
        return Result.success(operationCatalogService.listPage(query));
    }

    /**
     * 目录选择列表：技术授权「术式明细」多选下拉用（按授权类别、级别上限、科室收口）。
     */
    @Operation(summary = "目录选择列表（授权明细多选）")
    @PreAuthorize("hasAuthority('org:techAuth:list')")
    @GetMapping("/selectList")
    public Result<List<OperationCatalogVO>> selectList(@RequestParam(required = false) Integer authCategory,
                                                       @RequestParam(required = false) Integer maxLevel,
                                                       @RequestParam(required = false) Long deptId,
                                                       @RequestParam(required = false) Boolean includeStopped) {
        return Result.success(operationCatalogService.selectList(authCategory, maxLevel, deptId, includeStopped));
    }

    /**
     * 目录详情。
     */
    @Operation(summary = "手术分级目录详情")
    @PreAuthorize("hasAuthority('org:operationCatalog:list')")
    @GetMapping("/getById")
    public Result<OperationCatalogVO> getById(@RequestParam Long id) {
        return Result.success(operationCatalogService.getById(id));
    }

    /**
     * 新增或修改目录条目（术式编码是授权明细与申请单的对齐键，建后不许改）。
     */
    @Operation(summary = "新增或修改目录条目")
    @PreAuthorize("hasAuthority('org:operationCatalog:edit')")
    @PostMapping("/upsert")
    public Result<Void> upsert(@Valid @RequestBody OperationCatalogUpsertDTO dto) {
        operationCatalogService.upsert(dto);
        return Result.success(dto.getId() == null ? "已新增" : "已保存", null);
    }

    /**
     * 启用/停用目录条目（停用后不许开单、不再纳入新授权）。
     */
    @Operation(summary = "启用/停用目录条目")
    @PreAuthorize("hasAuthority('org:operationCatalog:edit')")
    @PostMapping("/changeStatus")
    public Result<Void> changeStatus(@RequestParam Long id, @RequestParam Integer status) {
        operationCatalogService.changeStatus(id, status);
        return Result.success(status != null && status == 1 ? "已启用" : "已停用", null);
    }
}
