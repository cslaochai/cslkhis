package com.his.inpatient.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.inpatient.dto.InpatientLeaveDTO;
import com.his.inpatient.service.InpatientLeaveService;
import com.his.inpatient.vo.InpatientLeaveVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 住院患者请假离院备案（住院业务单据，菜单 320 / 路径 /inpatient-leave）。
 */
@Tag(name = "住院患者请假离院")
@RestController
@RequestMapping("/patient/inpatient/leave")
@RequiredArgsConstructor
public class InpatientLeaveController {

    private final InpatientLeaveService inpatientLeaveService;

    /**
     * 请假台账分页：可按患者、状态与病区过滤。
     * 用于患者请假离院页的台账查询卡。
     */
    @PreAuthorize("hasAuthority('ipd:leave:list')")
    @Operation(summary = "请假台账分页")
    @PostMapping("/listPage")
    public Result<PageResult<InpatientLeaveVO.Row>> listPage(@Valid @RequestBody InpatientLeaveDTO.PageQuery dto) {
        return Result.success(inpatientLeaveService.listPage(dto));
    }

    /**
     * 单张请假单详情：含审批签名证据摘要与当前可用动作标记。
     * 用于详情弹框、编辑弹框回显，以及打印前的取数。
     */
    @PreAuthorize("hasAuthority('ipd:leave:list')")
    @Operation(summary = "请假单详情（电话已脱敏，含签名证据摘要与动作可用性）")
    @GetMapping("/getById")
    public Result<InpatientLeaveVO.Detail> getById(@RequestParam Long id) {
        return Result.success(inpatientLeaveService.getDetailById(id));
    }

    /**
     * 开单底稿：按住院记录带出患者快照与待审批请假单张数，快照由服务端重查、不采信前端传入的姓名科室。
     * 用于新建请假申请时填充表单抬头。
     */
    @PreAuthorize("hasAuthority('ipd:leave:list')")
    @Operation(summary = "开单底稿（按住院带出患者快照与待审批请假单张数）")
    @GetMapping("/base")
    public Result<InpatientLeaveVO.Base> base(@RequestParam Long admissionId) {
        return Result.success(inpatientLeaveService.base(admissionId));
    }

    /**
     * 在院患者候选及待审批请假单张数，支持关键字过滤与条数上限。
     * 用于患者请假离院页顶部的在院患者横幅。
     */
    @PreAuthorize("hasAuthority('ipd:leave:list')")
    @Operation(summary = "在院患者候选（横幅数据源，含待审批请假单张数）")
    @GetMapping("/inpatients")
    public Result<List<InpatientLeaveVO.Inpatient>> inpatients(@RequestParam(required = false) String keyword,
                                                               @RequestParam(required = false) Integer limit) {
        return Result.success(inpatientLeaveService.inpatients(keyword, limit));
    }

    /**
     * 请假业务统计：待审批、已批准、已拒绝、已取消。
     * 用于请假离院页顶部统计卡。
     */
    @PreAuthorize("hasAuthority('ipd:leave:list')")
    @Operation(summary = "统计卡（待审批/已批准/已拒绝/已取消）")
    @GetMapping("/stats")
    public Result<InpatientLeaveVO.Stats> stats() {
        return Result.success(inpatientLeaveService.stats());
    }

    /**
     * 填写或修改请假申请单并返回请假单ID文本；仅待审批状态的单可改。
     * 用于登记页的新增与编辑弹框提交。
     */
    @PreAuthorize("hasAuthority('ipd:leave:add')")
    @Operation(summary = "填写/修改申请单（仅待审批可改；一般项目服务端重查快照）")
    @PostMapping("/upsert")
    public Result<String> upsert(@Valid @RequestBody InpatientLeaveDTO.Upsert dto) {
        // 雪花 ID 19 位，裸 Long 出 JSON number 会在前端丢精度，统一字符串出参
        return Result.success("请假单已保存", String.valueOf(inpatientLeaveService.upsert(dto)));
    }

    /**
     * 审批请假申请：批准时以当前登录医师电子签名锁定并落医师意见，拒绝时必须填理由。
     * 用于待审批单的审批弹框。
     */
    @PreAuthorize("hasAuthority('ipd:leave:edit')")
    @Operation(summary = "审批（allow=true 批准并由当前登录医师电子签名锁定；allow=false 拒绝必填理由）")
    @PostMapping("/approve")
    public Result<Void> approve(@Valid @RequestBody InpatientLeaveDTO.Approve dto, HttpServletRequest request) {
        dto.setClientIp(request.getRemoteAddr());
        inpatientLeaveService.approve(dto, dto.getPin());
        return Result.success("已审批", null);
    }

    /**
     * 作废请假单：仅待审批与已批准可取消。
     * 用于台账行上的取消确认。
     */
    @PreAuthorize("hasAuthority('ipd:leave:edit')")
    @Operation(summary = "取消（仅待审批/已批准）")
    @PostMapping("/cancel")
    public Result<Void> cancel(@Valid @RequestBody InpatientLeaveDTO.Cancel dto) {
        inpatientLeaveService.cancel(dto);
        return Result.success("已取消", null);
    }

    /**
     * 登记离院：已批准 → 已离院，护士站/当班登记实际离院时间。
     */
    @PreAuthorize("hasAuthority('ipd:leave:add')")
    @Operation(summary = "登记离院（已批准→已离院）")
    @PostMapping("/checkOut")
    public Result<Void> checkOut(@Valid @RequestBody InpatientLeaveDTO.CheckOut dto) {
        inpatientLeaveService.checkOut(dto);
        return Result.success("已登记离院", null);
    }

    /**
     * 登记回院：已离院 → 已返回，回院销假闭环。
     */
    @PreAuthorize("hasAuthority('ipd:leave:add')")
    @Operation(summary = "登记回院（已离院→已返回）")
    @PostMapping("/checkIn")
    public Result<Void> checkIn(@Valid @RequestBody InpatientLeaveDTO.CheckIn dto) {
        inpatientLeaveService.checkIn(dto);
        return Result.success("已登记回院", null);
    }

    /**
     * 备案单打印留痕：打印一次计数一次，仅已批准的单可打。
     * 用于详情弹框出纸前登记打印次数。
     */
    @PreAuthorize("hasAuthority('ipd:leave:print')")
    @Operation(summary = "备案单打印计数（已批准可打印，打印一次计数一次）")
    @PostMapping("/print")
    public Result<Void> print(@Valid @RequestBody InpatientLeaveDTO.Print dto) {
        inpatientLeaveService.print(dto);
        return Result.success("已记录打印", null);
    }
}
