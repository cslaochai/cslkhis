package com.his.outpatient.controller;

import com.his.common.base.Result;
import com.his.common.base.PageResult;
import com.his.outpatient.dto.EmergencyQueryDTO;
import com.his.outpatient.dto.QueueQueryDTO;
import com.his.outpatient.service.EmergencyService;
import com.his.outpatient.service.QueueService;
import com.his.outpatient.vo.BizEmergencyVO;
import com.his.outpatient.vo.BizQueueListVO;
import com.his.outpatient.vo.EmergencyStatsVO;
import com.his.outpatient.vo.QueueStatsVO;
import com.his.spi.service.DeptScopeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * 墙屏只读数据（门诊候诊屏 / 急诊大屏）
 *
 * <p>为什么不复用 /queue、/emergency 两个业务端点：那两个控制器的权限按「谁能操作这个业务」收，
 * 例如叫号要求 opd:appointments:list、急诊要求 opd:emergency:list。墙屏挂在走廊，登录账号往往是
 * 导诊/分诊的公共账号，没有这些按钮权限；给它们补按钮码等于顺手放开叫号、接诊等写接口。
 * 这里只开四个纯读端点，登录即可读，写操作仍留在原控制器里按原权限收口。
 *
 * <p><b>数据口径是全院</b>：墙屏看的是全院态势。业务端点按岗位科室收口（医生登录只回本科室），
 * 直接复用会让急诊屏只剩本科室那几条、门急诊候诊屏只剩本院区，屏等于空的。
 * 四个端点统一套 {@link DeptScopeService#withBoardScope}，只放开读；写接口仍在原控制器按科室收口。
 *
 * <p>返回结构与业务端点完全一致（同一个 service 方法），前端只换 URL，不改字段。
 */
@Tag(name = "墙屏只读数据")
@RestController
@RequestMapping("/board")
@RequiredArgsConstructor
public class BoardScreenController {

    private final QueueService queueService;
    private final EmergencyService emergencyService;
    private final DeptScopeService deptScopeService;

    @Operation(summary = "门诊候诊屏统计条（全院，可按科室过滤）")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/opd/stats")
    public Result<QueueStatsVO> opdStats(@Valid QueueQueryDTO queryDTO) {
        return Result.success(deptScopeService.withBoardScope(() -> queueService.stats(queryDTO)));
    }

    @Operation(summary = "门诊候诊屏队列（按科室、日期）")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/opd/list")
    public Result<PageResult<BizQueueListVO>> opdList(@Valid QueueQueryDTO queryDTO) {
        return Result.success(deptScopeService.withBoardScope(() -> queueService.listPage(queryDTO)));
    }

    @Operation(summary = "急诊大屏统计条（全院）")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/emergency/stats")
    public Result<EmergencyStatsVO> emergencyStats() {
        return Result.success(deptScopeService.withBoardScope(emergencyService::getStats));
    }

    @Operation(summary = "急诊大屏患者列表（按急诊状态，全院）")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/emergency/list")
    public Result<PageResult<BizEmergencyVO>> emergencyList(@Valid @RequestBody EmergencyQueryDTO queryDTO) {
        return Result.success(deptScopeService.withBoardScope(() -> emergencyService.listPage(queryDTO)));
    }
}
