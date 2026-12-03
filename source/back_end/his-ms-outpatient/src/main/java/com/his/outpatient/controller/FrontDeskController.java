package com.his.outpatient.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.outpatient.dto.FrontDeskLoanPageQueryDTO;
import com.his.outpatient.dto.FrontDeskLoanReturnDTO;
import com.his.outpatient.dto.FrontDeskLoanUpsertDTO;
import com.his.outpatient.dto.FrontDeskLocationPageQueryDTO;
import com.his.outpatient.dto.FrontDeskLocationUpsertDTO;
import com.his.outpatient.dto.FrontDeskServiceCloseDTO;
import com.his.outpatient.dto.FrontDeskServicePageQueryDTO;
import com.his.outpatient.dto.FrontDeskServiceUpsertDTO;
import com.his.outpatient.service.FrontDeskService;
import com.his.outpatient.vo.ClinicStopNoticeVO;
import com.his.outpatient.vo.FrontDeskLoanVO;
import com.his.outpatient.vo.FrontDeskLocationVO;
import com.his.outpatient.vo.FrontDeskOverviewVO;
import com.his.outpatient.vo.FrontDeskServiceRecordVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 导诊服务台：便民物品借还 + 综合服务登记（失物/盖章/报告/陪诊）。
 *
 * <p>只服务一楼导诊台（role7）。挂号、收费、医保、检查预约不在此控制器，避免把财务动作混进导诊。</p>
 */
@Tag(name = "导诊服务台")
@RestController
@RequestMapping("/frontdesk")
@RequiredArgsConstructor
public class FrontDeskController {

    private final FrontDeskService frontDeskService;

    /** 顶部概览 */
    @Operation(summary = "导诊服务台概览")
    @PreAuthorize("hasAuthority('frontdesk:desk:view')")
    @GetMapping("/overview")
    public Result<FrontDeskOverviewVO> overview() {
        return Result.success(frontDeskService.overview());
    }

    /** 便民借还分页 */
    @Operation(summary = "便民借还分页")
    @PreAuthorize("hasAuthority('frontdesk:desk:view')")
    @PostMapping("/loan/page")
    public Result<PageResult<FrontDeskLoanVO>> loanPage(@Valid @RequestBody FrontDeskLoanPageQueryDTO dto) {
        return Result.success(frontDeskService.pageLoan(dto));
    }

    /** 借出登记 */
    @Operation(summary = "借出登记")
    @PreAuthorize("hasAuthority('frontdesk:loan:add')")
    @PostMapping("/loan/borrow")
    public Result<String> borrow(@Valid @RequestBody FrontDeskLoanUpsertDTO dto) {
        return Result.success("借出登记成功", frontDeskService.borrow(dto));
    }

    /** 归还核销 */
    @Operation(summary = "归还核销")
    @PreAuthorize("hasAuthority('frontdesk:loan:edit')")
    @PostMapping("/loan/return")
    public Result<Void> returnLoan(@Valid @RequestBody FrontDeskLoanReturnDTO dto) {
        frontDeskService.returnLoan(dto);
        return Result.success("归还成功", null);
    }

    /** 服务登记分页 */
    @Operation(summary = "服务登记分页")
    @PreAuthorize("hasAuthority('frontdesk:desk:view')")
    @PostMapping("/service/page")
    public Result<PageResult<FrontDeskServiceRecordVO>> servicePage(@Valid @RequestBody FrontDeskServicePageQueryDTO dto) {
        return Result.success(frontDeskService.pageService(dto));
    }

    /** 新增服务登记 */
    @Operation(summary = "新增服务登记")
    @PreAuthorize("hasAuthority('frontdesk:service:add')")
    @PostMapping("/service/register")
    public Result<String> register(@Valid @RequestBody FrontDeskServiceUpsertDTO dto) {
        return Result.success("登记成功", frontDeskService.registerService(dto));
    }

    /** 办结 */
    @Operation(summary = "服务登记办结")
    @PreAuthorize("hasAuthority('frontdesk:service:edit')")
    @PostMapping("/service/close")
    public Result<Void> close(@Valid @RequestBody FrontDeskServiceCloseDTO dto) {
        frontDeskService.closeService(dto);
        return Result.success("办结成功", null);
    }

    /** 今日停诊公告（只读） */
    @Operation(summary = "今日停诊公告")
    @PreAuthorize("hasAuthority('frontdesk:desk:view')")
    @GetMapping("/clinicNotice")
    public Result<List<ClinicStopNoticeVO>> clinicNotice() {
        return Result.success(frontDeskService.todayStopNotices());
    }

    /** 院内位置指引分页 */
    @Operation(summary = "院内位置指引分页")
    @PreAuthorize("hasAuthority('frontdesk:desk:view')")
    @PostMapping("/location/page")
    public Result<PageResult<FrontDeskLocationVO>> locationPage(@Valid @RequestBody FrontDeskLocationPageQueryDTO dto) {
        return Result.success(frontDeskService.pageLocation(dto));
    }

    /** 新增/修改位置指引 */
    @Operation(summary = "位置指引维护")
    @PreAuthorize("hasAuthority('frontdesk:location:edit')")
    @PostMapping("/location/upsert")
    public Result<String> locationUpsert(@Valid @RequestBody FrontDeskLocationUpsertDTO dto) {
        return Result.success("保存成功", frontDeskService.saveLocation(dto));
    }
}


