package com.his.platform.controller;

import com.his.common.base.Result;
import com.his.platform.dto.BoardAuthSaveDTO;
import com.his.platform.service.BoardAuthService;
import com.his.platform.vo.BoardAuthMatrixVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 大屏授权（系统管理 → 大屏授权）
 */
@RestController
@RequestMapping("/system/board-auth")
@RequiredArgsConstructor
public class BoardAuthController {

    private final BoardAuthService boardAuthService;

    @GetMapping("/matrix")
    @PreAuthorize("hasAuthority('system:boardauth:list')")
    public Result<BoardAuthMatrixVO> matrix() {
        return Result.success(boardAuthService.matrix());
    }

    @PostMapping("/save")
    @PreAuthorize("hasAuthority('system:boardauth:save')")
    public Result<Void> save(@RequestBody @Valid BoardAuthSaveDTO saveDTO) {
        boardAuthService.save(saveDTO);
        return Result.success("保存成功", null);
    }
}
