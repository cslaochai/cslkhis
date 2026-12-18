package com.his.iot.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.common.base.Result;
import com.his.iot.dto.IotBindQueryDTO;
import com.his.iot.dto.IotColdChainRecordQueryDTO;
import com.his.iot.dto.IotDeviceQueryDTO;
import com.his.iot.dto.IotEventPageQueryDTO;
import com.his.iot.dto.IotHistoryQueryDTO;
import com.his.iot.dto.IotLatestQueryDTO;
import com.his.iot.dto.IotWaveformQueryDTO;
import com.his.iot.service.IotDeviceBindService;
import com.his.iot.service.IotDeviceService;
import com.his.iot.service.IotEventService;
import com.his.iot.service.IotTelemetryService;
import com.his.iot.vo.IotColdChainRecordVO;
import com.his.iot.vo.IotColdChainSummaryVO;
import com.his.iot.vo.IotDeviceBindVO;
import com.his.iot.vo.IotDeviceVO;
import com.his.iot.vo.IotEventVO;
import com.his.iot.vo.IotHistoryPointVO;
import com.his.iot.vo.IotLatestVO;
import com.his.iot.vo.IotWaveformVO;
import com.his.spi.service.DeptScopeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * 物联网监控大屏只读数据（全院口径）。
 *
 * <p>为什么不在 {@code /iot/**} 上直接放开科室收口：那组端点是 ICU、CSSD、设备调配等
 * <b>业务页</b>在用的（床号只在本病区内唯一，全院混进来会把别的病区的监护仪对到本床），
 * 一放开就串床。这里给监控大屏开一组只读副本，数据口径固定全院：
 * <ul>
 *   <li>病区患者监护（{@code /board/ward}）：泵跟着患者走，跨科调配过来的泵要在目标病区显示</li>
 *   <li>设备监控 / 资产定位：设备档案与遥测不含科室归属意义，屏上没设备就是空的</li>
 *   <li>设备告警中心：挂的是全院告警，只回本科室等于把手术室、药房的告警全过滤掉</li>
 * </ul>
 *
 * <p>全部 isAuthenticated：大屏挂在走廊，登录账号往往是导诊/分诊的公共账号。
 * 写操作（处置告警、绑定/解绑）不在这里，仍在原控制器按岗位科室收口。
 */
@Tag(name = "物联网监控大屏只读数据")
@RestController
@RequestMapping("/board/iot")
@RequiredArgsConstructor
public class BoardIotController {

    private final IotTelemetryService iotTelemetryService;
    private final IotDeviceService iotDeviceService;
    private final IotDeviceBindService iotDeviceBindService;
    private final IotEventService iotEventService;
    private final DeptScopeService deptScopeService;

    @Operation(summary = "设备最新遥测（全院）")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/telemetry/latestList")
    public Result<List<IotLatestVO>> latestList(@Valid @RequestBody IotLatestQueryDTO query) {
        return Result.success(deptScopeService.withBoardScope(() -> iotTelemetryService.latestList(query)));
    }

    @Operation(summary = "设备历史遥测（全院）")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/telemetry/historyList")
    public Result<List<IotHistoryPointVO>> historyList(@Valid @RequestBody IotHistoryQueryDTO query) {
        return Result.success(deptScopeService.withBoardScope(() -> iotTelemetryService.historyList(query)));
    }

    @Operation(summary = "监护波形窗（全院）")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/telemetry/waveformList")
    public Result<List<IotWaveformVO>> waveformList(@RequestBody(required = false) IotWaveformQueryDTO query) {
        return Result.success(deptScopeService.withBoardScope(() -> iotTelemetryService.waveformList(query)));
    }

    @Operation(summary = "冷链温湿度 GSP 记录（全院）")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/telemetry/coldChainRecords")
    public Result<List<IotColdChainRecordVO>> coldChainRecords(@Valid @RequestBody IotColdChainRecordQueryDTO query) {
        return Result.success(deptScopeService.withBoardScope(() -> iotTelemetryService.coldChainRecords(query)));
    }

    @Operation(summary = "冷链温度汇总（全院）")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/telemetry/coldChainSummary")
    public Result<List<IotColdChainSummaryVO>> coldChainSummary(@RequestParam(defaultValue = "24") Integer hours) {
        return Result.success(deptScopeService.withBoardScope(() -> iotTelemetryService.coldChainSummary(hours)));
    }

    @Operation(summary = "设备清单（全院）")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/device/selectList")
    public Result<List<IotDeviceVO>> deviceSelectList(@Valid @RequestBody IotDeviceQueryDTO query) {
        return Result.success(deptScopeService.withBoardScope(() -> iotDeviceService.selectList(query)));
    }

    @Operation(summary = "在用绑定（全院）")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/bind/listActiveBinds")
    public Result<List<IotDeviceBindVO>> listActiveBinds(@Valid @RequestBody IotBindQueryDTO query) {
        return Result.success(deptScopeService.withBoardScope(() -> iotDeviceBindService.listActiveBinds(query)));
    }

    @Operation(summary = "设备事件分页（全院）")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/event/listPage")
    public Result<IPage<IotEventVO>> eventListPage(@Valid @RequestBody IotEventPageQueryDTO query) {
        return Result.success(deptScopeService.withBoardScope(() -> iotEventService.listPage(query)));
    }

    /**
     * 监护大屏的告警长连接（全院）。断线由页面 10 秒轮询兜底。
     * <p>作用域只在注册时算一次订阅范围，注册完即恢复，不跨线程泄漏。
     */
    @Operation(summary = "设备告警 SSE 实时流（全院）")
    @PreAuthorize("isAuthenticated()")
    @GetMapping(value = "/event/alarm/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter alarmSse(@RequestParam(required = false) Long deptId) {
        return deptScopeService.withBoardScope(() -> iotEventService.subscribeAlarm(deptId));
    }
}
