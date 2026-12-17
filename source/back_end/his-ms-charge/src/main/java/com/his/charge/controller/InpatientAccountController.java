package com.his.charge.controller;

import com.his.charge.dto.InpatientSettlementUpsertDTO;
import com.his.charge.service.InpatientAccountService;
import com.his.charge.vo.*;
import com.his.common.base.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * 住院账务（日清单 / 出院结算 / 欠费提示）。
 */
@Tag(name = "住院账务（日清单 / 结算）")
@RestController
@RequestMapping("/charge/inpatient/account")
@RequiredArgsConstructor
public class InpatientAccountController {

    /**
     * 账务查看：三个入口任一即可读
     *   - charge:arrearsControl:list  欠费管控页
     *   - ipd:inpatient:list         入出院管理（医生/护士站）
     *   - ipd:settlement:list        住院结算页（财务岗）—— 住院结算员只挂本页菜单即可，不再借欠费管控的码
     */
    private static final String VIEW = "hasAnyAuthority('charge:arrearsControl:list', 'ipd:inpatient:list', 'ipd:settlement:list')";

    /**
     * 办理出院结算（自费与医保同一入口，由入参 settleMode 分流）：同上，住院结算页用 ipd:settlement:edit。
     */
    private static final String DO_SETTLE = "hasAnyAuthority('ipd:settlement:edit', 'ipd:inpatient:edit')";

    private final InpatientAccountService inpatientAccountService;

    /**
     * 按天汇总住院日清单，事实来源是 L1 记账行的当日净额。
     * 用于住院结算工作区向患者展示逐日费用明细。
     */
    @PreAuthorize(VIEW)
    @Operation(summary = "住院日清单（按天汇总；事实来源是 L1 记账行净额）")
    @GetMapping("/dailyBill")
    public Result<DailyBillVO> dailyBill(@RequestParam Long admissionId,
                                         @RequestParam(required = false) String beginDate,
                                         @RequestParam(required = false) String endDate) {
        return Result.success(inpatientAccountService.dailyBill(admissionId, beginDate, endDate));
    }

    /**
     * 出院结算试算：算出 L2 账单应缴与欠费金额，不落库。
     * 用于住院结算工作区点击正式结算前的金额预览。settleMode 区分自费与医保口径。
     */
    @PreAuthorize(VIEW)
    @Operation(summary = "出院结算试算（L2 账单应缴 / 结算后欠费）")
    @GetMapping("/settlement/preview")
    public Result<InpatientSettlementPreviewVO> preview(@RequestParam Long admissionId,
                                                        @RequestParam Integer settleMode) {
        return Result.success(inpatientAccountService.preview(admissionId, settleMode));
    }

    /**
     * 办理出院结算：出 L2 账单，应缴部分由收费台/床旁结算直接收款；未收齐时账单停留在未付清。
     * 用于住院结算工作区确认结算，自费与医保同一入口由入参分流。
     */
    @PreAuthorize(DO_SETTLE)
    @Operation(summary = "办理出院结算（出 L2 账单；未收齐时账单留在未付清）")
    @PostMapping("/settlement/settle")
    public Result<InpatientSettlementVO> settle(@Valid @RequestBody InpatientSettlementUpsertDTO dto) {
        return Result.success("住院结算已完成", inpatientAccountService.settle(dto));
    }

    /**
     * 取该次住院当前有效的出院结算账单，未结算时返回空。
     * 用于住院结算工作区回显已完成的结算结果。
     */
    @PreAuthorize(VIEW)
    @Operation(summary = "当前有效的出院结算账单（未结算返回 null）")
    @GetMapping("/settlement/detail")
    public Result<InpatientSettlementVO> settlementDetail(@RequestParam Long admissionId) {
        return Result.success(inpatientAccountService.settlementDetail(admissionId));
    }

    /**
     * 住院账务概览：已发生费用与是否欠费；欠费只提示不阻断业务。
     * 用于住院结算工作区与入出院管理页顶部的账务状态卡。
     */
    @PreAuthorize(VIEW)
    @Operation(summary = "住院账务概览（已发生费用 / 是否欠费；欠费只提示不阻断）")
    @GetMapping("/summary")
    public Result<InpatientAccountSummaryVO> summary(@RequestParam Long admissionId) {
        return Result.success(inpatientAccountService.summary(admissionId));
    }
}
