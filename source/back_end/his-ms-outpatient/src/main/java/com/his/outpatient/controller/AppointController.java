package com.his.outpatient.controller;

import com.his.outpatient.dto.*;
import com.his.outpatient.dto.AppointCancelDTO;
import com.his.spi.dto.AppointQueryDTO;
import com.his.spi.dto.AppointUpsertDTO;
import com.his.spi.dto.RevisitFeePreviewDTO;
import com.his.outpatient.service.AppointService;
import com.his.outpatient.service.TriageAddNumberService;
import com.his.spi.dto.AppointAddNumberDTO;
import com.his.outpatient.vo.AppointStatusCountVO;
import com.his.spi.vo.BizAppointInfoListVO;
import com.his.spi.vo.DeptSuggestVO;
import com.his.spi.vo.TriageSymptomBriefVO;
import com.his.spi.vo.RevisitFeePreviewVO;
import com.his.spi.vo.RevisitRecordSelectVO;
import com.his.common.base.PageResult;
import com.his.common.base.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 挂号管理控制器
 */
@Tag(name = "挂号管理")
@RestController
@RequestMapping("/appoint")
@RequiredArgsConstructor
@PreAuthorize("hasAnyAuthority('opd:appointments:list', 'opd:doctorWorkstation:list', 'opd:todayVisits:list')")
public class AppointController {

    private final AppointService appointService;
    private final TriageAddNumberService triageAddNumberService;

    @Operation(summary = "分页查询挂号记录")
    @GetMapping("/listPage")
    public Result<PageResult<BizAppointInfoListVO>> listPage(@Valid AppointQueryDTO queryDTO) {
        PageResult<BizAppointInfoListVO> result = appointService.listPage(queryDTO);
        return Result.success(result);
    }

    @Operation(summary = "挂号状态统计：六格状态卡")
    @GetMapping("/statusCount")
    public Result<AppointStatusCountVO> statusCount(@Valid AppointQueryDTO queryDTO) {
        return Result.success(appointService.statusCount(queryDTO));
    }

    @Operation(summary = "预约看板：一次取整段区间的全部挂号")
    @PostMapping("/boardList")
    public Result<List<BizAppointInfoListVO>> boardList(@Valid @RequestBody AppointBoardQueryDTO queryDTO) {
        return Result.success(appointService.boardList(queryDTO));
    }

    @PreAuthorize("hasAuthority('opd:appointments:add')")
    @Operation(summary = "患者挂号或编辑挂号")
    @PostMapping("/appointUpsert")
    public Result<BizAppointInfoListVO> appointUpsert(@Valid @RequestBody AppointUpsertDTO upsertDTO) {
        return Result.success(upsertDTO.getId() == null ? "挂号成功" : "修改成功", appointService.appointUpsert(upsertDTO));
    }

    /**
     * 医生站建复诊号
     */
    @PreAuthorize("hasAuthority('opd:doctorWorkstation:add')")
    @Operation(summary = "医生站建复诊号（当日回诊 / 医嘱复诊预约）")
    @PostMapping("/revisitUpsert")
    public Result<BizAppointInfoListVO> revisitUpsert(@Valid @RequestBody AppointUpsertDTO upsertDTO) {
        return Result.success("复诊号已创建", appointService.revisitUpsert(upsertDTO));
    }

    /**
     * 复诊费用预估
     */
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "复诊费用预估：提交挂号前问一次这张号收多少钱")
    @PostMapping("/revisitFeePreview")
    public Result<RevisitFeePreviewVO> revisitFeePreview(@RequestBody @Valid RevisitFeePreviewDTO previewDTO) {
        return Result.success(appointService.revisitFeePreviewScoped(previewDTO));
    }

    /**
     * 复诊「原病历」候选列表（窗口/医生站共用）。
     */
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "复诊原病历候选列表（按就诊日倒序）")
    @GetMapping("/revisitRecordSelectList")
    public Result<List<RevisitRecordSelectVO>> revisitRecordSelectList(@RequestParam Long patientId) {
        return Result.success(appointService.revisitRecordSelectListScoped(patientId));
    }

    /**
     * 分诊加号：分诊台在医生同意后给当日班次追加 1 个号源并建挂号单。
     * <p>
     * 与 /appointUpsert 分开是为了权限与口径隔离：分诊护士不该有挂号写权限
     * （opd:appointments:add），只给 opd:triage:addNumber；且只允许当日班次，
     * 避免借加号绕开预约池。费用仍由患者到挂号收费窗口缴，分诊台不收款。
     */
    @PreAuthorize("hasAuthority('opd:triage:addNumber')")
    @Operation(summary = "分诊加号（当日班次 +1 号源并建挂号单，不收款）")
    @PostMapping("/addNumberUpsert")
    public Result<BizAppointInfoListVO> addNumberUpsert(@Valid @RequestBody AppointAddNumberDTO addNumberDTO) {
        return Result.success("加号成功，请患者到收费窗口缴费",
                triageAddNumberService.addNumber(addNumberDTO));
    }

    /**
     * 就诊科室指引：窗口人员录患者主诉 → 规则表给建议科室（急症置顶）。
     * <p>
     * 只给建议，不建单、不锁科室：真实窗口的定位是「核对 + 指引」，判断哪个科由患者自述或导诊台给，
     * 采纳与否记在挂号单 dept_pick_source 上。规则匹配纯内存计算，不依赖模型服务。
     */
    @PreAuthorize("hasAuthority('opd:appointments:add')")
    @Operation(summary = "就诊科室指引：按主诉给建议科室（规则匹配，急症置顶）")
    @PostMapping("/deptSuggest")
    public Result<List<DeptSuggestVO>> deptSuggest(@RequestBody @Valid DeptSuggestDTO deptSuggestDTO) {
        return Result.success(appointService.suggestDept(deptSuggestDTO.getDescription()));
    }

    /**
     * 常见症状快捷标签：窗口打字慢，高频主诉一点就填（急症词不在此列）。
     */
    @PreAuthorize("hasAuthority('opd:appointments:add')")
    @Operation(summary = "常见症状快捷标签")
    @GetMapping("/triageHotSymptoms")
    public Result<List<TriageSymptomBriefVO>> triageHotSymptoms() {
        return Result.success(appointService.triageHotSymptoms());
    }

    @PreAuthorize("hasAuthority('opd:appointments:delete')")
    @Operation(summary = "退号")
    @PostMapping("/cancelRegist")
    public Result<Void> cancelRegist(@RequestBody @Valid AppointCancelDTO appointCancelDTO) {
        appointService.cancelRegist(appointCancelDTO);
        return Result.success();
    }

    @Operation(summary = "获取挂号详情")
    @GetMapping("/getDetail")
    public Result<BizAppointInfoListVO> getDetail(@Valid AppointQueryDTO appointQueryDTO) {
        return Result.success(appointService.getDetail(appointQueryDTO));
    }

    @PreAuthorize("hasAuthority('opd:appointments:edit')")
    @Operation(summary = "更新挂号状态")
    @PostMapping("/updateStatus")
    public Result<Void> updateStatus(@Valid @RequestBody AppointStatusUpsertDTO appointStatusDTO) {
        boolean success = appointService.updateStatus(appointStatusDTO.getRegistId(), appointStatusDTO.getStatus());
        return success ? Result.success() : Result.error("更新状态失败");
    }

}
