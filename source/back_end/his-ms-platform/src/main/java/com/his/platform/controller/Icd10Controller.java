package com.his.platform.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.common.base.Result;
import com.his.platform.dto.Icd10PageQueryDTO;
import com.his.platform.dto.Icd10PredictDTO;
import com.his.platform.dto.Icd10UpsertDTO;
import com.his.platform.service.Icd10Service;
import com.his.platform.vo.Icd10ListVO;
import com.his.platform.vo.Icd10PredictVO;
import com.his.platform.vo.SysIcd10SelectListVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * ICD-10 诊断编码控制器：编码下拉候选、诊断文本编码预测与编码字典页维护入口。
 */
@Tag(name = "ICD-10编码管理")
@RestController
@RequestMapping("/system/icd10")
@RequiredArgsConstructor
public class Icd10Controller {

    private final Icd10Service icd10Service;

    /**
     * 按关键词取 ICD-10 编码候选，按与关键词的相关性排序，返回条数由入参上限控制。
     * 用于门诊医生站与住院病历工作台填写诊断时的编码搜索下拉。
     */
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "ICD-10下拉候选（按相关性排序，keyword/limit 可选）")
    @GetMapping("/selectList")
    public Result<List<SysIcd10SelectListVO>> selectList(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "50") int limit) {
        return Result.success(icd10Service.selectOptions(keyword, limit));
    }

    /**
     * 由主诉/现病史/专科检查/已填诊断文本预测候选编码，走院内规则匹配不调模型。
     * 用于医生站病历填写时的「编码预测」与「AI 诊断建议」取候选。
     */
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "智能预测ICD-10编码（规则版，不调用模型）")
    @PostMapping("/predict")
    public Result<List<Icd10PredictVO>> predict(@Valid @RequestBody Icd10PredictDTO predictDTO) {
        return Result.success(icd10Service.predict(predictDTO));
    }

    /**
     * 编码字典页「诊断」页签的分页查询（含停用行，可按编码口径过滤）。
     */
    @PreAuthorize("hasAuthority('system:icd:list')")
    @Operation(summary = "ICD-10 编码分页（编码字典页）")
    @GetMapping("/listPage")
    public Result<IPage<Icd10ListVO>> listPage(@Valid Icd10PageQueryDTO query) {
        return Result.success(icd10Service.listPage(query));
    }

    /**
     * 新增或修改一条诊断码：门诊/急诊/住院诊断下拉取的就是这张表，新增即时可选。
     * 新增与修改共用本接口、同一个 :add 权限码。
     */
    @PreAuthorize("hasAuthority('system:icd:add')")
    @Operation(summary = "新增/修改诊断码（新增和修改同一接口、同一个 :add 权限码）")
    @PostMapping("/upsert")
    public Result<String> upsert(@RequestBody @Valid Icd10UpsertDTO dto) {
        Long id = icd10Service.upsert(dto);
        return Result.success("已保存", id == null ? null : String.valueOf(id));
    }

    /**
     * 删除一条诊断码（逻辑删）。诊断历史行存的是名称快照，不受影响。
     */
    @PreAuthorize("hasAuthority('system:icd:delete')")
    @Operation(summary = "删除诊断码（逻辑删，历史诊断按名称快照渲染）")
    @DeleteMapping("/deleteById")
    public Result<Void> deleteById(@RequestParam Long id) {
        icd10Service.deleteById(id);
        return Result.success("已删除", null);
    }
}
