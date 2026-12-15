package com.his.inpatient.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.common.base.Result;
import com.his.inpatient.dto.BedTeamQueryDTO;
import com.his.inpatient.dto.MedGroupPageQueryDTO;
import com.his.inpatient.dto.MedGroupUpsertDTO;
import com.his.inpatient.dto.NurseBedUpsertDTO;
import com.his.inpatient.service.BedTeamService;
import com.his.inpatient.vo.BedTeamDefaultVO;
import com.his.inpatient.vo.BedTeamRowVO;
import com.his.inpatient.vo.MedGroupVO;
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

import java.util.List;

/**
 * 病区医护包床配置（床位 → 医疗组 / 责任护士）
 */
@Tag(name = "病区医护包床配置")
@RestController
@RequestMapping("/patient/bedCenter/team")
@RequiredArgsConstructor
public class BedTeamController {

    private final BedTeamService bedTeamService;

    /**
     * 医疗组分页。用于配置页「医疗组」页签的查询卡与表格。
     */
    @Operation(summary = "医疗组分页")
    @GetMapping("/group/listPage")
    @PreAuthorize("hasAuthority('ipd:bedTeam:list')")
    public Result<IPage<MedGroupVO>> groupListPage(@Valid MedGroupPageQueryDTO query) {
        return Result.success(bedTeamService.groupPage(query));
    }

    /**
     * 医疗组详情（含包干床位ID）。用于编辑弹框回显。
     */
    @Operation(summary = "医疗组详情")
    @GetMapping("/group/getDetailById")
    @PreAuthorize("hasAuthority('ipd:bedTeam:list')")
    public Result<MedGroupVO> groupDetail(@RequestParam Long id) {
        return Result.success(bedTeamService.groupDetail(id));
    }

    /**
     * 新增/修改医疗组，并整体替换包干床位。
     */
    @Operation(summary = "新增/修改医疗组")
    @PostMapping("/group/upsert")
    @PreAuthorize("hasAuthority('ipd:bedTeam:edit')")
    public Result<String> groupUpsert(@RequestBody @Valid MedGroupUpsertDTO dto) {
        return Result.success("医疗组已保存", String.valueOf(bedTeamService.upsertGroup(dto)));
    }

    /**
     * 删除医疗组（连带清掉包床关系）。
     */
    @Operation(summary = "删除医疗组")
    @DeleteMapping("/group/deleteById")
    @PreAuthorize("hasAuthority('ipd:bedTeam:edit')")
    public Result<Void> groupDelete(@RequestParam Long id) {
        bedTeamService.deleteGroup(id);
        return Result.<Void>success("医疗组已删除", null);
    }

    /**
     * 某张床的默认医护（医疗组主诊 + 责任护士）。
     * 入院弹框选完床自动带出入院医生用，只要求登录：入院办理者不一定有包床维护权限。
     */
    @Operation(summary = "床位默认医护")
    @GetMapping("/default")
    @PreAuthorize("isAuthenticated()")
    public Result<BedTeamDefaultVO> defaultTeam(@RequestParam Long bedId) {
        return Result.success(bedTeamService.resolveDefaultTeam(bedId));
    }

    /**
     * 病区包床对照：每行一张床，带医疗组与三套责任护士。
     */
    @Operation(summary = "病区包床对照")
    @GetMapping("/rows")
    @PreAuthorize("hasAuthority('ipd:bedTeam:list')")
    public Result<List<BedTeamRowVO>> rows(@Valid BedTeamQueryDTO query) {
        return Result.success(bedTeamService.teamRows(query));
    }

    /**
     * 给若干床位指定责任护士（同一班次）。
     */
    @Operation(summary = "指定责任护士")
    @PostMapping("/nurse/upsert")
    @PreAuthorize("hasAuthority('ipd:bedTeam:edit')")
    public Result<Void> nurseUpsert(@RequestBody @Valid NurseBedUpsertDTO dto) {
        bedTeamService.upsertNurseBed(dto);
        return Result.<Void>success("责任护士已保存", null);
    }

    /**
     * 解除某张床某个班次的责任护士。
     */
    @Operation(summary = "解除责任护士")
    @DeleteMapping("/nurse/delete")
    @PreAuthorize("hasAuthority('ipd:bedTeam:edit')")
    public Result<Void> nurseDelete(@RequestParam Long wardId, @RequestParam Long bedId,
                                    @RequestParam Integer shift) {
        bedTeamService.clearNurseBed(wardId, bedId, shift);
        return Result.<Void>success("已解除", null);
    }
}