package com.his.inpatient.controller;

import com.his.common.base.Result;
import com.his.inpatient.dto.WardBedUpsertDTO;
import com.his.inpatient.dto.WardRoomUpsertDTO;
import com.his.inpatient.service.WardRoomService;
import com.his.inpatient.vo.WardRoomVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 病区房间与床位维护（病区 → 房间 → 床位）
 */
@Tag(name = "病区房间与床位")
@RestController
@RequestMapping("/patient/bedCenter/room")
@RequiredArgsConstructor
public class WardRoomController {

    private final WardRoomService wardRoomService;

    /**
     * 病区下的房间树（房间 + 房间内床位）。房间维护页的主查询。
     */
    @Operation(summary = "病区房间树")
    @GetMapping("/listByWard")
    @PreAuthorize("hasAuthority('ipd:bedRoom:list')")
    public Result<List<WardRoomVO>> listByWard(@RequestParam Long wardId) {
        return Result.success(wardRoomService.listByWard(wardId));
    }

    /**
     * 房间新增/修改（同一次提交；id 为空走新增）
     */
    @Operation(summary = "房间新增/修改")
    @PostMapping("/upsert")
    @PreAuthorize("hasAuthority('ipd:bedRoom:edit')")
    public Result<String> upsertRoom(@RequestBody @Valid WardRoomUpsertDTO dto) {
        return Result.success("房间已保存", String.valueOf(wardRoomService.upsertRoom(dto)));
    }

    /**
     * 删除房间（房间下还有床位时不允许）
     */
    @Operation(summary = "删除房间")
    @DeleteMapping("/deleteById")
    @PreAuthorize("hasAuthority('ipd:bedRoom:edit')")
    public Result<Void> deleteRoom(@RequestParam Long id) {
        wardRoomService.deleteRoom(id);
        return Result.success("房间已删除", null);
    }

    /**
     * 床位新增/修改；床号留空时按「房间号-床序」自动生成
     */
    @Operation(summary = "床位新增/修改")
    @PostMapping("/bed/upsert")
    @PreAuthorize("hasAuthority('ipd:bedRoom:edit')")
    public Result<String> upsertBed(@RequestBody @Valid WardBedUpsertDTO dto) {
        return Result.success("床位已保存", String.valueOf(wardRoomService.upsertBed(dto)));
    }

    /**
     * 删除床位（占用中的不允许）
     */
    @Operation(summary = "删除床位")
    @DeleteMapping("/bed/deleteById")
    @PreAuthorize("hasAuthority('ipd:bedRoom:edit')")
    public Result<Void> deleteBed(@RequestParam Long bedId) {
        wardRoomService.deleteBed(bedId);
        return Result.success("床位已删除", null);
    }
}
