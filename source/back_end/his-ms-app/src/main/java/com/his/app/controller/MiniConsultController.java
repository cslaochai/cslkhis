package com.his.app.controller;

import com.his.app.dto.MiniConsultAskDTO;
import com.his.app.service.MiniConsultService;
import com.his.app.vo.MiniConsultAnswerVO;
import com.his.common.base.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 患者端智能问答（走工作流 PATIENT_CONSULT）。
 */
@Tag(name = "患者端-智能问答")
@RestController
@RequestMapping("/miniapp/consult")
@RequiredArgsConstructor
public class MiniConsultController {

    private final MiniConsultService miniConsultService;

    /**
     * 一句话提问：后端固定走患者咨询流程，AI 分流到报告解读 / 挂号指引 / 通用回答。
     * 只给患者端用（PC 端不提供该入口）。
     */
    @Operation(summary = "智能问答（一句话提问，走患者咨询流程）")
    @PostMapping("/ask")
    @PreAuthorize("hasAuthority('PATIENT')")
    public Result<MiniConsultAnswerVO> ask(@Valid @RequestBody MiniConsultAskDTO dto) {
        return Result.success(miniConsultService.ask(dto));
    }
}