package com.his.inpatient.controller;

import com.his.common.base.Result;
import com.his.inpatient.dto.BedMapQueryDTO;
import com.his.inpatient.service.InpatientService;
import com.his.inpatient.vo.BedMapVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 病区墙屏只读数据（顶栏「监控大屏 → 病区患者监护」、走廊电视 /board/ward）
 *
 * <p>为什么不复用 {@code /patient/inpatient/bedMap}：那个端点服务护士站与床位调配，
 * 按登录岗位科室收口（医生登录只回自己科室）；墙屏是全院态势，
 * 医生站在走廊电视前看不到急诊、ICU 的床，这块屏就是空的。
 * 这里开一个纯读端点，登录即可读全院床位，写操作仍在原控制器按原权限收口。
 */
@Tag(name = "病区墙屏只读数据")
@RestController
@RequestMapping("/board/ward")
@RequiredArgsConstructor
public class BoardWardController {

    private final InpatientService inpatientService;

    @Operation(summary = "病区床位图（全院口径，可按科室/病区过滤）")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/bedMap")
    public Result<BedMapVO> bedMap(@Valid BedMapQueryDTO query) {
        return Result.success(inpatientService.boardBedMap(query));
    }
}
