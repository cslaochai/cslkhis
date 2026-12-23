package com.his.operation.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.common.base.Result;
import com.his.operation.dto.QcRulePageQueryDTO;
import com.his.operation.dto.QcRuleStatusUpsertDTO;
import com.his.operation.dto.QcRuleTermPageQueryDTO;
import com.his.operation.dto.QcRuleTermUpsertDTO;
import com.his.operation.dto.QcRuleUpsertDTO;
import com.his.operation.service.QcRuleService;
import com.his.operation.vo.QcRuleDetailVO;
import com.his.operation.vo.QcRuleListVO;
import com.his.operation.vo.QcRuleTermVO;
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
 * 临床规则维护端点（术式性别/适应证/年龄等业务规则的后台配置）。
 *
 * <p>归口医务科：规则改完即时生效（{@code QcRuleCatalog} 直读库不缓存），
 * 因此写接口一律单独收 {@code ipd:qcRule:edit}，只读巡检（病案质控员）拿 list 码即可看。
 */
@Tag(name = "临床规则维护")
@RestController
@RequestMapping("/operation/qcRule")
@RequiredArgsConstructor
public class QcRuleController {

    private final QcRuleService qcRuleService;

    @PreAuthorize("hasAnyAuthority('ipd:qcRule:list', 'ipd:qcRule:edit')")
    @Operation(summary = "规则分页（编码/名称关键词 + 分类 + 状态）")
    @PostMapping("/listPage")
    public Result<IPage<QcRuleListVO>> listPage(@RequestBody @Valid QcRulePageQueryDTO query) {
        return Result.success(qcRuleService.listPage(query));
    }

    @PreAuthorize("hasAnyAuthority('ipd:qcRule:list', 'ipd:qcRule:edit')")
    @Operation(summary = "规则详情（主档 + 全部词表）")
    @GetMapping("/getDetailById")
    public Result<QcRuleDetailVO> getDetailById(@RequestParam Long id) {
        return Result.success(qcRuleService.getDetailById(id));
    }

    @PreAuthorize("hasAuthority('ipd:qcRule:edit')")
    @Operation(summary = "规则新增/修改（编码不可改）")
    @PostMapping("/upsert")
    public Result<Long> upsert(@RequestBody @Valid QcRuleUpsertDTO dto) {
        return Result.success(qcRuleService.upsert(dto));
    }

    @PreAuthorize("hasAuthority('ipd:qcRule:edit')")
    @Operation(summary = "规则启停（规则不物理删除，只停用）")
    @PostMapping("/updateStatus")
    public Result<Void> updateStatus(@RequestBody @Valid QcRuleStatusUpsertDTO dto) {
        qcRuleService.updateStatus(dto);
        return Result.success();
    }

    @PreAuthorize("hasAnyAuthority('ipd:qcRule:list', 'ipd:qcRule:edit')")
    @Operation(summary = "规则词表分页（按规则编码）")
    @PostMapping("/termListPage")
    public Result<IPage<QcRuleTermVO>> termListPage(@RequestBody @Valid QcRuleTermPageQueryDTO query) {
        return Result.success(qcRuleService.termListPage(query));
    }

    @PreAuthorize("hasAuthority('ipd:qcRule:edit')")
    @Operation(summary = "词表新增/修改（同规则下词 + 关系右值唯一）")
    @PostMapping("/termUpsert")
    public Result<Long> termUpsert(@RequestBody @Valid QcRuleTermUpsertDTO dto) {
        return Result.success(qcRuleService.termUpsert(dto));
    }

    @PreAuthorize("hasAuthority('ipd:qcRule:edit')")
    @Operation(summary = "词表删除（逻辑删）")
    @PostMapping("/termDeleteById")
    public Result<Void> termDeleteById(@RequestParam Long id) {
        qcRuleService.termDeleteById(id);
        return Result.success();
    }
}