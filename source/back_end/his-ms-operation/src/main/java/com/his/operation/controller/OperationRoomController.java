package com.his.operation.controller;

import com.his.common.base.Result;
import com.his.operation.dto.OperationRoomUpsertDTO;
import com.his.operation.service.OperationRoomService;
import com.his.operation.vo.OperationRoomVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 手术间主数据端点
 */
@Tag(name = "手术间主数据")
@RestController
@RequestMapping("/patient/inpatient/operationRoom")
@RequiredArgsConstructor
public class OperationRoomController {

    private final OperationRoomService operationRoomService;

    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "全部手术间（含停用；手术间管理表格用）")
    // 顶栏「监控大屏」里的医用气体监测对所有登录岗位开放，覆盖范围要读停用房间（停用不等于拆掉），
    // 所以这里从「手术/麻醉两条权限」收到登录即可。手术间名称属主数据，不含患者信息；
    // 写操作在下面各自方法上仍按原权限。
    @GetMapping("/listAll")
    public Result<List<OperationRoomVO>> listAll() {
        return Result.success(operationRoomService.listAll());
    }

    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "启用中的手术间（排台下拉候选，通用参照数据不配权限码）")
    @GetMapping("/selectList")
    public Result<List<OperationRoomVO>> selectList() {
        return Result.success(operationRoomService.selectEnabled());
    }

    @PreAuthorize("hasAuthority('ipd:surgery:roomMaintain')")
    @Operation(summary = "新增/修改手术间（编码与名称全局唯一）")
    @PostMapping("/upsert")
    public Result<String> upsert(@RequestBody @Valid OperationRoomUpsertDTO dto) {
        return Result.success("手术间已保存", operationRoomService.upsert(dto));
    }

    // 主数据维护归口手术室/设备科（681 号），不再是「手术申请」的 ipd:surgery:add/delete
    @PreAuthorize("hasAuthority('ipd:surgery:roomMaintain')")
    @Operation(summary = "删除手术间（物理删；历史申请单是文本快照不受影响）")
    @DeleteMapping("/deleteById")
    public Result<Void> deleteById(@RequestParam Long roomId) {
        operationRoomService.deleteById(roomId);
        return Result.success("手术间已删除", null);
    }
}
