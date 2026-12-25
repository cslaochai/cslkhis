package com.his.clinical.controller;

import com.his.clinical.dto.MyVisitQueryDTO;
import com.his.clinical.service.MyVisitService;
import com.his.clinical.vo.MyVisitListVO;
import com.his.common.base.PageResult;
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
 * 「我的就诊」：门诊医生当天本人接诊患者的回看台账（病历 / 我开的处置 / 申请更正）。
 */
@Tag(name = "我的就诊")
@RestController
@RequestMapping("/emr/myVisit")
@RequiredArgsConstructor
public class MyVisitController {

    private final MyVisitService myVisitService;

    @PreAuthorize("hasAuthority('opd:myVisit:list')")
    @Operation(summary = "我的就诊分页")
    @PostMapping("/listPage")
    public Result<PageResult<MyVisitListVO>> listPage(@Valid @RequestBody MyVisitQueryDTO queryDTO) {
        return Result.success(myVisitService.page(queryDTO));
    }
}
