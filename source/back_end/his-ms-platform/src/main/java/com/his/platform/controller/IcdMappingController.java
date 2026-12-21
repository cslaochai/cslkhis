package com.his.platform.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.common.base.Result;
import com.his.platform.dto.IcdLedgerPageQueryDTO;
import com.his.platform.dto.IcdMappingImportDTO;
import com.his.platform.dto.IcdMappingPageQueryDTO;
import com.his.platform.dto.IcdMappingPendingPageQueryDTO;
import com.his.platform.dto.IcdMappingUpsertDTO;
import com.his.platform.service.IcdStdMappingService;
import com.his.platform.vo.IcdCoverageVO;
import com.his.platform.vo.IcdLedgerVO;
import com.his.platform.vo.IcdMappingImportVO;
import com.his.platform.vo.IcdMappingListVO;
import com.his.platform.vo.IcdMappingPendingVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * ICD 医保贯标对照控制器：编码字典页「医保对照」页签的查询与维护入口。
 *
 * <p>权限沿用编码字典的同一组码（system:icd:list/add/delete）：对照维护与码表维护是同一岗位
 * （病案编码员）的同一件事，拆出独立权限码只会让角色配置多一处漏配。
 */
@Tag(name = "ICD医保贯标对照")
@RestController
@RequestMapping("/system/icdMapping")
@RequiredArgsConstructor
public class IcdMappingController {

    private final IcdStdMappingService icdStdMappingService;

    /**
     * 对照分页查询（编码字典页「医保对照」页签）。
     */
    @PreAuthorize("hasAuthority('system:icd:list')")
    @Operation(summary = "ICD 医保对照分页（编码字典页）")
    @GetMapping("/listPage")
    public Result<IPage<IcdMappingListVO>> listPage(@Valid IcdMappingPageQueryDTO query) {
        return Result.success(icdStdMappingService.listPage(query));
    }

    /**
     * 待维护清单：首页真实在用、但还没维护对照的码（按使用次数倒排）。
     */
    @PreAuthorize("hasAuthority('system:icd:list')")
    @Operation(summary = "待维护医保对照清单（按首页使用频次）")
    @GetMapping("/pendingPage")
    public Result<IPage<IcdMappingPendingVO>> pendingPage(@Valid IcdMappingPendingPageQueryDTO query) {
        return Result.success(icdStdMappingService.pendingPage(query));
    }

    /**
     * 码表全量台账：逐条列出码表里的码并挂对照，未维护的行没有 mappingId。
     *
     * <p>「待维护」只回答今天先做哪几条，本接口回答整张码表还差多少条。
     */
    @PreAuthorize("hasAuthority('system:icd:list')")
    @Operation(summary = "码表全量对照台账（按码表逐条，含未维护）")
    @GetMapping("/listLedger")
    public Result<IPage<IcdLedgerVO>> listLedger(@Valid IcdLedgerPageQueryDTO query) {
        return Result.success(icdStdMappingService.ledgerPage(query));
    }

    /**
     * 诊断与手术两张码表的对照覆盖率。
     */
    @PreAuthorize("hasAuthority('system:icd:list')")
    @Operation(summary = "码表对照覆盖率（已维护/未维护）")
    @GetMapping("/coverage")
    public Result<List<IcdCoverageVO>> coverage() {
        return Result.success(icdStdMappingService.coverage());
    }

    /**
     * 新增或修改一条对照：一对一可自动换码，一对多须编码员选定，无对应码只做标记。
     */
    @PreAuthorize("hasAuthority('system:icd:add')")
    @Operation(summary = "新增/修改医保对照（新增和修改同一接口、同一个 :add 权限码）")
    @PostMapping("/upsert")
    public Result<String> upsert(@RequestBody @Valid IcdMappingUpsertDTO dto) {
        Long id = icdStdMappingService.upsert(dto);
        return Result.success("已保存", id == null ? null : String.valueOf(id));
    }

    /**
     * 批量导入对照（文本 CSV：每行「临床码,医保码[,关系]」）。
     *
     * <p>6 万条码表靠逐条录不进，医保局下发的对照表本身就是批量数据；
     * 不在码表里的临床码整行不进，只在返回里点名，交给编码员回头核对。
     */
    @PreAuthorize("hasAuthority('system:icd:add')")
    @Operation(summary = "批量导入医保对照（CSV 文本）")
    @PostMapping("/importCsv")
    public Result<IcdMappingImportVO> importCsv(@RequestBody @Valid IcdMappingImportDTO dto) {
        IcdMappingImportVO vo = icdStdMappingService.importMapping(dto);
        return Result.success("导入完成：新增 " + vo.getInserted() + " 条，更新 " + vo.getUpdated() + " 条", vo);
    }

    /**
     * 删除一条对照（物理删，唯一键不含 del_flag）。
     */
    @PreAuthorize("hasAuthority('system:icd:delete')")
    @Operation(summary = "删除医保对照（物理删）")
    @DeleteMapping("/deleteById")
    public Result<Void> deleteById(@RequestParam Long id) {
        icdStdMappingService.deleteById(id);
        return Result.success("已删除", null);
    }
}
