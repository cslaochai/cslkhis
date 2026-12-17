package com.his.medicaltech.controller;

import com.his.common.base.Result;
import com.his.medicaltech.dto.CdrQueryDTO;
import com.his.medicaltech.service.CdrService;
import com.his.medicaltech.vo.CdrClinicalSummaryVO;
import com.his.medicaltech.vo.CdrEventTypeSelectListVO;
import com.his.medicaltech.vo.CdrSummaryVO;
import com.his.medicaltech.vo.CdrTimelineVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 患者全景时间轴控制器：把散在门诊、住院、医技、收费、病案的记录按就诊次串成时间轴的接口入口。
 */
@Tag(name = "患者全景时间轴（CDR）")
@RestController
@RequestMapping("/report/cdr")
@RequiredArgsConstructor
// 360 视图已从侧边栏下线，只在患者上下文（列表行按钮 / 患者详情弹框）以弹框打开，
// 不再有独立菜单承载 patient:cdr:list —— 只挂这个码会让「能看患者、却没有该码」的人点开空弹框（403）。
// 口径：能看这名患者主档或主索引的人，就能看他的全景时间轴。权限逐方法标注，不用类级（类级会静默覆盖所有方法）。
public class CdrController {

    private final CdrService cdrService;

    /**
     * 取一名患者的全景时间轴：按就诊次组织事件，并给出病历完整性缺口与归属不到就诊次的记录。
     * 用于患者全景时间轴页面，也用于患者详情弹框的「就诊脉络」页签。
     *
     * @param dto 患者必填，日期区间与事件类型可选；查询口径含档案归并，被并档案的历史一并出现
     */
    @Operation(summary = "获取患者全景时间轴（按就诊次组织，含事件与数据缺口）")
    @PreAuthorize("hasAnyAuthority('patient:cdr:list','patient:list','patient:empi:list')")
    @GetMapping("/getDetailById")
    public Result<CdrTimelineVO> getDetailById(@Valid CdrQueryDTO dto) {
        return Result.success(cdrService.getTimeline(dto));
    }

    /**
     * 事件类型字典：每种事件连同它归属的就诊形态。
     * 用于患者全景时间轴页面的事件类型筛选下拉。
     */
    @Operation(summary = "事件类型字典（含归属的就诊形态）")
    @PreAuthorize("hasAnyAuthority('patient:cdr:list','patient:list','patient:empi:list')")
    @GetMapping("/eventDict")
    public Result<List<CdrEventTypeSelectListVO>> eventDict() {
        return Result.success(cdrService.eventDict());
    }

    @Operation(summary = "临床画像（过敏/慢病/危急值/异常检验/30天就诊/重复检查）")
    @PreAuthorize("hasAnyAuthority('patient:cdr:list','patient:list','patient:empi:list')")
    @GetMapping("/clinicalSummary")
    public Result<CdrClinicalSummaryVO> clinicalSummary(@Valid CdrQueryDTO dto) {
        return Result.success(cdrService.getClinicalSummary(dto));
    }
}
