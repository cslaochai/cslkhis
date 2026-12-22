package com.his.inpatient.controller;

import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.inpatient.dto.DeathCertificateDTO;
import com.his.inpatient.dto.DeathRegistrationDTO;
import com.his.inpatient.service.DeathCertificateService;
import com.his.inpatient.service.DeathRegistrationService;
import com.his.inpatient.vo.DeathCertificateVO;
import com.his.inpatient.vo.DeathRegisterVO;
import com.his.spi.vo.ReportPreviewVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 死亡证明与死亡登记控制器：死亡离院后的开证、审核、签发、上报与死亡登记簿确认的接口入口。
 */
@Tag(name = "死亡证明与死亡登记")
@RestController
@RequestMapping("/patient/death")
@RequiredArgsConstructor
public class DeathCertificateController {

    private final DeathCertificateService deathCertificateService;
    private final DeathRegistrationService deathRegistrationService;

    // 死亡证明

    /**
     * 证明台账分页：含上报状态，可按逾期筛只看逾期未报。
     * 用于「死亡证明与登记」页证明台账查询卡。
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:list')")
    @Operation(summary = "证明台账分页（含上报台账，overdue=1 只看逾期未报）")
    @PostMapping("/cert/listPage")
    public Result<PageResult<DeathCertificateVO.Row>> certListPage(@Valid @RequestBody DeathCertificateDTO.PageQuery dto) {
        return Result.success(deathCertificateService.listPage(dto));
    }

    /**
     * 待开证榜分页：已办死亡离院但名下还没有有效证明的欠账名单。
     * 用于「死亡证明与登记」页待开证榜，从这里点「开证」发起新证明。
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:list')")
    @Operation(summary = "待开证榜（已办死亡离院但无有效证明，欠账榜）")
    @PostMapping("/cert/pendingListPage")
    public Result<PageResult<DeathCertificateVO.PendingRow>> pendingListPage(@Valid @RequestBody DeathCertificateDTO.PageQuery dto) {
        return Result.success(deathCertificateService.pendingListPage(dto));
    }

    /**
     * 单张证明详情：一般项目明文加死因链与上报报文，作为编辑回显的取数口。
     * 用于「死亡证明与登记」页证明修改弹框。
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:list')")
    @Operation(summary = "证明详情＝编辑回显（一般项目明文 + 死因链 + 上报报文）")
    @GetMapping("/cert/getDetailById")
    public Result<DeathCertificateVO.Detail> certGetDetailById(@RequestParam Long id) {
        return Result.success(deathCertificateService.getDetailById(id));
    }

    /**
     * 开证底稿：按住院次带出死者快照与死亡离院时点。
     * 用于待开证榜点「开证」时初始化新证明表单。
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:list')")
    @Operation(summary = "开证底稿（按住院带出死者快照与死亡离院时间）")
    @GetMapping("/cert/admissionBase")
    public Result<DeathCertificateVO.PatientSnapshot> admissionBase(@RequestParam Long admissionId) {
        return Result.success(deathCertificateService.admissionBase(admissionId));
    }

    /**
     * 死亡证明与登记的欠账统计：证明四态、上报三态、待开证与待登记欠账。
     * 用于「死亡证明与登记」页顶部统计卡。
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:list')")
    @Operation(summary = "统计卡（四态 + 上报三态 + 待开证/待登记欠账）")
    @GetMapping("/cert/stats")
    public Result<DeathCertificateVO.Stats> stats() {
        return Result.success(deathCertificateService.stats());
    }

    /**
     * 保存证明：新建草稿或修改草稿、已审核态，死因链整体替换。
     * 用于「死亡证明与登记」页新增与修改证明弹框提交。
     *
     * @return 证明主键的文本形式，供前端回查时避开长整型精度丢失
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:add')")
    @Operation(summary = "填写/修改证明（草稿与已审核可改；死因链整体替换，根本死因服务端按链尾校验）")
    @PostMapping("/cert/upsert")
    public Result<String> certUpsert(@Valid @RequestBody DeathCertificateDTO.Upsert dto) {
        // 雪花 ID 19 位，裸 Long 出 JSON number 会在前端丢精度（回查即「不存在」），统一字符串出参
        return Result.success("证明已保存", String.valueOf(deathCertificateService.upsert(dto)));
    }

    /**
     * 审核证明：草稿推进到已审核。
     * 用于「死亡证明与登记」页证明台账的审核操作。
     *
     * <p>审核是科内把关（科主任/上级医师），与医务科的盖章签发拆成两个权限码：
     * 同一个 {@code :edit} 把「审核/签发/作废」捆在一起时，医务科会连审核也能点，
     * 科主任反而只有只读 —— 科内这步等于没人做。
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:audit')")
    @Operation(summary = "审核（草稿→已审核）")
    @PostMapping("/cert/audit")
    public Result<Void> certAudit(@Valid @RequestBody DeathCertificateDTO.Audit dto) {
        deathCertificateService.audit(dto);
        return Result.success("审核通过", null);
    }

    /**
     * 签发证明：已审核推进到已开具。
     * 用于「死亡证明与登记」页证明台账的签发操作。
     *
     * <p>签发＝医务科加盖「死亡医学证明专用章」，与科内审核（:audit）分开授权。
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:issue')")
    @Operation(summary = "签发（已审核→已开具；须该住院已办死亡离院且死亡时间与出院同一时点）")
    @PostMapping("/cert/issue")
    public Result<Void> certIssue(@Valid @RequestBody DeathCertificateDTO.Issue dto) {
        deathCertificateService.issue(dto);
        return Result.success("已签发", null);
    }

    /**
     * 作废证明并留下原因，作废后内容不再可改。
     * 用于「死亡证明与登记」页证明台账的作废操作。
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:void')")
    @Operation(summary = "作废（必填原因，内容不再可改）")
    @PostMapping("/cert/voidById")
    public Result<Void> certVoid(@Valid @RequestBody DeathCertificateDTO.VoidCert dto) {
        deathCertificateService.voidCert(dto);
        return Result.success("已作废", null);
    }

    /**
     * 按被作废的原证复制出一份新草稿并回指原证。
     * 用于「死亡证明与登记」页作废证明的重开操作。
     *
     * @return 新草稿主键的文本形式
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:issue')")
    @Operation(summary = "重开（按被作废原证复制新草稿，orig_cert_id 指向原证）")
    @PostMapping("/cert/reissue")
    public Result<String> certReissue(@RequestParam Long origCertId) {
        return Result.success("已按原证生成新草稿", String.valueOf(deathCertificateService.reissue(origCertId)));
    }

    /**
     * 记一次四联打印：打印一次计数一次，只有已开具状态可打。
     * 用于「死亡证明与登记」页证明打印后的回执登记。
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:print')")
    @Operation(summary = "四联打印回执（打印一次计数一次，只有已开具能打印）")
    @PostMapping("/cert/print")
    public Result<Void> certPrint(@Valid @RequestBody DeathCertificateDTO.Print dto) {
        deathCertificateService.print(dto);
        return Result.success("已记录打印", null);
    }

    /**
     * 死因监测上报：组装标准报文落库并回写上报状态。
     * 用于「死亡证明与登记」页逾期未报清单的手工上报，真实对接时同一节点改走上报通道。
     *
     * @return 上报报文编号
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:report')")
    @Operation(summary = "死因监测上报（组装标准报文落库；真实对接时此点替换为上报客户端）")
    @PostMapping("/cert/report")
    public Result<String> certReport(@RequestParam Long id) {
        return Result.success("上报完成", deathCertificateService.report(id));
    }

    /**
     * 逾期催报：对超期未上报的证明下发提醒并返回发送条数，按天幂等。
     * 用于定时催报之外，在「死亡证明与登记」页手工补跑。
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:report')")
    @Operation(summary = "逾期催报（定时+手工补跑双路径，按天幂等；返回发送条数）")
    @PostMapping("/cert/notifyOverdue")
    public Result<Integer> notifyOverdue() {
        return Result.success("催报完成", deathCertificateService.notifyOverdue());
    }

    /**
     * 报文预览：按死因监测系统录入界面口径分段给出死者、死亡、死因链与报告信息，并列出缺失项。
     * 用于「死亡证明与登记」页的报文弹框，人工带到监测系统录入时照此抄录。
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:list')")
    @Operation(summary = "报文预览（分段字段 + 死因链明细 + 缺失项提醒，不改状态）")
    @GetMapping("/cert/preview")
    public Result<ReportPreviewVO> certPreview(@RequestParam Long id) {
        return Result.success(deathCertificateService.preview(id));
    }

    // 死亡登记

    /**
     * 死亡登记簿分页。
     * 用于「死亡证明与登记」页死亡登记查询卡。
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:list')")
    @Operation(summary = "死亡登记簿分页")
    @PostMapping("/register/listPage")
    public Result<PageResult<DeathRegisterVO.Row>> registerListPage(@Valid @RequestBody DeathRegistrationDTO.PageQuery dto) {
        return Result.success(deathRegistrationService.listPage(dto));
    }

    /**
     * 单条死亡登记详情，作编辑回显取数。
     * 用于「死亡证明与登记」页登记修改与详情弹框。
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:list')")
    @Operation(summary = "登记详情＝编辑回显")
    @GetMapping("/register/getDetailById")
    public Result<DeathRegisterVO.Detail> registerGetDetailById(@RequestParam Long id) {
        return Result.success(deathRegistrationService.getDetailById(id));
    }

    /**
     * 登记底稿：按住院次带出死者与该名下有效证明摘要。
     * 用于发起新登记时把证明结论带进登记表单。
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:list')")
    @Operation(summary = "登记底稿（按住院带出死者与有效证明摘要）")
    @GetMapping("/register/base")
    public Result<DeathRegisterVO.Base> registerBase(@RequestParam Long admissionId) {
        return Result.success(deathRegistrationService.base(admissionId));
    }

    /**
     * 可登记候选：已办死亡离院的住院，按关键字与条数上限收口。
     * 用于新增登记弹框里选住院次。
     */
    @PreAuthorize("hasAuthority('ipd:deathCertificate:list')")
    @Operation(summary = "可登记候选（已办死亡离院的住院）")
    @GetMapping("/register/admissions")
    public Result<List<DeathRegisterVO.Base>> registerAdmissions(@RequestParam(required = false) String keyword,
                                                                 @RequestParam(required = false) Integer limit) {
        return Result.success(deathRegistrationService.admissionCandidates(keyword, limit));
    }

    /**
     * 保存登记：新建或修改草稿，已登记状态只能作废后重登。
     * 用于「死亡证明与登记」页登记新增与修改弹框提交。
     *
     * @return 登记主键的文本形式
     */
    @PreAuthorize("hasAuthority('ipd:deathRegister:add')")
    @Operation(summary = "填写/修改登记（草稿可改；已登记只能作废重登）")
    @PostMapping("/register/upsert")
    public Result<String> registerUpsert(@Valid @RequestBody DeathRegistrationDTO.Upsert dto) {
        return Result.success("登记已保存", String.valueOf(deathRegistrationService.upsert(dto)));
    }

    /**
     * 确认登记：非疾病死亡或死因不明的必须先报公安，未报则拒绝。
     * 用于「死亡证明与登记」页登记台账的确认操作。
     */
    @PreAuthorize("hasAuthority('ipd:deathRegister:edit')")
    @Operation(summary = "确认登记（非疾病死亡/死因不明必须已报公安，否则拒绝）")
    @PostMapping("/register/confirm")
    public Result<Void> registerConfirm(@Valid @RequestBody DeathRegistrationDTO.Confirm dto) {
        deathRegistrationService.confirm(dto);
        return Result.success("已登记", null);
    }

    /**
     * 作废登记并留下原因，作废后可重新登记。
     * 用于「死亡证明与登记」页登记台账的作废操作。
     */
    @PreAuthorize("hasAuthority('ipd:deathRegister:edit')")
    @Operation(summary = "登记作废（必填原因，作废后可重登）")
    @PostMapping("/register/voidById")
    public Result<Void> registerVoid(@Valid @RequestBody DeathRegistrationDTO.VoidRegister dto) {
        deathRegistrationService.voidRegister(dto);
        return Result.success("已作废", null);
    }
}
