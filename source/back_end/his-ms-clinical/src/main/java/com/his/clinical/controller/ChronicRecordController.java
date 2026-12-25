package com.his.clinical.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.clinical.dto.ChronicCancelDTO;
import com.his.clinical.dto.ChronicPageQueryDTO;
import com.his.clinical.dto.ChronicReviewDTO;
import com.his.clinical.dto.ChronicTerminateDTO;
import com.his.clinical.dto.ChronicUpsertDTO;
import com.his.clinical.service.ChronicRecordService;
import com.his.clinical.service.LongRxDiseaseService;
import com.his.clinical.vo.ChronicEnrollQualificationVO;
import com.his.clinical.vo.ChronicReviewVO;
import com.his.clinical.vo.ChronicStatVO;
import com.his.clinical.vo.LongRxDiseaseVO;
import com.his.spi.vo.ChronicRecordListVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 慢病建档/认定
 */
@Tag(name = "慢病建档/认定")
@RestController
@RequestMapping("/chronic")
@RequiredArgsConstructor
@PreAuthorize("hasAnyAuthority('opd:chronicRecord:list', 'opd:emergencyDoctor:list')")
public class ChronicRecordController {

    private final ChronicRecordService chronicRecordService;
    private final LongRxDiseaseService longRxDiseaseService;

    /**
     * 慢病建档：建档即完成认定，同一患者的同一病种只保留一条有效档案。
     * 用于「慢病档案台账」页新增弹框保存时提交。
     */
    @Operation(summary = "慢病建档（建档即认定）")
    @PostMapping("/upsert")
    @PreAuthorize("hasAuthority('opd:chronicRecord:add')")
    public Result<ChronicRecordListVO> upsert(@RequestBody @Valid ChronicUpsertDTO dto) {
        return Result.success(chronicRecordService.upsert(dto));
    }

    /**
     * 慢病档案作废：只认已认定档案，作废后该患者的长处方资格立即失效。
     * 用于「慢病档案台账」页列表行的作废操作。
     */
    @Operation(summary = "慢病档案作废（单向：1→2）")
    @PostMapping("/cancel")
    @PreAuthorize("hasAuthority('opd:chronicRecord:cancel')")
    public Result<Void> cancel(@RequestBody @Valid ChronicCancelDTO dto) {
        chronicRecordService.cancel(dto);
        return Result.success(null);
    }

    /**
     * 慢病档案复审：评估四项 + 结论（续期 / 终止长处方 / 作废档案）。
     * 复审是「修改档案有效期」，与建档共用同一按钮权限，不单造 :edit / :review 码。
     */
    @Operation(summary = "慢病档案复审（评估 + 结论）")
    @PostMapping("/review")
    @PreAuthorize("hasAuthority('opd:chronicRecord:add')")
    public Result<ChronicRecordListVO> review(@RequestBody @Valid ChronicReviewDTO dto) {
        return Result.success(chronicRecordService.review(dto));
    }

    /**
     * 某档案的历次复审明细（只读）：台账行「复审 N 次」点开看每次评了什么、下了什么结论。
     */
    @Operation(summary = "慢病档案历次复审明细")
    @GetMapping("/reviewList")
    @PreAuthorize("hasAuthority('opd:chronicRecord:list')")
    public Result<List<ChronicReviewVO>> reviewList(@RequestParam Long recordId) {
        return Result.success(chronicRecordService.listReviews(recordId));
    }

    /**
     * 当前登录人的认定资格自检：职称是否达独立认定门槛（主治及以上）、本科室诊疗科目、本科室常规病种。
     * 只读。挂 isAuthenticated() 而不是 :list——开方的医生不一定被授「慢病建档」菜单，
     * 挂了码会让就地建档入口对无菜单权限的医生永远隐藏。
     */
    @Operation(summary = "当前登录人的慢病认定资格自检")
    @GetMapping("/enrollQualification")
    @PreAuthorize("isAuthenticated()")
    public Result<ChronicEnrollQualificationVO> enrollQualification() {
        return Result.success(chronicRecordService.enrollQualification());
    }

    /**
     * 慢病与长处方运营统计：档案总数/有效/到期/本月新认定 + 长处方数/占比/病种分布。
     * 统计口径全在服务端 SQL，页面只渲染数字，不在前端二次拼算。
     */
    @Operation(summary = "慢病与长处方运营统计")
    @GetMapping("/statistics")
    @PreAuthorize("hasAuthority('opd:chronicRecord:list')")
    public Result<ChronicStatVO> statistics() {
        return Result.success(chronicRecordService.statistics());
    }

    /**
     * 终止长期处方（湘卫医发〔2024〕1 号第二十二条/第二十三条）：停该病种的长处方资格并记原因。
     * 用于「慢病档案台账」行上的终止动作；与「作废」不同，档案与随访不废，仅下次开方按首次管理。
     */
    @Operation(summary = "终止长期处方（停用后再次使用按首次管理）")
    @PostMapping("/terminateLongRx")
    @PreAuthorize("hasAuthority('opd:chronicRecord:cancel')")
    public Result<ChronicRecordListVO> terminateLongRx(@RequestBody @Valid ChronicTerminateDTO dto) {
        return Result.success(chronicRecordService.terminateLongRx(dto));
    }

    /**
     * 长期处方适用病种目录（98 种，启用项）：慢病建档病种下拉的唯一来源。
     * 目录是政策附件，医院只做启用/停用，因此没有增删接口。
     */
    @Operation(summary = "长期处方适用病种（建档下拉）")
    @GetMapping("/diseaseSelectList")
    @PreAuthorize("isAuthenticated()")
    public Result<List<LongRxDiseaseVO>> diseaseSelectList() {
        return Result.success(longRxDiseaseService.selectList());
    }

    /**
     * 长期处方适用病种全量目录（含停用）：台账页「病种目录」抽屉只读查阅，医保科核对 ICD 对照用。
     */
    @Operation(summary = "长期处方适用病种目录（含停用，只读查阅）")
    @GetMapping("/diseaseCatalog")
    @PreAuthorize("hasAuthority('opd:chronicRecord:list')")
    public Result<List<LongRxDiseaseVO>> diseaseCatalog() {
        return Result.success(longRxDiseaseService.catalog());
    }

    /**
     * 慢病档案分页：按患者、病种、认定状态筛出建档记录。
     * 用于「慢病档案台账」页查询卡下方的档案表格。
     */
    @Operation(summary = "慢病档案分页（医生站）")
    @PostMapping("/listPage")
    public Result<PageResult<ChronicRecordListVO>> listPage(@Valid @RequestBody ChronicPageQueryDTO dto) {
        return Result.success(chronicRecordService.listPage(dto));
    }

    /**
     * 患者的全部有效慢病档案：已作废的不返回。
     * 供门诊开长处方环节的资格判定回查，同时供随访与慢病管理按人取档。
     * 资格核对不挂 :list 码——开方的医生不一定被授「慢病建档」菜单，
     * 挂了码会让长处方开关对无菜单权限的医生永远置灰（与医保侧 regActiveOfPatient 同口径）。
     */
    @Operation(summary = "患者的有效慢病档案（长处方资格判定用）")
    @GetMapping("/activeByPatient")
    @PreAuthorize("isAuthenticated()")
    public Result<List<ChronicRecordListVO>> activeByPatient(@RequestParam Long patientId) {
        return Result.success(chronicRecordService.activeList(patientId));
    }
}
