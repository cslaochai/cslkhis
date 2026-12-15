package com.his.platform.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.common.base.Result;
import com.his.platform.dto.Icd9cm3PageQueryDTO;
import com.his.platform.dto.Icd9cm3UpsertDTO;
import com.his.platform.service.Icd9cm3Service;
import com.his.platform.vo.Icd9cm3ListVO;
import com.his.platform.vo.SysIcd9cm3SelectListVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 手术操作编码控制器：ICD-9-CM-3 术式候选下拉 + 编码字典页维护入口。
 */
@Tag(name = "手术操作编码")
@RestController
@RequestMapping("/system/icd9cm3")
@RequiredArgsConstructor
public class Icd9cm3Controller {

    private final Icd9cm3Service icd9cm3Service;

    /**
     * 按编码或名称片段取术式候选，前缀命中优先，返回条数由入参上限控制。
     * 用于手术申请填写拟施手术、住院医嘱选「手术」类项目时的项目下拉。
     */
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "ICD-9-CM-3 术式下拉候选（keyword/limit 可选）")
    @GetMapping("/selectList")
    public Result<List<SysIcd9cm3SelectListVO>> selectList(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "50") int limit) {
        return Result.success(icd9cm3Service.selectOptions(keyword, limit));
    }

    /**
     * 编码字典页「手术操作」页签的分页查询（含停用行，可按编码口径过滤）。
     */
    @PreAuthorize("hasAuthority('system:icd:list')")
    @Operation(summary = "ICD-9-CM-3 编码分页（编码字典页）")
    @GetMapping("/listPage")
    public Result<IPage<Icd9cm3ListVO>> listPage(@Valid Icd9cm3PageQueryDTO query) {
        return Result.success(icd9cm3Service.listPage(query));
    }

    /**
     * 新增或修改一条术式码：手术申请单的术式下拉取的就是这张表，新增即时可选。
     * 新增与修改共用本接口、同一个 :add 权限码。
     */
    @PreAuthorize("hasAuthority('system:icd:add')")
    @Operation(summary = "新增/修改术式码（新增和修改同一接口、同一个 :add 权限码）")
    @PostMapping("/upsert")
    public Result<String> upsert(@RequestBody @Valid Icd9cm3UpsertDTO dto) {
        Long id = icd9cm3Service.upsert(dto);
        return Result.success("已保存", id == null ? null : String.valueOf(id));
    }

    /**
     * 删除一条术式码（物理删，本表唯一键不含 del_flag）。
     * 手术申请单里存的是名称快照，不受影响；已经引用该术式的申请单不会被改。
     */
    @PreAuthorize("hasAuthority('system:icd:delete')")
    @Operation(summary = "删除术式码（物理删，历史单据按名称快照渲染）")
    @DeleteMapping("/deleteById")
    public Result<Void> deleteById(@RequestParam Long id) {
        icd9cm3Service.deleteById(id);
        return Result.success("已删除", null);
    }
}
