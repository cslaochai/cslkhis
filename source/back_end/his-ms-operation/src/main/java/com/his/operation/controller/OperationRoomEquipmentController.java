package com.his.operation.controller;

import com.his.common.base.Result;
import com.his.operation.dto.OperationRoomEquipmentSaveDTO;
import com.his.operation.service.OperationRoomEquipmentService;
import com.his.operation.vo.OperationRoomEquipmentVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 手术间装备清单端点（WS/T 835 配置档位）。
 */
@Tag(name = "手术间装备清单")
@RestController
@RequestMapping("/patient/inpatient/operationRoomEquipment")
@RequiredArgsConstructor
public class OperationRoomEquipmentController {

    private final OperationRoomEquipmentService operationRoomEquipmentService;

    @PreAuthorize("hasAnyAuthority('ipd:surgery:list', 'ipd:surgery:roomEquipment', 'ipd:anesthesia:list')")
    @Operation(summary = "按手术间列出装备清单")
    @GetMapping("/listByRoom")
    public Result<List<OperationRoomEquipmentVO>> listByRoom(@RequestParam Long roomId) {
        return Result.success(operationRoomEquipmentService.listByRoom(roomId));
    }

    // 清单归口手术室（护士）与设备科（设备与供应室管理员）维护；系统管理员、医师、麻醉医师不持此码
    @PreAuthorize("hasAuthority('ipd:surgery:roomEquipment')")
    @Operation(summary = "整份替换手术间装备清单")
    @PostMapping("/saveBatch")
    public Result<Integer> saveBatch(@RequestBody @Valid OperationRoomEquipmentSaveDTO dto) {
        return Result.success("装备清单已保存", operationRoomEquipmentService.saveBatch(dto));
    }
}
