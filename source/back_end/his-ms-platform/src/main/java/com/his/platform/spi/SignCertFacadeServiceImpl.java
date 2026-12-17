package com.his.platform.spi;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.his.common.entity.CurrentUser;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.common.utils.UserUtils;
import com.his.platform.config.SignProperties;
import com.his.platform.entity.SysSignCert;
import com.his.platform.mapper.SysSignCertMapper;
import com.his.platform.service.SignCertService;
import com.his.platform.utils.SignCryptoUtil;
import com.his.spi.dto.SignCaPushDTO;
import com.his.spi.dto.SignCertBindDTO;
import com.his.spi.dto.SignCertChainDTO;
import com.his.spi.dto.SignCertKeygenDTO;
import com.his.spi.dto.SignCertPageQueryDTO;
import com.his.spi.dto.SignCertRevokeDTO;
import com.his.spi.dto.SignPinChangeDTO;
import com.his.spi.service.SignCertFacadeService;
import com.his.spi.vo.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * SignCertFacadeService 在 his-sign 侧的实现：运行时签名/验签代理内部能力，
 * 证书台账运维（分页 / 详情 / 密钥生成 / 证书回填 / 吊销 / 下拉）与 CA 状态转调内部服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SignCertFacadeServiceImpl implements SignCertFacadeService {

    private final SignCertService signCertService;

    private final SysSignCertMapper sysSignCertMapper;

    private final SignProperties signProperties;

    private final ObjectMapper objectMapper;

    // ---------- 运行时：证书取用 / 私钥 / 签名运算（代理内部能力） ----------

    @Override
    public SignCertBriefVO ensureActiveCert(Long empId, String empName, Long deptId, String deptName) {
        SysSignCert cert = signCertService.ensureActiveCert(empId, empName, deptId, deptName);
        return briefOf(cert);
    }

    @Override
    public SignCertBriefVO getCertById(Long certId) {
        SysSignCert cert = certId == null ? null : sysSignCertMapper.selectById(certId);
        return cert == null ? null : briefOf(cert);
    }

    private SignCertBriefVO briefOf(SysSignCert cert) {
        SignCertBriefVO brief = new SignCertBriefVO();
        brief.setId(cert.getId());
        brief.setCertNo(cert.getCertNo());
        brief.setPublicKey(cert.getPublicKey());
        // 摘要/签名算法由密钥算法现算：证书行只存 key_algo 一个事实，签名的留痕列由这里喂值
        brief.setDigestAlgo(SignCryptoUtil.digestAlgoFor(cert.getKeyAlgo()));
        brief.setSignAlgo(SignCryptoUtil.signAlgoFor(cert.getKeyAlgo()));
        return brief;
    }

    @Override
    public String signWithCert(Long certId, String content, String pin) {
        // 私钥的解密与使用全部收在签名域内：调用方只拿到签名值，私钥不出本模块
        SysSignCert cert = sysSignCertMapper.selectById(certId);
        return signCertService.signWithPin(cert, content, pin);
    }

    @Override
    public String signWithCertNoConfirm(Long certId, String content) {
        SysSignCert cert = sysSignCertMapper.selectById(certId);
        return signCertService.signWithoutPinConfirm(cert, content);
    }

    @Override
    public SignPreCheckVO preCheckForSign(Long empId) {
        return signCertService.preCheckForSign(empId);
    }

    @Override
    public void changeOwnPin(SignPinChangeDTO dto) {
        signCertService.changeOwnPin(dto);
    }

    @Override
    public void markCertUsed(Long certId, LocalDateTime usedTime) {
        if (certId == null) {
            return;
        }
        sysSignCertMapper.update(null, new LambdaUpdateWrapper<SysSignCert>()
                .set(SysSignCert::getLastUsedTime, usedTime)
                .setSql("sign_count = sign_count + 1")
                .eq(SysSignCert::getId, certId));
    }

    @Override
    public long countAllCerts() {
        return sysSignCertMapper.selectCount(null);
    }

    @Override
    public long countByStatus(Integer certStatus) {
        return signCertService.countByStatus(certStatus);
    }

    @Override
    public long countAutoIssued() {
        return signCertService.countAutoIssued();
    }

    @Override
    public long countActiveEmployees() {
        return signCertService.countActiveEmployees();
    }

    @Override
    public String sha256Hex(String content) {
        return SignCryptoUtil.sha256Hex(content);
    }

    @Override
    public boolean verifySignValue(String publicKeyPem, String content, String signValue) {
        return SignCryptoUtil.verify(publicKeyPem, content, signValue);
    }

    @Override
    public String digestAlgo() {
        // 当前配置算法的摘要（新证书落库口径；签名记录行按各自证书行内算法留痕）
        return SignCryptoUtil.digestAlgoFor(signProperties.getKeyAlgorithm());
    }

    @Override
    public String signAlgo() {
        return SignCryptoUtil.signAlgoFor(signProperties.getKeyAlgorithm());
    }

    // ---------- 证书台账运维 ----------

    @Override
    public IPage<SignCertVO> listCertPage(SignCertPageQueryDTO queryDTO) {
        com.his.platform.dto.SignCertPageQueryDTO inner = new com.his.platform.dto.SignCertPageQueryDTO();
        BeanUtils.copyProperties(queryDTO, inner);
        IPage<com.his.platform.vo.SignCertVO> page = signCertService.listPage(inner);
        Page<SignCertVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        List<SignCertVO> rows = new ArrayList<>(page.getRecords().size());
        for (com.his.platform.vo.SignCertVO row : page.getRecords()) {
            SignCertVO vo = new SignCertVO();
            BeanUtils.copyProperties(row, vo);
            rows.add(vo);
        }
        result.setRecords(rows);
        return result;
    }

    @Override
    public SignCertVO getCertDetail(Long certId) {
        com.his.platform.vo.SignCertVO inner = signCertService.getById(certId);
        SignCertVO vo = new SignCertVO();
        BeanUtils.copyProperties(inner, vo);
        return vo;
    }

    @Override
    public List<SignCaApplyRecordVO> listCaApplies(Long certId) {
        return signCertService.caApplyHistory(certId);
    }

    @Override
    public SignCertVO getActiveCertByEmp(Long empId) {
        com.his.platform.vo.SignCertVO inner = signCertService.getActiveCertVO(empId, true);
        if (inner == null) {
            return null;
        }
        SignCertVO vo = new SignCertVO();
        BeanUtils.copyProperties(inner, vo);
        return vo;
    }

    @Override
    public SignCaApplyVO keygenCert(SignCertKeygenDTO dto) {
        // 操作人在 web 层补；Facade 路径无登录态，操作人留空，签发事实仍落库
        return signCertService.keygen(dto, null, null);
    }

    @Override
    public SignCaApplyVO submitCaApply(Long certId) {
        return signCertService.applyToCa(certId, null, null);
    }

    @Override
    public SignCaPushResultVO applyCaPush(SignCaPushDTO dto) {
        return signCertService.applyCaPush(dto);
    }

    @Override
    public SignCertVO bindCert(SignCertBindDTO dto) {
        com.his.platform.vo.SignCertVO inner = signCertService.bind(dto, null, null);
        SignCertVO vo = new SignCertVO();
        BeanUtils.copyProperties(inner, vo);
        return vo;
    }

    @Override
    public SignCertVO bindCertFile(Long certId, byte[] fileBytes) {
        com.his.platform.vo.SignCertVO inner = signCertService.bindFile(certId, fileBytes, null, null);
        SignCertVO vo = new SignCertVO();
        BeanUtils.copyProperties(inner, vo);
        return vo;
    }

    @Override
    public SignCertChainCheckVO verifyCertChain(Long certId) {
        return signCertService.verifyCertChain(certId);
    }

    @Override
    public SignCertVO updateCertChain(SignCertChainDTO dto) {
        com.his.platform.vo.SignCertVO inner = signCertService.updateCertChain(dto);
        SignCertVO vo = new SignCertVO();
        BeanUtils.copyProperties(inner, vo);
        return vo;
    }

    @Override
    public void revokeCert(SignCertRevokeDTO dto) {
        // 吊销是处置留痕：revoke_by_name 必须落到真实操作人，严禁传 null 把吊销人弄丢
        com.his.common.entity.CurrentUser user = com.his.common.utils.UserUtils.getCurrentUser();
        if (user == null) {
            throw new com.his.common.exception.BusinessException("当前用户信息不存在");
        }
        signCertService.revoke(dto, user.getEmployeeId(), user.getRealName());
    }

    @Override
    public List<SignCertEmpTimelineVO> listEmployeeCertTimeline(Long empId) {
        return signCertService.employeeOpTimeline(empId);
    }

    @Override
    public List<SignCertSelectListVO> listActiveCertOptions(String keyword) {
        List<com.his.platform.vo.SignCertVO> innerList = signCertService.selectList(keyword);
        List<SignCertSelectListVO> result = new ArrayList<>(innerList.size());
        for (com.his.platform.vo.SignCertVO row : innerList) {
            SignCertSelectListVO vo = new SignCertSelectListVO();
            vo.setId(row.getId());
            vo.setCertNo(row.getCertNo());
            vo.setEmpId(row.getEmpId());
            vo.setEmpName(row.getEmpName());
            vo.setCertStatus(row.getCertStatus());
            vo.setCertStatusText(row.getCertStatusText());
            result.add(vo);
        }
        return result;
    }

    // ---------- CA 模式状态与外发探针 ----------

    @Override
    public SignCaStatusVO caStatus() {
        return signCertService.caStatus();
    }

    // ---------- 证书信任材料包 ----------

    /** 信任锚缺口固定说明：本地导出覆盖不到、需持证 CA / 外部服务另行出具的事项 */
    private static final String TRUST_GAPS = """
            信任锚缺口说明
            ================
            本包由院内系统导出，仅作为举证材料；以下事项不在本包范围内，需由持证 CA / 外部服务另行出具：
            1. 外部受信根背书：本包链终点为本地 CA 自签根，不在第三方公共信任库，不能仅凭本包认定身份受信。
            2. CA 持证资质：需由持证电子认证服务机构提供资质证明。
            3. 证书实时状态：需经 OCSP/CRL 查询签名当时及当前是否被吊销；本包仅记录台账状态。
            4. 可信时间戳：签名时刻取自院内本机时钟，非 TSA 权威时间戳；若接入 TSA，时间令牌需另行附上。
            """;

    @Override
    public SignCertPackageVO exportTrustPackage(Long certId) {
        if (certId == null) {
            throw new BusinessException("证书ID不能为空");
        }
        SignCertVO cert = getCertDetail(certId);
        List<SignCaApplyRecordVO> applies = listCaApplies(certId);
        SignCertChainCheckVO chainCheck = verifyCertChain(certId);

        Map<String, Object> manifest = buildTrustManifest(cert, applies, chainCheck);

        Map<String, String> entries = new LinkedHashMap<>();
        entries.put("manifest.json", toJson(manifest));
        entries.put("certificate-leaf.pem", nullToEmpty(cert.getCertPem()));
        entries.put("certificate-chain.pem", nullToEmpty(cert.getChainPem()));
        entries.put("public-key.pem", nullToEmpty(cert.getPublicKey()));
        entries.put("ca-issuance-record.json", toJson(applyRecordsOf(applies)));
        entries.put("cert-status.txt", buildCertStatusReport(cert));
        entries.put("cert-chain-report.txt", buildChainReport(chainCheck));
        entries.put("trust-gaps.txt", TRUST_GAPS);

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(bos, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, String> e : entries.entrySet()) {
                zos.putNextEntry(new ZipEntry(e.getKey()));
                zos.write(e.getValue().getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
            }
        } catch (Exception e) {
            log.error("证书信任包打包失败 certNo={}", cert.getCertNo(), e);
            throw new BusinessException("证书信任包打包失败：" + e.getMessage());
        }
        String empName = TextUtil.hasText(cert.getEmpName()) ? cert.getEmpName() : "holder";
        String empCode = TextUtil.hasText(cert.getEmpCode()) ? cert.getEmpCode() : cert.getCertNo();
        return new SignCertPackageVO(safeFilePart(empName) + "_" + safeFilePart(empCode) + "_证书信任包.zip",
                bos.toByteArray());
    }

    /** 文件名段清洗：去掉路径分隔符与 Windows 非法字符，避免下载名被截断或带目录 */
    private String safeFilePart(String s) {
        return s == null ? "" : s.replaceAll("[\\\\/:*?\"<>|\\r\\n]", "_");
    }

    /** 证据清单 manifest：证书身份、签发信息、链校验结论与缺口引用 */
    private Map<String, Object> buildTrustManifest(SignCertVO cert, List<SignCaApplyRecordVO> applies,
                                                  SignCertChainCheckVO chainCheck) {
        Map<String, Object> m = new LinkedHashMap<>();
        CurrentUser current = UserUtils.getCurrentUser();
        String operator = current == null ? null
                : (TextUtil.hasText(current.getRealName()) ? current.getRealName() : current.getUsername());
        m.put("exportTime", TimeUtil.nowSeconds().toString());
        m.put("exportOperator", operator);

        Map<String, Object> certificate = new LinkedHashMap<>();
        certificate.put("certNo", cert.getCertNo());
        certificate.put("empId", cert.getEmpId());
        certificate.put("empName", cert.getEmpName());
        certificate.put("empCode", cert.getEmpCode());
        certificate.put("deptName", cert.getDeptName());
        certificate.put("keyAlgo", cert.getKeyAlgo());
        certificate.put("digestAlgo", cert.getDigestAlgo());
        certificate.put("signAlgo", cert.getSignAlgo());
        certificate.put("keyFingerprint", cert.getKeyFingerprint());
        certificate.put("caSerial", cert.getCaSerial());
        certificate.put("caSubjectDn", cert.getCaSubjectDn());
        certificate.put("issuedModeText", cert.getIssuedModeText());
        certificate.put("certStatusText", cert.getCertStatusText());
        certificate.put("validFrom", str(cert.getValidFrom()));
        certificate.put("validTo", str(cert.getValidTo()));
        certificate.put("revokeReason", cert.getRevokeReason());
        certificate.put("revokeTime", str(cert.getRevokeTime()));
        certificate.put("revokeByName", cert.getRevokeByName());
        m.put("certificate", certificate);

        Map<String, Object> issuer = new LinkedHashMap<>();
        String caIssuer = applies.isEmpty() ? null : applies.get(0).getCaIssuer();
        issuer.put("caIssuer", caIssuer);
        m.put("issuer", issuer);

        Map<String, Object> chain = new LinkedHashMap<>();
        chain.put("chainPresent", chainCheck.getChainPresent());
        chain.put("chainValid", chainCheck.getChainValid());
        chain.put("message", chainCheck.getMessage());
        m.put("chain", chain);

        m.put("note", "信任锚缺口见 trust-gaps.txt；本包不含私钥。");
        return m;
    }

    /** 申请流水转可序列化 Map：时间统一转字符串，避免 LocalDateTime 直接进 JSON */
    private List<Map<String, Object>> applyRecordsOf(List<SignCaApplyRecordVO> applies) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (SignCaApplyRecordVO a : applies) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("applySeq", a.getApplySeq());
            row.put("applyNo", a.getApplyNo());
            row.put("applyStatus", a.getApplyStatus());
            row.put("applyStatusText", a.getApplyStatusText());
            row.put("caIssuer", a.getCaIssuer());
            row.put("caMessage", a.getCaMessage());
            row.put("submittedAt", str(a.getSubmittedAt()));
            row.put("reviewedAt", str(a.getReviewedAt()));
            row.put("issuedAt", str(a.getIssuedAt()));
            row.put("boundAt", str(a.getBoundAt()));
            row.put("operatorName", a.getOperatorName());
            out.add(row);
        }
        return out;
    }

    private String buildCertStatusReport(SignCertVO cert) {
        StringBuilder sb = new StringBuilder();
        sb.append("证书状态材料\n");
        sb.append("================\n");
        sb.append("证书编号：").append(nullToEmpty(cert.getCertNo())).append('\n');
        sb.append("持有人：").append(nullToEmpty(cert.getEmpName()))
                .append(cert.getEmpCode() == null ? "" : "（工号 " + cert.getEmpCode() + "）")
                .append(cert.getDeptName() == null ? "" : " · " + cert.getDeptName()).append('\n');
        sb.append("密钥算法：").append(nullToEmpty(cert.getKeyAlgo())).append('\n');
        sb.append("公钥指纹：").append(nullToEmpty(cert.getKeyFingerprint())).append('\n');
        sb.append("CA 序列号：").append(nullToEmpty(cert.getCaSerial())).append('\n');
        sb.append("主体 DN：").append(nullToEmpty(cert.getCaSubjectDn())).append('\n');
        sb.append("签发方式：").append(nullToEmpty(cert.getIssuedModeText())).append('\n');
        sb.append("状态：").append(nullToEmpty(cert.getCertStatusText())).append('\n');
        sb.append("有效期：").append(str(cert.getValidFrom())).append(" ~ ").append(str(cert.getValidTo())).append('\n');
        sb.append("吊销原因：").append(nullToEmpty(cert.getRevokeReason())).append('\n');
        sb.append("吊销时间：").append(str(cert.getRevokeTime())).append('\n');
        sb.append("吊销操作人：").append(nullToEmpty(cert.getRevokeByName())).append('\n');
        return sb.toString();
    }

    private String buildChainReport(SignCertChainCheckVO c) {
        StringBuilder sb = new StringBuilder();
        sb.append("证书链校验报告\n");
        sb.append("================\n");
        sb.append("链是否留存：").append(Boolean.TRUE.equals(c.getChainPresent()) ? "是" : "否").append('\n');
        sb.append("链是否自洽：").append(Boolean.TRUE.equals(c.getChainValid()) ? "是" : "否").append('\n');
        sb.append("结论：").append(nullToEmpty(c.getMessage())).append('\n');
        return sb.toString();
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            throw new BusinessException("信任包清单序列化失败：" + e.getMessage());
        }
    }

    private String str(LocalDateTime time) {
        return time == null ? null : time.toString();
    }

    private String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
