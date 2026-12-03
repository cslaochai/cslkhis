package com.his.iot.controller;

import com.his.common.base.Result;
import com.his.iot.dto.IotBagTaskCompleteDTO;
import com.his.iot.service.IotBagTaskService;
import com.his.iot.vo.IotBagTaskCompleteVO;
import com.his.iot.vo.IotBagTaskVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 换瓶待办：护士站按床位看「哪台泵空了」，到床旁换上新袋后调 complete。
 * <p>
 * 权限与设备事件一致（只要求登录 + 服务内做科室数据范围），按钮码未铺底前不另造权限码；
 * 换瓶动作本身要落到具体患者，数据范围校验在服务层按设备绑定科室执行。
 */
@Tag(name = "换瓶待办")
@RestController
@RequestMapping("/iot/bagTask")
@RequiredArgsConstructor
public class IotBagTaskController {

    private final IotBagTaskService bagTaskService;

    @Operation(summary = "待换瓶清单（listPending）")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/list")
    public Result<List<IotBagTaskVO>> listPending(@RequestParam(required = false) Long deptId) {
        return Result.success(bagTaskService.listPending(deptId));
    }

    @Operation(summary = "执行换瓶（complete）：销警并下发恢复输注指令")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/complete")
    public Result<IotBagTaskCompleteVO> complete(@Valid @RequestBody IotBagTaskCompleteDTO dto) {
        return Result.success(bagTaskService.complete(dto));
    }
}
