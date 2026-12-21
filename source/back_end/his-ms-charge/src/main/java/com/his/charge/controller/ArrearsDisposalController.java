package com.his.charge.controller;

import com.his.charge.dto.ArrearsDisposalDiscardDTO;
import com.his.charge.dto.ArrearsDisposalPageQueryDTO;
import com.his.charge.dto.ArrearsDisposalUpsertDTO;
import com.his.charge.service.ArrearsDisposalService;
import com.his.charge.vo.ArrearsDisposalVO;
import com.his.common.base.PageResult;
import com.his.common.base.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * 欠费处置控制器：申请（挂账/救助基金/院内减免）→ 审批（统一待办）→ 核销落账。
 *
 * <p>审批动作不在本页：申请提交即进「统一待办」，医务科、财务科在那里签；
 * 本页只负责发起、看台账、核销已批过的单。
 */
@Tag(name = "住院欠费处置")
@RestController
@RequestMapping("/charge/inpatient/arrears/disposal")
@RequiredArgsConstructor
public class ArrearsDisposalController {

    private final ArrearsDisposalService arrearsDisposalService;

    /**
     * 处置申请台账分页（按申请时间倒序）。
     * 供欠费管控页「处置申请」页签与收费处查询历史处置结果。
     */
    @PreAuthorize("hasAuthority('charge:arrearsControl:list')")
    @Operation(summary = "处置申请台账（分页）")
    @PostMapping("/listPage")
    public Result<PageResult<ArrearsDisposalVO>> listPage(@Valid @RequestBody ArrearsDisposalPageQueryDTO q) {
        return Result.success(arrearsDisposalService.listPage(q));
    }

    /**
     * 处置申请详情（只读）。
     * 统一待办「单据」与台账行点开共用：审批人在这里看单，不跳业务路由。
     */
    @PreAuthorize("hasAnyAuthority('charge:arrearsControl:list','workflow:biz:read')")
    @Operation(summary = "处置申请详情")
    @GetMapping("/getDetailById")
    public Result<ArrearsDisposalVO> getDetailById(@RequestParam Long id) {
        return Result.success(arrearsDisposalService.getDetailById(id));
    }

    /**
     * 发起处置申请：落单即为「1-待审批」，同时提交医务科 → 财务科审批。
     */
    @PreAuthorize("hasAuthority('charge:arrearsDisposal:add')")
    @Operation(summary = "发起欠费处置申请")
    @PostMapping("/upsert")
    public Result<ArrearsDisposalVO> upsert(@Valid @RequestBody ArrearsDisposalUpsertDTO dto) {
        return Result.success("处置申请已提交审批", arrearsDisposalService.create(dto));
    }

    /**
     * 核销落账：审批通过后由财务科执行，这一行的金额从此从欠费口径扣减。
     */
    @PreAuthorize("hasAuthority('charge:arrearsDisposal:writeoff')")
    @Operation(summary = "核销落账")
    @PostMapping("/writeOff")
    public Result<Boolean> writeOff(@RequestParam Long id) {
        return Result.success("已核销落账", arrearsDisposalService.writeOff(id));
    }

    /**
     * 作废处置申请（待审批 / 待核销可作废），同时终止在跑的审批实例。
     */
    @PreAuthorize("hasAuthority('charge:arrearsDisposal:add')")
    @Operation(summary = "作废处置申请")
    @PostMapping("/discard")
    public Result<Boolean> discard(@Valid @RequestBody ArrearsDisposalDiscardDTO dto) {
        return Result.success("已作废", arrearsDisposalService.discard(dto.getId(), dto.getReason()));
    }
}
