package com.his.clinical.controller;

import com.his.clinical.dto.*;
import com.his.clinical.dto.SignaturePageQueryDTO;
import com.his.clinical.service.EmrSignatureService;
import com.his.clinical.service.SignatureCenterService;
import com.his.clinical.vo.MyPendingSignVO;
import com.his.clinical.vo.ObjectSignatureVO;
import com.his.clinical.vo.SignCertRevokeImpactVO;
import com.his.clinical.vo.SignatureOptionsVO;
import com.his.clinical.vo.SignatureSummaryVO;
import com.his.clinical.vo.SignEvidencePackageVO;
import com.his.common.base.PageResult;
import com.his.common.base.Result;
import com.his.common.utils.UserUtils;
import com.his.spi.dto.*;
import com.his.spi.service.SignCertFacadeService;
import com.his.spi.vo.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 电子签名（P5.5）。
 */
@Tag(name = "电子签名")
@RestController
@RequiredArgsConstructor
public class SignatureController {

    private final EmrSignatureService emrSignatureService;
    private final SignatureCenterService signatureCenterService;
    private final SignCertFacadeService signCertFacadeService;

    // 签名记录

    @Operation(summary = "签名记录分页（可按对象类型/场景/签名人/状态/验签结果/时间过滤）")
    @PreAuthorize("hasAnyAuthority('sign:verify:list', 'sign:audit:list', 'pharmacy:prescriptionAudit:list')")
    @GetMapping("/emr/signature/listPage")
    public Result<PageResult<SignatureVO>> listPage(@Valid SignaturePageQueryDTO query) {
        var page = emrSignatureService.listPage(query);
        return Result.success(PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(),
                page.getPages(), page.getRecords()));
    }

    /**
     * 单条签名详情：含被签内容快照全文、摘要与签名证书。
     * 用于签名验签页「签名记录」签点开一行后的「签名详情与验签」抽屉。
     */
    @Operation(summary = "签名详情（含被签内容快照全文）")
    @PreAuthorize("hasAnyAuthority('sign:verify:list', 'sign:audit:list', 'pharmacy:prescriptionAudit:list')")
    @GetMapping("/emr/signature/getById")
    public Result<SignatureVO> getById(@RequestParam Long id) {
        return Result.success(emrSignatureService.getById(id));
    }

    /**
     * 导出签名证据包 ZIP：证据清单 manifest、被签内容快照、签名值、公钥/叶子证书/证书链、本次核验报告。
     * 供纠纷举证时交第三方离线复算，不依赖院内库。
     */
    @Operation(summary = "导出签名证据包（ZIP：清单+快照+签名值+公钥证书+核验报告）")
    @PreAuthorize("hasAnyAuthority('sign:verify:list', 'sign:audit:list')")
    @GetMapping("/emr/signature/evidencePackage")
    public void evidencePackage(@RequestParam Long id, HttpServletResponse response) throws IOException {
        SignEvidencePackageVO pkg = emrSignatureService.exportEvidencePackage(id);
        response.setContentType("application/zip");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + pkg.fileName() + "\"");
        try (OutputStream out = response.getOutputStream()) {
            out.write(pkg.bytes());
        }
    }

    /**
     * 一个业务对象的签名链：按签名序号升序列出全部签名，含已作废的历史签。
     * 供被签文书/处方回看「谁在何时签过、后续为何作废」的证据核查环节取数。
     */
    @Operation(summary = "某个对象的签名链（含已作废的，按 chain_no 升序）")
    @PreAuthorize("hasAnyAuthority('sign:verify:list', 'sign:audit:list', 'pharmacy:prescriptionAudit:list')")
    @GetMapping("/emr/signature/listByBiz")
    public Result<List<SignatureVO>> listByBiz(@RequestParam Integer bizType, @RequestParam Long bizId) {
        return Result.success(emrSignatureService.listByBiz(bizType, bizId));
    }

    /**
     * 一个业务对象的签名情况：当前锚点状态、签名链，以及能否补签与不能补签的原因。
     * 供发起补签前先判断该对象还缺哪一环签名的核查节点使用。
     */
    @Operation(summary = "某对象的签名情况（当前锚点状态 / 签名链 / 能否补签及原因）")
    @PreAuthorize("hasAnyAuthority('sign:verify:list', 'sign:audit:list', 'pharmacy:prescriptionAudit:list')")
    @GetMapping("/emr/signature/objectStatus")
    public Result<ObjectSignatureVO> objectStatus(@RequestParam Integer bizType, @RequestParam Long bizId) {
        return Result.success(emrSignatureService.objectStatus(bizType, bizId));
    }

    /**
     * 签名概览：有效/作废/未校验/验签失败的计数与各对象类型的签名覆盖率，并附证书信任级别说明。
     * 用于签名验签页顶部的概览卡片区。
     */
    @Operation(summary = "签名概览（有效/作废/未校验/验签失败 + 各类型覆盖率）")
    @PreAuthorize("hasAuthority('sign:verify:list')")
    @GetMapping("/emr/signature/summary")
    public Result<SignatureSummaryVO> summary() {
        return Result.success(emrSignatureService.summary());
    }

    /**
     * 签名域下拉选项：对象类型、场景、签名状态、验签状态等码值一次取回。
     * 用于签名验签查询卡与表格的码值翻译；审方等其他岗位同样要读，故只要求登录。
     */
    @Operation(summary = "下拉选项（对象类型/场景/签名状态/验签状态）")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/emr/signature/queryOptions")
    public Result<SignatureOptionsVO> queryOptions() {
        return Result.success(signatureCenterService.queryOptions());
    }

    /**
     * 单条验签：签名值能否验通、当前内容与签名时摘要是否一致，两个结论各自独立，并把核查结果回写留痕。
     * 用于「签名详情与验签」抽屉上的验签按钮。
     */
    @Operation(summary = "按 ID 验签（返回签名值校验与内容比对两个独立结论）")
    @PreAuthorize("hasAuthority('sign:verify:edit')")
    @PostMapping("/emr/signature/verify")
    public Result<SignVerifyVO> verify(@Valid @RequestBody SignatureVerifyDTO dto) {
        return Result.success(emrSignatureService.verify(dto.getSignId()));
    }

    /**
     * 按业务对象批量验签：一次核完该对象名下全部签名，含已作废的。
     * 用于门诊药房处方审核的「处方详情」抽屉里核对处方签名。
     */
    @Operation(summary = "按对象批量验签（含已作废签名）")
    @PreAuthorize("hasAnyAuthority('sign:verify:edit', 'pharmacy:prescriptionAudit:list')")
    @PostMapping("/emr/signature/verifyByBiz")
    public Result<List<SignVerifyVO>> verifyByBiz(@Valid @RequestBody SignatureVerifyByBizDTO dto) {
        return Result.success(emrSignatureService.verifyByBiz(dto.getBizType(), dto.getBizId()));
    }

    /**
     * 补签：管理员发起，签名人固定取当前登录用户，必须写明补签原因，场景默认记为补签。
     * 供签名核查发现缺签或原签名失效后追加一环签名的处理节点使用。
     */
    @PreAuthorize("hasAuthority('sign:verify:edit')")
    @Operation(summary = "补签（管理员发起；签名人为当前登录用户，必须写明原因）")
    @PostMapping("/emr/signature/sign")
    public Result<SignatureVO> sign(@Valid @RequestBody SignatureSignDTO dto) {
        return Result.success(signatureCenterService.sign(dto, dto.getPin()));
    }

    /**
     * 医生「我的待补签」：只列当前登录医生本人书写、尚未电子签名的门诊病历/处方/检查检验申请单。
     * <p>只要求登录不收员工ID：医生岗位拿不到签名核查的管理岗权限码，自助入口必须是本人接口。
     */
    @Operation(summary = "我的待补签（仅当前登录医生本人的未签对象）")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/emr/signature/myPending")
    public Result<List<MyPendingSignVO>> myPending() {
        return Result.success(signatureCenterService.listMyPendingSigns());
    }

    /**
     * 医生自助补签：签名人强制为当前登录医生本人，对象必须属于本人，必须写补签原因并输入签名 PIN；
     * 成功与失败都写审计日志。
     */
    @Operation(summary = "医生自助补签（限本人对象；必须写原因 + 签名PIN）")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/emr/signature/myMakeup")
    public Result<SignatureVO> myMakeup(@Valid @RequestBody MyMakeupSignDTO dto) {
        return Result.success(signatureCenterService.makeupSign(dto));
    }

    /**
     * 作废签名：必须写理由；历史行不动，只追加作废信息并解除被签内容的锁定。
     * 用于「签名详情与验签」抽屉里的作废动作。
     */
    @PreAuthorize("hasAuthority('sign:verify:edit')")
    @Operation(summary = "作废签名（必须写理由；不改历史行，只追加作废信息并解除内容锁定）")
    @PostMapping("/emr/signature/invalidate")
    public Result<SignatureVO> invalidate(@Valid @RequestBody SignatureInvalidateDTO dto) {
        return Result.success(signatureCenterService.invalidate(dto));
    }

    // ---------- 签名证书（CA 在线申请：生成密钥对 → 自动提交 → 签发后自动回填；可转线下） ----------

    /**
     * CA 通道状态：在线申请是否接入、模板与算法是否匹配；未接入时提示线下兜底。
     */
    @Operation(summary = "签名 CA 通道状态（在线申请接入自检）")
    @PreAuthorize("hasAnyAuthority('sign:cert:list', 'sign:cert:edit', 'org:employee:list')")
    @GetMapping("/emr/signCert/caStatus")
    public Result<SignCaStatusVO> signCertCaStatus() {
        return Result.success(signCertFacadeService.caStatus());
    }

    /**
     * 证书信任材料包 ZIP：叶子证书、签发链、公钥、CA 签发记录、证书状态、链校验报告与信任锚缺口说明。
     * 供第三方离线复算证书链与身份绑定，不含私钥。
     */
    @Operation(summary = "导出证书信任材料包（ZIP：证书/链/公钥/签发记录/状态/链校验报告）")
    @PreAuthorize("hasAnyAuthority('sign:cert:list', 'org:employee:list')")
    @GetMapping("/emr/signCert/trustPackage")
    public void signCertTrustPackage(@RequestParam Long id, HttpServletResponse response) throws IOException {
        SignCertPackageVO pkg = signCertFacadeService.exportTrustPackage(id);
        response.setContentType("application/zip");
        String encoded = URLEncoder.encode(pkg.fileName(), StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + encoded);
        try (OutputStream out = response.getOutputStream()) {
            out.write(pkg.bytes());
        }
    }

    /**
     * 证书台账分页（按持有人、状态、签发方式与关键字过滤）。
     */
    @Operation(summary = "签名证书台账分页")
    @PreAuthorize("hasAnyAuthority('sign:cert:list', 'org:employee:list')")
    @GetMapping("/emr/signCert/listPage")
    public Result<PageResult<SignCertVO>> signCertListPage(@Valid SignCertPageQueryDTO queryDTO) {
        var page = signCertFacadeService.listCertPage(queryDTO);
        return Result.success(PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(),
                page.getPages(), page.getRecords()));
    }

    /**
     * 单张证书详情：含公钥 PEM、指纹与 CA 签发信息。
     */
    @Operation(summary = "签名证书详情（含公钥 PEM 与指纹）")
    @PreAuthorize("hasAnyAuthority('sign:cert:list', 'org:employee:list')")
    @GetMapping("/emr/signCert/getById")
    public Result<SignCertVO> signCertDetail(@RequestParam Long id) {
        return Result.success(signCertFacadeService.getCertDetail(id));
    }

    /**
     * 一张证书的 CA 申请流水：第几次申请、走到哪一步、提交/审核/签发/回填各阶段的时刻与 CA 说明。
     */
    @Operation(summary = "签名证书 CA 申请记录（时间线）")
    @PreAuthorize("hasAnyAuthority('sign:cert:list', 'org:employee:list')")
    @GetMapping("/emr/signCert/caApplyList")
    public Result<List<SignCaApplyRecordVO>> signCertCaApplyList(@RequestParam Long certId) {
        return Result.success(signCertFacadeService.listCaApplies(certId));
    }

    /**
     * 员工证书操作时间线：该员工名下所有证书的 CA 申请流水（含重提）与吊销事件合并，按事件时间倒序。
     * 全局查看某员工「申请了什么、送到 CA 没有、卡在哪、谁吊销的」一条履历看全。
     */
    @Operation(summary = "员工证书操作时间线（CA申请+吊销，按时间倒序）")
    @PreAuthorize("hasAnyAuthority('sign:cert:list', 'org:employee:list')")
    @GetMapping("/emr/signCert/empTimeline")
    public Result<List<SignCertEmpTimelineVO>> signCertEmpTimeline(@RequestParam Long empId) {
        return Result.success(signCertFacadeService.listEmployeeCertTimeline(empId));
    }

    /**
     * 按员工取当前有效证书：员工管理「数字证书」弹框用（只读，人事侧也可看）。
     */
    @Operation(summary = "按员工取当前有效签名证书（只读）")
    @PreAuthorize("hasAnyAuthority('sign:cert:list', 'org:employee:list')")
    @GetMapping("/emr/signCert/getByEmp")
    public Result<SignCertVO> signCertByEmp(@RequestParam Long empId) {
        return Result.success(signCertFacadeService.getActiveCertByEmp(empId));
    }

    /**
     * 本人签名预检：当前登录员工这次能不能完成电子签名、需不需要输入签名 PIN。
     * 用于医生站结诊前决定「无签结诊强提示」与 PIN 弹框。
     *
     * <p>只要求登录且不收员工ID：证书台账的权限码是管理岗口径，普通医生拿不到；
     * 「本人看自己」的签名状态必须能查得到，否则提示整段静默失效。
     */
    @Operation(summary = "本人签名预检（能否电子签名 / 是否需要输入签名PIN）")
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/emr/signCert/preCheck")
    public Result<SignPreCheckVO> signCertPreCheck() {
        return Result.success(signCertFacadeService.preCheckForSign(UserUtils.getCurrentUser().getEmployeeId()));
    }

    /**
     * 本人换签名 PIN：当前口令校验通过才允许换成新口令。
     * 用于首次软签前把建号下发的初始口令换成签名人自己的口令；证书行取自登录态，不收员工ID，
     * 与预检同理——管理岗权限码普通医生拿不到，改口令的入口必须是本人接口。
     */
    @Operation(summary = "本人修改签名PIN")
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/emr/signCert/changePin")
    public Result<Void> signCertChangePin(@Valid @RequestBody SignPinChangeDTO dto) {
        signCertFacadeService.changeOwnPin(dto);
        return Result.success();
    }

    /**
     * 生成签名密钥对：私钥本地生成并加密托管，接入 CA 在线申请时立即提交申请；
     * 未接入或提交失败时返回线下送 CA 的申请单（Subject DN + 公钥 PEM）。
     */
    @PreAuthorize("hasAuthority('sign:cert:edit')")
    @Operation(summary = "生成签名密钥对（在线自动提交 CA 申请；未接入时返回线下申请单）")
    @PostMapping("/emr/signCert/keygen")
    public Result<SignCaApplyVO> signCertKeygen(@Valid @RequestBody SignCertKeygenDTO dto) {
        return Result.success(signCertFacadeService.keygenCert(dto));
    }

    /**
     * 提交 / 重试 CA 在线申请：已提交待审核时等价于刷新状态，不重复建单。
     */
    @PreAuthorize("hasAuthority('sign:cert:edit')")
    @Operation(summary = "提交或重试 CA 在线申请")
    @PostMapping("/emr/signCert/caSubmit")
    public Result<SignCaApplyVO> signCertCaSubmit(@Valid @RequestBody SignCertCaDTO dto) {
        return Result.success(signCertFacadeService.submitCaApply(dto.getCertId()));
    }

    /**
     * CA 主动推送申请单状态变更：HIS 不提供查询接口，审核/签发/撤销一律由 CA 推送。
     *
     * <p>接口匿名开放（CA 服务器不持有 HIS token），准入由三道边界把守：
     * SignCaCallbackSignatureFilter 验 HMAC-SHA256 签名（含时间戳偏差与 nonce 去重）、
     * SignCaCallbackRateLimitFilter 按来源 IP 限流、网关侧来源限制。
     * 处理本身做幂等校验与状态机校验，同一状态重放不重复回填，
     * 非法流转直接拒绝；status=ISSUED 且报文带证书 PEM 时自动校验公钥并回填生效。</p>
     */
    @Operation(summary = "CA 推送申请单状态（幂等 + 状态机 + 已签发自动回填）")
    @PostMapping("/emr/signCert/caCallback")
    public Result<SignCaPushResultVO> signCertCaCallback(@Valid @RequestBody SignCaPushDTO dto) {
        return Result.success(signCertFacadeService.applyCaPush(dto));
    }

    /**
     * 回填 CA 线下签发的证书：校验证书公钥与本地密钥对一致后转为有效状态。
     */
    @PreAuthorize("hasAuthority('sign:cert:edit')")
    @Operation(summary = "回填 CA 签发的证书")
    @PostMapping("/emr/signCert/bind")
    public Result<SignCertVO> signCertBind(@Valid @RequestBody SignCertBindDTO dto) {
        return Result.success(signCertFacadeService.bindCert(dto));
    }

    /**
     * 上传 CA 系统导出的证书文件回填证书（CA 线下签发流程第二步）。
     *
     * <p>CA 侧产出的形态不统一（多数是含证书链的 .pem，也可能是未加密的 .zip），
     * 后端按内容嗅探：ZIP 先按密码解包，否则直接解析文件本身；再取公钥与本地密钥对一致的那张生效。
     * 证书（含链）存库，不落文件。
     */
    @PreAuthorize("hasAuthority('sign:cert:edit')")
    @Operation(summary = "上传 CA 导出的证书文件回填证书")
    @PostMapping("/emr/signCert/bindFile")
    public Result<SignCertVO> signCertBindFile(
            @RequestParam("file") org.springframework.web.multipart.MultipartFile file,
            @RequestParam("certId") Long certId) {
        try {
            return Result.success(signCertFacadeService.bindCertFile(certId, file.getBytes()));
        } catch (java.io.IOException e) {
            return Result.error("读取上传文件失败：" + e.getMessage());
        }
    }

    /**
     * 吊销前影响面：该证书持有人名下未签病历/处方/检查/检验数量 + 证书使用情况。
     *
     * <p>只开放给「能吊销的人」（医务科业务吊销 / 信息科应急吊销），用于弹窗把不可逆后果先摆出来。
     */
    @PreAuthorize("hasAnyAuthority('sign:cert:revoke', 'sign:cert:revoke:emergency')")
    @Operation(summary = "证书吊销影响面")
    @GetMapping("/emr/signCert/revokeImpact")
    public Result<SignCertRevokeImpactVO> signCertRevokeImpact(@RequestParam Long certId) {
        return Result.success(signatureCenterService.revokeImpact(certId));
    }

    /**
     * 吊销证书：必须写明理由；吊销不删行，历史签名仍要靠它的公钥验通。
     *
     * <p>两码分权（2026-11-27）：
     * <ul>
     *   <li>sign:cert:revoke —— 业务吊销（医务科）：离职/转岗/违规/资质变化时停用签名资格；</li>
     *   <li>sign:cert:revoke:emergency —— 应急吊销（信息科）：UKey 丢失、私钥/PIN 泄露等安全事件的即时处置。</li>
     * </ul>
     * 吊销类型由服务层按操作人权限判定（同时持两码按业务吊销），落 sys_sign_cert.revoke_type，
     * 并自动派单：业务吊销通知信息科重办，应急吊销通知医务科补备案。
     */
    @PreAuthorize("hasAnyAuthority('sign:cert:revoke', 'sign:cert:revoke:emergency')")
    @Operation(summary = "吊销签名证书（必须写理由）")
    @PostMapping("/emr/signCert/revoke")
    public Result<SignCertVO> signCertRevoke(@Valid @RequestBody SignCertRevokeDTO dto) {
        signCertFacadeService.revokeCert(dto);
        return Result.success(signCertFacadeService.getCertDetail(dto.getCertId()));
    }

    /**
     * 校验证书链：叶子证书能否由链里的签发者证接上（逐级签名 + 有效期）。
     *
     * <p>只读；历史证书没存链时返回 chainPresent=false，不算失败。
     * 不做根信任锚校验——CA 只下发 SubCA 时链顶就是签发 CA，根信任由 CA 侧负责。
     */
    @PreAuthorize("hasAuthority('sign:cert:edit')")
    @Operation(summary = "校验证书链")
    @GetMapping("/emr/signCert/verifyChain")
    public Result<SignCertChainCheckVO> signCertVerifyChain(@RequestParam Long certId) {
        return Result.success(signCertFacadeService.verifyCertChain(certId));
    }

    /**
     * 补存证书链：CA 先只给了叶子、后来才拿到签发者证书时，把链补进证书行。
     *
     * <p>补之前先跑一遍链校验，接不上的直接拒掉——存一条不成立的链比不存更危险。
     */
    @PreAuthorize("hasAuthority('sign:cert:edit')")
    @Operation(summary = "补存证书链")
    @PostMapping("/emr/signCert/chain")
    public Result<SignCertVO> signCertUpdateChain(@Valid @RequestBody SignCertChainDTO dto) {
        return Result.success(signCertFacadeService.updateCertChain(dto));
    }
}
