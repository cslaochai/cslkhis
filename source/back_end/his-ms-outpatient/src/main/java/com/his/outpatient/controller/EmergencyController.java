package com.his.outpatient.controller;

import com.his.outpatient.dto.*;
import com.his.outpatient.service.EmergencyService;
import com.his.outpatient.vo.*;
import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.common.support.EmergencyMewsRules;
import com.his.common.support.EmergencyTriageRules;
import com.his.spi.vo.BedVO;
import com.his.spi.vo.WardVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 急诊管理控制器
 */
@Tag(name = "急诊管理")
@RestController
@RequestMapping("/emergency")
@RequiredArgsConstructor
public class EmergencyController {

    private final EmergencyService emergencyService;

    @Operation(summary = "分页查询急诊记录（出参含候诊时长/超时档位/派单方式）")
    @PostMapping("/list")
    @PreAuthorize("hasAnyAuthority('opd:emergency:list', 'opd:emergencyDoctor:list')")
    public Result<PageResult<BizEmergencyVO>> list(@Valid @RequestBody EmergencyQueryDTO queryDTO) {
        return Result.success(emergencyService.listPage(queryDTO));
    }

    @Operation(summary = "在科看板（候诊/诊治中/留观，全量不分页；分诊台实时墙）")
    @GetMapping("/board")
    @PreAuthorize("hasAuthority('opd:emergency:list')")
    public Result<List<BizEmergencyVO>> board() {
        return Result.success(emergencyService.board());
    }

    @Operation(summary = "待分诊列表（已挂急诊号、未定级；分诊台登记前的入口）")
    @GetMapping("/pendingTriage")
    @PreAuthorize("hasAuthority('opd:emergency:list')")
    public Result<List<EmergencyPendingTriageVO>> pendingTriage() {
        return Result.success(emergencyService.pendingTriage());
    }

    @PreAuthorize("hasAuthority('opd:emergency:add')")
    @Operation(summary = "急诊登记")
    @PostMapping("/register")
    public Result<Void> register(@RequestBody @Valid BizEmergencyUpsertDTO upsertDTO) {
        boolean success = emergencyService.register(upsertDTO);
        return success ? Result.success("登记成功", null) : Result.error("登记失败");
    }

    @PreAuthorize("hasAnyAuthority('opd:emergency:edit','opd:emergencyDoctor:edit')")
    @Operation(summary = "更新急诊状态（接诊/留观/离院/死亡）")
    @PostMapping("/updateStatus")
    public Result<Void> updateStatus(@RequestBody @Valid EmergencyStatusUpsertDTO statusDTO) {
        boolean success = emergencyService.updateStatus(statusDTO);
        return success ? Result.success("更新成功", null) : Result.error("更新失败");
    }

    @PreAuthorize("hasAnyAuthority('opd:emergency:edit','opd:emergencyDoctor:edit')")
    @Operation(summary = "医生站一键设置绿色通道（胸痛中心/卒中中心/创伤中心/无）")
    @PostMapping("/updateGreenChannel")
    public Result<Void> updateGreenChannel(@RequestBody @Valid EmergencyGreenChannelDTO dto) {
        emergencyService.updateGreenChannel(dto);
        return Result.success("绿色通道已更新", null);
    }

    @PreAuthorize("hasAnyAuthority('opd:emergency:edit','opd:emergencyDoctor:edit')")
    @Operation(summary = "急诊转住院（办理入院登记，入院途径=急诊）")
    @PostMapping("/admit")
    public Result<String> admit(@RequestBody @Valid EmergencyAdmitDTO admitDTO) {
        Long admissionId = emergencyService.admit(admitDTO);
        // 雪花ID必须字符串出参，前端 Number 会丢精度
        return Result.success("转住院成功，入院登记已办理", String.valueOf(admissionId));
    }

    @Operation(summary = "病区下拉（转住院/留观选床用，参照数据不猜权限）")
    @GetMapping("/wardSelectList")
    @PreAuthorize("isAuthenticated()")
    public Result<List<WardVO>> wardSelectList() {
        return Result.success(emergencyService.wardSelectList());
    }

    @Operation(summary = "床位下拉（按病区）")
    @GetMapping("/bedSelectList")
    @PreAuthorize("isAuthenticated()")
    public Result<List<BedVO>> bedSelectList(@RequestParam Long wardId,
                                             @RequestParam(required = false) Integer bedStatus) {
        return Result.success(emergencyService.bedSelectList(wardId, bedStatus));
    }

    @Operation(summary = "此刻在岗的值班医生（登记表单选医生用，参照数据不猜权限）")
    @GetMapping("/dutySelectList")
    @PreAuthorize("isAuthenticated()")
    public Result<List<EmergencyDutyVO>> dutySelectList(@RequestParam Long deptId) {
        return Result.success(emergencyService.dutySelectList(deptId));
    }

    @Operation(summary = "急诊统计")
    @GetMapping("/stats")
    @PreAuthorize("hasAuthority('opd:emergency:list')")
    public Result<EmergencyStatsVO> stats() {
        return Result.success(emergencyService.getStats());
    }

    @Operation(summary = "超时候诊升级补跑（定时任务同一入口，返回本次发出的待办条数）")
    @PostMapping("/escalateOverdue")
    @PreAuthorize("hasAuthority('opd:emergency:edit')")
    public Result<Integer> escalateOverdue() {
        return Result.success("升级扫描完成", emergencyService.escalateOverdue());
    }

    @Operation(summary = "留观超时限催办补跑（定时任务同一入口，返回本次发出的待办条数）")
    @PostMapping("/escalateObservation")
    @PreAuthorize("hasAuthority('opd:emergency:edit')")
    public Result<Integer> escalateObservation() {
        return Result.success("留观超时限催办完成", emergencyService.escalateObservation());
    }

    @Operation(summary = "待交班清单（本科室未闭环中「无人指派」+「挂我名下」的行，交班弹框数据源；deptWide=true 取全科）")
    @GetMapping("/handoverPendingList")
    @PreAuthorize("hasAnyAuthority('opd:emergency:list', 'opd:emergencyDoctor:list')")
    public Result<List<EmergencyHandoverPendingVO>> handoverPendingList(
            @RequestParam(required = false) Long deptId,
            @RequestParam(required = false) Boolean deptWide) {
        return Result.success(emergencyService.handoverPendingList(deptId, deptWide));
    }

    @Operation(summary = "交班本次口径（班次交班/班内过户、依据班次、接班人候选、降级原因）")
    @GetMapping("/handoverSubmitContext")
    @PreAuthorize("hasAuthority('opd:emergency:handover')")
    public Result<EmergencyHandoverContextVO> handoverSubmitContext(@RequestParam(required = false) Long deptId) {
        return Result.success(emergencyService.handoverSubmitContext(deptId));
    }

    @Operation(summary = "班次交接对账（近 N 天该有班次交班单而没有的班次）")
    @GetMapping("/handoverMissedList")
    @PreAuthorize("hasAnyAuthority('opd:emergency:list', 'opd:emergency:handoverLedger:list')")
    public Result<List<EmergencyHandoverMissedVO>> handoverMissedList(
            @RequestParam(required = false) Integer days,
            @RequestParam(required = false) Long deptId) {
        return Result.success(emergencyService.handoverMissedList(days, deptId));
    }

    @Operation(summary = "提交交班（逐条点名，漏一条即拒绝；返回交班单ID，雪花按字符串出参）")
    @PostMapping("/handoverSave")
    @PreAuthorize("hasAuthority('opd:emergency:handover')")
    public Result<String> handoverSave(@RequestBody @Valid EmergencyHandoverUpsertDTO submitDTO) {
        return Result.success("交班完成，未闭环清单已清零", String.valueOf(emergencyService.submitHandover(submitDTO)));
    }

    @Operation(summary = "交班台账分页")
    @PostMapping("/handoverListPage")
    @PreAuthorize("hasAnyAuthority('opd:emergency:list', 'opd:emergencyDoctor:list', 'opd:emergency:handoverLedger:list')")
    public Result<PageResult<EmergencyHandoverVO>> handoverListPage(@Valid @RequestBody EmergencyHandoverPageQueryDTO queryDTO) {
        return Result.success(emergencyService.handoverListPage(queryDTO));
    }

    @Operation(summary = "交班单详情（抬头 + 逐条明细凭证）")
    @GetMapping("/handoverGetDetailById")
    @PreAuthorize("hasAnyAuthority('opd:emergency:list', 'opd:emergencyDoctor:list', 'opd:emergency:handoverLedger:list')")
    public Result<EmergencyHandoverDetailVO> handoverGetDetailById(@RequestParam Long id) {
        return Result.success(emergencyService.handoverDetailById(id));
    }

    /**
     * MEWS 实时算分（WS/T 810—2022 五项版：心率/收缩压/呼吸/体温/意识）。
     * 纯规则计算不落库——登记弹框边填边看分，入库存的分一律以登记/复评时服务端重算为准。
     */
    @Operation(summary = "MEWS 实时算分（只算不存，登记/复评时服务端重算）")
    @PostMapping("/mewsScore")
    @PreAuthorize("isAuthenticated()")
    public Result<EmergencyMewsRules.MewsResult> mewsScore(@RequestBody @Valid EmergencyMewsQueryDTO queryDTO) {
        EmergencyMewsRules.MewsResult result = EmergencyMewsRules.score(new EmergencyMewsRules.MewsInput(
                EmergencyTriageRules.parse(queryDTO.getVitalSigns()), queryDTO.getConsciousness()));
        return Result.success(result);
    }

    /**
     * 分诊复评：候诊中的急诊再次评估分级（只升不降），
     * 同步重算区域/应接诊时限/MEWS 并落复评流水；级别上调时通知负责医生。
     */
    @Operation(summary = "分诊复评（只升不降，留病，上调即通知医生）")
    @PostMapping("/reevaluate")
    @PreAuthorize("hasAuthority('opd:emergency:reeval')")
    public Result<Void> reevaluate(@RequestBody @Valid EmergencyReevalDTO reevalDTO) {
        emergencyService.reevaluate(reevalDTO);
        return Result.success("复评成功", null);
    }

    /**
     * 复评流水（按急诊记录，时间正序）
     */
    @Operation(summary = "复评流水（这个人的级别为什么改过，在这里查）")
    @GetMapping("/reevalList")
    @PreAuthorize("hasAnyAuthority('opd:emergency:list', 'opd:emergencyDoctor:list')")
    public Result<List<EmergencyReevalVO>> reevalList(@RequestParam Long emergencyId) {
        return Result.success(emergencyService.reevalList(emergencyId));
    }

    /**
     * 复评到期提醒补跑（定时任务同一入口，返回本次发出的待办条数）。
     * 与 escalateOverdue 的分工：那条催医生接诊，这条催分诊台复评。
     */
    @Operation(summary = "复评到期提醒补跑（发给当班护理，返回待办条数）")
    @PostMapping("/escalateReeval")
    @PreAuthorize("hasAuthority('opd:emergency:reeval')")
    public Result<Integer> escalateReeval() {
        return Result.success("复评提醒扫描完成", emergencyService.escalateReeval());
    }
}
