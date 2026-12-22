package com.his.clinical.service.impl;


import com.his.spi.vo.SignSubject;
import com.his.spi.vo.SignVerifyVO;
import com.his.spi.vo.SignatureVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.constant.DictTypeConst;
import com.his.common.enums.*;
import com.his.common.exception.BusinessException;
import com.his.common.util.DateFormats;
import com.his.common.util.NumUtil;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.spi.dto.SignCommandDTO;
import com.his.spi.service.DictCacheService;
import com.his.spi.service.SignCertFacadeService;
import com.his.spi.vo.SignCertBriefVO;
import com.his.spi.vo.SignCertCountVO;
import com.his.clinical.dto.SignaturePageQueryDTO;
import com.his.clinical.entity.BizEmrSignature;
import com.his.clinical.mapper.BizEmrSignatureMapper;
import com.his.clinical.service.*;
import com.his.clinical.vo.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import cn.hutool.json.JSONUtil;
import com.his.common.entity.CurrentUser;
import com.his.common.utils.UserUtils;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.SignCoverageService;
import com.his.spi.service.SignableContentService;
import com.his.spi.vo.SignCertVO;

/**
 * 电子签名服务实现（his-common 通用层）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmrSignatureServiceImpl extends ServiceImpl<BizEmrSignatureMapper, BizEmrSignature> implements EmrSignatureService {

    private static final String SIGN_NO_PREFIX = "SIG";
    private static final int MAX_RETRY = 3;

    private final BizEmrSignatureMapper bizEmrSignatureMapper;

    private final SignCertFacadeService signCertFacadeService;

    private final DictCacheService dictCacheService;

    private final SignatureStoreService signatureStoreService;

    private final RedisSequenceService redisSequenceService;

    private final List<SignableContentService> providers;

    private final List<SignCoverageService> coverageProviders;


    /**
     * 支持 "yyyy-MM-dd" 与 "yyyy-MM-dd HH:mm:ss"；只给日期时，起始补 00:00:00、结束补 23:59:59
     */
    private static LocalDateTime parseTime(String s, boolean endOfDay) {
        if (!TextUtil.hasText(s)) {
            return null;
        }
        String v = s.trim();
        try {
            if (v.length() == 10) {
                LocalDate d = LocalDate.parse(v);
                return endOfDay ? TimeUtil.dayEnd(d) : TimeUtil.dayStart(d);
            }
            String norm = v.replace('T', ' ');
            if (norm.length() == 16) {
                norm = norm + ":00";
            }
            return LocalDateTime.parse(norm.replace(' ', 'T'));
        } catch (Exception e) {
            throw new BusinessException("时间格式不正确（应为 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss）：" + s);
        }
    }

    private static String shortDigest(String digest) {
        return digest == null ? null : digest.substring(0, Math.min(16, digest.length()));
    }

    @Override
    public SignatureVO sign(SignCommandDTO cmd) {
        validateCommand(cmd);
        SignSceneEnum scene = SignSceneEnum.fromCode(cmd.getSignScene());
        if (scene == null) {
            throw new BusinessException("签名场景取值不合法：" + cmd.getSignScene());
        }
        SignBizTypeEnum bizType = SignBizTypeEnum.fromCode(cmd.getBizType());
        SignableContentService provider = providerOf(cmd.getBizType());

        SignSubject subject = provider.load(cmd.getBizId());
        if (subject == null) {
            throw new BusinessException("签名对象不存在（" + bizType.getLabel() + " id=" + cmd.getBizId() + "）");
        }
        String block = provider.blockReason(subject, scene);
        if (TextUtil.hasText(block)) {
            throw new BusinessException(block);
        }

        SignCertBriefVO cert = signCertFacadeService.ensureActiveCert(cmd.getSignerId(), cmd.getSignerName(),
                cmd.getSignerDeptId(), cmd.getSignerDeptName());

        for (int attempt = 1; attempt <= MAX_RETRY; attempt++) {
            BizEmrSignature entity = buildSignature(cmd, scene, subject, cert);
            try {
                signatureStoreService.insertAndAnchor(entity, provider, scene, cert);
                log.info("签名成功 signNo={} {} id={} 场景={} 签名人={} 证书={} 摘要={}",
                        entity.getSignNo(), bizType.getLabel(), subject.bizId(), scene.getLabel(),
                        entity.getSignerName(), entity.getCertNo(), shortDigest(entity.getContentDigest()));
                return toVO(entity, true);
            } catch (DuplicateKeyException e) {
                if (attempt == MAX_RETRY) {
                    throw new BusinessException("签名流水号连续冲突 " + MAX_RETRY + " 次（"
                            + entity.getSignNo() + "），请稍后重试");
                }
                log.warn("签名流水号冲突，重试第 {} 次：{}", attempt, entity.getSignNo());
            }
        }
        throw new BusinessException("签名失败");
    }

    // 查询
    private BizEmrSignature buildSignature(SignCommandDTO cmd, SignSceneEnum scene, SignSubject subject,
                                           SignCertBriefVO cert) {
        BizEmrSignature prev = bizEmrSignatureMapper.selectLastByBiz(cmd.getBizType(), cmd.getBizId());
        String prevDigest = prev == null ? null : prev.getContentDigest();

        String content = subject.contentWithPrev(prevDigest);
        String digest = signCertFacadeService.sha256Hex(content);
        // 软签：PIN 校验与私钥使用都在签名域内完成，这里只拿签名值。
        // 过程签（报告书写/申请开立）不弹 PIN：凭登录态签，避免每写一份都被弹框卡住；
        // 责任签（提交/归档/校对/开方/审方/审核/签发/审批）必须本人确认，走 PIN 或免输入窗口。
        String signValue = scene.isPinRequired()
                ? signCertFacadeService.signWithCert(cert.getId(), content, cmd.getPin())
                : signCertFacadeService.signWithCertNoConfirm(cert.getId(), content);
        LocalDateTime now = TimeUtil.nowSeconds();

        BizEmrSignature e = new BizEmrSignature();
        e.setSignNo(nextSignNo());
        e.setBizType(cmd.getBizType());
        e.setBizId(cmd.getBizId());
        e.setBizNo(subject.bizNo());
        e.setPatientId(subject.patientId());
        e.setPatientName(subject.patientName());
        e.setDeptId(subject.deptId());
        e.setDeptName(subject.deptName());
        e.setSignScene(scene.getCode());
        e.setChainNo(bizEmrSignatureMapper.countByBiz(cmd.getBizType(), cmd.getBizId()) + 1);
        e.setPrevSignId(prev == null ? null : prev.getId());
        e.setPrevDigest(prevDigest);
        e.setSignerId(cmd.getSignerId());
        e.setSignerName(TextUtil.hasText(cmd.getSignerName()) ? cmd.getSignerName() : String.valueOf(cmd.getSignerId()));
        e.setSignerDeptId(cmd.getSignerDeptId());
        e.setSignerDeptName(cmd.getSignerDeptName());
        e.setSignerTitle(cmd.getSignerTitle());
        e.setCertId(cert.getId());
        e.setCertNo(cert.getCertNo());
        e.setDigestAlgo(cert.getDigestAlgo());
        e.setSignAlgo(cert.getSignAlgo());
        e.setContentDigest(digest);
        e.setSignValue(signValue);
        e.setContentSnapshot(content);
        e.setSignedTime(now);

        // 签名时间一律取本机时钟
        e.setTimeSource(TimeSourceEnum.LOCAL.getCode());
        e.setSignStatus(SignStatusEnum.VALID.getCode());
        e.setVerifyStatus(SignVerifyStatusEnum.UNCHECKED.getCode());
        e.setVerifyCount(0);
        e.setClientIp(cmd.getClientIp());
        e.setRemark(cmd.getRemark());
        return e;
    }

    @Override
    public SignVerifyVO verify(Long signId) {
        // C-非 web 入参：EmrSignatureService.verify 是能力层对外 API，标量形参 Long 无 DTO 承载注解（现由 SignatureController 转调，其他模块 service 可直接调），Bean Validation 不覆盖，保留
        if (signId == null) {
            throw new BusinessException("签名ID不能为空");
        }
        BizEmrSignature sig = bizEmrSignatureMapper.selectById(signId);
        if (sig == null) {
            throw new BusinessException("签名记录不存在");
        }
        return doVerify(sig);
    }

    private SignVerifyVO doVerify(BizEmrSignature sig) {
        SignVerifyVO vo = new SignVerifyVO();
        vo.setSignId(sig.getId());
        vo.setSignNo(sig.getSignNo());
        vo.setBizType(sig.getBizType());
        vo.setBizTypeText(SignBizTypeEnum.getLabel(sig.getBizType()));
        vo.setBizId(sig.getBizId());
        vo.setBizNo(sig.getBizNo());
        vo.setPatientName(sig.getPatientName());
        vo.setSignScene(sig.getSignScene());
        vo.setSignSceneText(SignSceneEnum.getLabel(sig.getSignScene()));
        vo.setChainNo(sig.getChainNo());
        vo.setSignerName(sig.getSignerName());
        vo.setSignerDeptName(sig.getSignerDeptName());
        vo.setCertNo(sig.getCertNo());
        vo.setSignedTime(sig.getSignedTime());
        vo.setTimeSource(sig.getTimeSource());
        vo.setTimeSourceText(TimeSourceEnum.getLabel(sig.getTimeSource()));
        vo.setSignStatus(sig.getSignStatus());
        vo.setSignStatusText(SignStatusEnum.getLabel(sig.getSignStatus()));
        vo.setDigestAtSign(sig.getContentDigest());
        vo.setCheckedAt(TimeUtil.nowSeconds());

        // 断言一：签名值本身（用签名时留存的内容快照，不用当前内容）
        SignCertBriefVO cert = sig.getCertId() == null ? null : signCertFacadeService.getCertById(sig.getCertId());
        boolean signatureValid;
        String signFailReason = null;
        if (cert == null) {
            signatureValid = false;
            signFailReason = "签名所用证书（certId=" + sig.getCertId() + "）不存在，无法校验签名值";
        } else if (!TextUtil.hasText(sig.getContentSnapshot())) {
            signatureValid = false;
            signFailReason = "该签名未留存被签内容快照（历史数据），无法校验签名值";
        } else {
            try {
                signatureValid = signCertFacadeService.verifySignValue(cert.getPublicKey(), sig.getContentSnapshot(), sig.getSignValue());
            } catch (Exception e) {
                signatureValid = false;
                signFailReason = "验签执行异常：" + e.getMessage();
            }
        }
        vo.setSignatureValid(signatureValid);

        // 断言二：当前业务内容是否仍与签名时一致
        boolean contentMatched = false;
        String digestNow = null;
        String objectMissing = null;
        SignableContentService provider = findProvider(sig.getBizType());
        if (provider == null) {
            objectMissing = "签名对象类型「" + SignBizTypeEnum.getLabel(sig.getBizType())
                    + "」在当前部署里没有内容提供者（可能是模块未加载），无法比对内容";
        } else {
            SignSubject now = provider.load(sig.getBizId());
            if (now == null) {
                objectMissing = "签名对象已不存在（可能已被删除），无法比对内容";
            } else {
                digestNow = now.digestWithPrev(sig.getPrevDigest());
                contentMatched = digestNow.equals(sig.getContentDigest());
            }
        }
        vo.setContentMatched(contentMatched);
        vo.setDigestNow(digestNow);

        // 结论
        boolean invalidated = Objects.equals(SignStatusEnum.INVALID.getCode(), sig.getSignStatus());
        int level;
        String conclusion;
        if (!signatureValid) {
            level = 3;
            conclusion = "签名值校验失败：" + (signFailReason != null ? signFailReason
                    : "用证书 " + sig.getCertNo() + " 的公钥无法验通该签名值（签名值或公钥被替换）");
        } else if (objectMissing != null) {
            level = 2;
            conclusion = "签名值有效，但" + objectMissing + "；内容一致性**无法判定**（不能算通过）";
        } else if (!contentMatched) {
            level = 2;
            conclusion = "签名值有效，但内容已变更：当前内容摘要与签名时不一致（签名后被修改过）";
        } else if (invalidated) {
            level = 1;
            conclusion = "签名值与内容均无误，但该签名已被作废（原因：" + sig.getInvalidReason() + "），不作为有效签名";
        } else {
            level = 1;
            conclusion = "验签通过：签名值有效，且内容自签名后未发生变更";
        }
        vo.setConclusion(conclusion);
        vo.setConclusionLevel(level);

        // 落地核查结果（两个断言同时成立才算"验签通过"）
        try {
            signatureStoreService.updateVerifyResult(sig.getId(),
                    signatureValid && contentMatched ? SignVerifyStatusEnum.PASSED.getCode()
                            : SignVerifyStatusEnum.FAILED.getCode(),
                    vo.getCheckedAt());
        } catch (Exception ex) {
            // 核查结果写不进去不能吞掉——否则页面刚显示"验签失败"，列表里那条却还是"未校验"
            log.error("验签结果回写失败 signNo={}：{}", sig.getSignNo(), ex.getMessage());
            throw new BusinessException("验签已完成但结果回写失败：" + ex.getMessage()
                    + "（请重试；若持续失败请检查 biz_emr_signature 是否可写）");
        }
        return vo;
    }

    @Override
    public List<SignVerifyVO> verifyByBiz(Integer bizType, Long bizId) {
        // C-非 web 入参：标量形参的跨模块能力 API（SignatureController 转调，其他 service 可直接调），不经 HTTP 参数绑定，Bean Validation 不覆盖，保留
        if (bizType == null || bizId == null) {
            throw new BusinessException("签名对象类型与对象ID不能为空");
        }
        List<SignVerifyVO> list = new ArrayList<>();
        for (BizEmrSignature sig : signaturesOf(bizType, bizId)) {
            list.add(doVerify(sig));
        }
        return list;
    }

    @Override
    public SignatureVO invalidate(Long signId, String reason, Long operatorId, String operatorName) {
        // C-非 web 入参：SignatureCenterServiceImpl 转发 + InpatientOrderServiceImpl 等内部流程直接调用（标量与 reason 均非 HTTP 绑定），
        // Bean Validation 不覆盖，保留
        if (signId == null) {
            throw new BusinessException("签名ID不能为空");
        }
        if (!TextUtil.hasText(reason)) {
            throw new BusinessException("作废原因必填（作废会解除病历的内容锁定，必须写明依据）");
        }
        BizEmrSignature sig = bizEmrSignatureMapper.selectById(signId);
        if (sig == null) {
            throw new BusinessException("签名记录不存在");
        }
        if (Objects.equals(SignStatusEnum.INVALID.getCode(), sig.getSignStatus())) {
            throw new BusinessException("签名 " + sig.getSignNo() + " 已作废，不能重复作废");
        }
        LocalDateTime now = TimeUtil.nowSeconds();
        signatureStoreService.updateInvalidate(signId, reason, now, operatorId, operatorName);

        SignableContentService provider = findProvider(sig.getBizType());
        if (provider != null) {
            try {
                provider.revokeSignAnchor(sig.getBizId(), signId);
            } catch (Exception e) {
                // 锚点回写失败必须暴露：否则病历还显示"已签名"，但签名已经作废了
                log.error("签名作废后回写业务锚点失败 signNo={}：{}", sig.getSignNo(), e.getMessage());
                throw new BusinessException("签名已作废，但回写业务锚点失败：" + e.getMessage()
                        + "（该对象的签名状态可能与实际不符，请立即排查）");
            }
        }
        log.info("作废签名 signNo={} 对象={}:{} 原因={} 操作人={}",
                sig.getSignNo(), SignBizTypeEnum.getLabel(sig.getBizType()), sig.getBizId(), reason, operatorName);

        BizEmrSignature after = bizEmrSignatureMapper.selectById(signId);
        return toVO(after, true);
    }

    @Override
    public SignatureVO getById(Long id) {
        BizEmrSignature sig = bizEmrSignatureMapper.selectById(id);
        if (sig == null) {
            throw new BusinessException("签名记录不存在");
        }
        return toVO(sig, true);
    }

    // 私有辅助

    @Override
    public IPage<SignatureVO> listPage(SignaturePageQueryDTO q) {
        LambdaQueryWrapper<BizEmrSignature> w = new LambdaQueryWrapper<>();
        w.eq(q.getBizType() != null, BizEmrSignature::getBizType, q.getBizType());
        w.eq(q.getBizId() != null, BizEmrSignature::getBizId, q.getBizId());
        w.like(TextUtil.hasText(q.getBizNo()), BizEmrSignature::getBizNo, q.getBizNo());
        w.eq(q.getSignerId() != null, BizEmrSignature::getSignerId, q.getSignerId());
        w.eq(q.getSignScene() != null, BizEmrSignature::getSignScene, q.getSignScene());
        w.eq(q.getSignStatus() != null, BizEmrSignature::getSignStatus, q.getSignStatus());
        w.eq(q.getVerifyStatus() != null, BizEmrSignature::getVerifyStatus, q.getVerifyStatus());
        w.eq(q.getTimeSource() != null, BizEmrSignature::getTimeSource, q.getTimeSource());
        LocalDateTime begin = parseTime(q.getBeginTime(), false);
        LocalDateTime end = parseTime(q.getEndTime(), true);
        w.ge(begin != null, BizEmrSignature::getSignedTime, begin);
        w.le(end != null, BizEmrSignature::getSignedTime, end);
        if (TextUtil.hasText(q.getKeyword())) {
            String kw = q.getKeyword().trim();
            w.and(x -> x.like(BizEmrSignature::getSignerName, kw)
                    .or().like(BizEmrSignature::getPatientName, kw)
                    .or().like(BizEmrSignature::getBizNo, kw)
                    .or().like(BizEmrSignature::getSignNo, kw));
        }
        w.orderByDesc(BizEmrSignature::getSignedTime).orderByDesc(BizEmrSignature::getId);

        IPage<BizEmrSignature> page = bizEmrSignatureMapper.selectPage(
                new Page<>(q.getPageNum(), q.getPageSize()), w);
        Page<SignatureVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        List<SignatureVO> rows = new ArrayList<>(page.getRecords().size());
        for (BizEmrSignature s : page.getRecords()) {
            rows.add(toVO(s, false));
        }
        result.setRecords(rows);
        return result;
    }

    @Override
    public List<SignatureVO> listByBiz(Integer bizType, Long bizId) {
        List<SignatureVO> list = new ArrayList<>();
        for (BizEmrSignature s : signaturesOf(bizType, bizId)) {
            list.add(toVO(s, false));
        }
        return list;
    }

    @Override
    public ObjectSignatureVO objectStatus(Integer bizType, Long bizId) {
        SignBizTypeEnum t = SignBizTypeEnum.fromCode(bizType);
        if (t == null) {
            throw new BusinessException("未知的签名对象类型：" + bizType);
        }
        ObjectSignatureVO vo = new ObjectSignatureVO();
        vo.setBizType(bizType);
        vo.setBizTypeText(t.getLabel());
        vo.setBizId(bizId);

        SignableContentService provider = findProvider(bizType);
        if (provider != null) {
            SignSubject s = provider.load(bizId);
            if (s == null) {
                throw new BusinessException("签名对象不存在（" + t.getLabel() + " id=" + bizId + "）");
            }
            vo.setBizNo(s.bizNo());
            vo.setPatientName(s.patientName());
            vo.setBizStatus(s.bizStatus());
            vo.setBizStatusText(s.bizStatusText());
            vo.setCanSign(true);
            vo.setBlockReason(provider.blockReason(s, SignSceneEnum.MAKEUP));
            vo.setCanSign(!TextUtil.hasText(vo.getBlockReason()));
        } else {
            vo.setCanSign(false);
            vo.setBlockReason("该对象类型在当前部署里没有内容提供者，无法签名（仅能查看历史签名）");
        }

        BizEmrSignature current = bizEmrSignatureMapper.selectCurrentByBiz(bizType, bizId);
        if (current != null) {
            vo.setCurrentSignId(current.getId());
            vo.setCurrentSignNo(current.getSignNo());
            vo.setLastSignedTime(current.getSignedTime());
            vo.setObjectSignStatus(ObjectSignStatusEnum.SIGNED.getCode());
            vo.setObjectSignStatusText(ObjectSignStatusEnum.SIGNED.getLabel());
        } else {
            BizEmrSignature last = bizEmrSignatureMapper.selectLastByBiz(bizType, bizId);
            if (last != null && Objects.equals(SignStatusEnum.INVALID.getCode(), last.getSignStatus())) {
                vo.setLastSignedTime(last.getSignedTime());
                vo.setObjectSignStatus(ObjectSignStatusEnum.INVALIDATED.getCode());
                vo.setObjectSignStatusText(ObjectSignStatusEnum.INVALIDATED.getLabel());
            } else {
                vo.setObjectSignStatus(ObjectSignStatusEnum.UNSIGNED.getCode());
                vo.setObjectSignStatusText(ObjectSignStatusEnum.UNSIGNED.getLabel());
            }
        }
        vo.setChain(listByBiz(bizType, bizId));
        return vo;
    }

    @Override
    public SignatureSummaryVO summary() {
        SignatureSummaryVO vo = new SignatureSummaryVO();

        // 一条分组聚合出全局档位 + 业务类型清单 + 当日新增 + 最后签名时间：
        // 原来这四件事各打一条 SQL，其中 DISTINCT biz_type 走全表 + filesort（实测 611ms）
        List<SignatureBizTypeStatVO> typeStats = bizEmrSignatureMapper.selectSummaryByBizType(TimeUtil.dayStart(LocalDate.now()));
        long totalSign = 0L;
        long validSign = 0L;
        long invalidSign = 0L;
        long verifyUnchecked = 0L;
        long verifyFailed = 0L;
        long todaySign = 0L;
        LocalDateTime lastSignTime = null;
        StringBuilder tb = new StringBuilder();
        for (SignatureBizTypeStatVO stat : typeStats) {
            totalSign += NumUtil.orZero(stat.getTotal());
            validSign += NumUtil.orZero(stat.getValid());
            invalidSign += NumUtil.orZero(stat.getInvalid());
            verifyUnchecked += NumUtil.orZero(stat.getUnchecked());
            verifyFailed += NumUtil.orZero(stat.getFailed());
            todaySign += NumUtil.orZero(stat.getTodayCount());
            if (stat.getLastSignedTime() != null && (lastSignTime == null || stat.getLastSignedTime().isAfter(lastSignTime))) {
                lastSignTime = stat.getLastSignedTime();
            }
            if (tb.length() > 0) {
                tb.append(" / ");
            }
            tb.append(SignBizTypeEnum.getLabel(stat.getBizType()));
        }
        vo.setTotalSign(totalSign);
        vo.setValidSign(validSign);
        vo.setInvalidSign(invalidSign);
        vo.setVerifyUnchecked(verifyUnchecked);
        vo.setVerifyFailed(verifyFailed);
        vo.setTodaySign(todaySign);
        vo.setLastSignTime(lastSignTime);
        vo.setBizTypeCount(typeStats.size());
        vo.setBizTypeTexts(tb.toString());

        // 证书计数一次聚合取回（原来总张数/有效/吊销/自动签发/持证员工各打一条，且持证员工是全表入内存去重）
        SignCertCountVO certCounts = signCertFacadeService.countSnapshot();
        vo.setCertTotal(NumUtil.orZero(certCounts.getTotal()));
        vo.setCertActive(NumUtil.orZero(certCounts.getActive()));
        vo.setCertRevoked(NumUtil.orZero(certCounts.getRevoked()));
        vo.setCertAutoIssued(NumUtil.orZero(certCounts.getAutoIssued()));
        vo.setCertEmployeeCount(NumUtil.orZero(certCounts.getActiveEmployees()));

        // 覆盖率：按业务类型分别统计，分母为 0 时显示"—"（不显示 0%，也不显示 100%）
        List<SignatureSummaryVO.Coverage> coverages = new ArrayList<>();
        for (SignCoverageService p : coverageProviders) {
            SignCoverageService.SignCoverage c = p.coverage();
            SignatureSummaryVO.Coverage row = new SignatureSummaryVO.Coverage();
            row.setBizType(c.bizType());
            row.setBizTypeText(c.bizTypeText());
            row.setTotal(c.total());
            row.setSigned(c.signed());
            row.setPendingSign(c.pendingSign());
            row.setInvalidated(c.invalidated());
            row.setSignedRateText(c.total() <= 0 ? "—（该类型还没有可统计的对象）"
                    : String.format("%.1f%%", c.signed() * 100.0 / c.total()));
            coverages.add(row);
        }
        coverages.sort(Comparator.comparing(SignatureSummaryVO.Coverage::getBizType));
        vo.setCoverages(coverages);

        vo.setCertTrustNote("签名证书由 csssl 认证中心 CA 签发，信任根为院内 CA；"
                + "私钥在院内集中托管（经 PBKDF2+AES-GCM 加密存储，不出 HIS）。"
                + "⚠️ 集中托管不满足《电子签名法》第十三条「签名制作数据属于签名人专有、签署时仅由签名人控制」——"
                + "持有主口令的技术人员具备代签能力，故本方案属**一般电子签名**而非可靠电子签名；"
                + "要取得可靠电子签名效力，须改为 UKey / 手机密码机等签名人专有设备持有私钥。");
        List<String> notes = new ArrayList<>();
        notes.add("签名是留痕动作：同一对象可以有多次签名，历史签名永不删除，作废只追加作废信息。");
        notes.add("「未签名」与「签名已失效」是两种不同的事实，页面分开统计，不互相回落。");
        notes.add("存量文书（签名能力上线前归档）一律记为未签名，**不补签**——补签等于伪造证据。");
        notes.add("证书签发由 CA 认证中心（csssl）承担，HIS 只做私钥托管与签名留痕；"
                + "CA 只持有公钥与 CA 私钥，永远不接触医生私钥——签发方一旦能代签，证书即失去中立性。");
        vo.setNotes(notes);
        return vo;
    }


    // C-非 web 入参：SignCommandDTO 由 EmrServiceImpl/PrescriptionServiceImpl/SignatureCenterServiceImpl(system)、InpatientRecordServiceImpl/InpatientOrderServiceImpl/InpatientLeaveServiceImpl/CriticalNoticeServiceImpl(his-patient)、RadiologyReportServiceImpl/MedicalTechServiceImpl/EcgServiceImpl(his-medicaltech) 现场构造并直调，Bean Validation 不覆盖，保留
    private void validateCommand(SignCommandDTO cmd) {
        if (cmd == null) {
            throw new BusinessException("签名入参不能为空");
        }
        if (cmd.getBizType() == null) {
            throw new BusinessException("签名对象类型不能为空");
        }
        if (cmd.getBizId() == null) {
            throw new BusinessException("签名对象ID不能为空");
        }
        if (SignBizTypeEnum.fromCode(cmd.getBizType()) == null) {
            throw new BusinessException("未知的签名对象类型：" + cmd.getBizType());
        }
        if (cmd.getSignerId() == null) {
            throw new BusinessException("签名人不能为空（未取到当前登录用户的员工ID）");
        }
    }

    @Override
    public SignEvidencePackageVO exportEvidencePackage(Long signId) {
        if (signId == null) {
            throw new BusinessException("签名ID不能为空");
        }
        BizEmrSignature sig = bizEmrSignatureMapper.selectById(signId);
        if (sig == null) {
            throw new BusinessException("签名记录不存在");
        }

        // 本次核验：双断言独立结论，写进证据包验签报告（同时回写库里的最近核验状态）
        SignVerifyVO verify = doVerify(sig);
        // 证书详情：公钥/叶子证书/链/指纹；历史证书行可能已不存在
        SignCertVO cert = sig.getCertId() == null ? null : signCertFacadeService.getCertDetail(sig.getCertId());

        Map<String, Object> manifest = buildEvidenceManifest(sig, cert, verify);

        Map<String, String> entries = new LinkedHashMap<>();
        entries.put("manifest.json", JSONUtil.toJsonStr(manifest));
        entries.put("content-snapshot.txt", TextUtil.hasText(sig.getContentSnapshot())
                ? sig.getContentSnapshot() : "本条签名未留存内容快照");
        entries.put("signature-value.base64.txt", nullToEmpty(sig.getSignValue()));
        entries.put("public-key.pem", cert == null ? "" : nullToEmpty(cert.getPublicKey()));
        entries.put("certificate-leaf.pem", cert == null ? "" : nullToEmpty(cert.getCertPem()));
        entries.put("certificate-chain.pem", cert == null ? "" : nullToEmpty(cert.getChainPem()));
        entries.put("verify-report.txt", buildVerifyReport(sig, verify));

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(bos, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, String> e : entries.entrySet()) {
                zos.putNextEntry(new ZipEntry(e.getKey()));
                zos.write(e.getValue().getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();
            }
        } catch (Exception e) {
            log.error("证据包打包失败 signNo={}", sig.getSignNo(), e);
            throw new BusinessException("证据包打包失败：" + e.getMessage());
        }
        return new SignEvidencePackageVO("evidence-" + sig.getSignNo() + ".zip", bos.toByteArray());
    }

    /**
     * 证据清单 manifest：结构化元信息，供第三方解析与归档
     */
    private Map<String, Object> buildEvidenceManifest(BizEmrSignature sig, SignCertVO cert, SignVerifyVO verify) {
        Map<String, Object> m = new LinkedHashMap<>();
        CurrentUser current = UserUtils.getCurrentUser();
        String operator = current == null ? null
                : (TextUtil.hasText(current.getRealName()) ? current.getRealName() : current.getUsername());
        m.put("exportTime", TimeUtil.nowSeconds().toString());
        m.put("exportOperator", operator);

        Map<String, Object> signature = new LinkedHashMap<>();
        signature.put("signNo", sig.getSignNo());
        signature.put("bizType", sig.getBizType());
        signature.put("bizTypeText", SignBizTypeEnum.getLabel(sig.getBizType()));
        signature.put("bizId", sig.getBizId());
        signature.put("bizNo", sig.getBizNo());
        signature.put("patientName", sig.getPatientName());
        signature.put("signScene", sig.getSignScene());
        signature.put("signSceneText", SignSceneEnum.getLabel(sig.getSignScene()));
        signature.put("chainNo", sig.getChainNo());
        m.put("signature", signature);

        Map<String, Object> signer = new LinkedHashMap<>();
        signer.put("signerId", sig.getSignerId());
        signer.put("signerName", sig.getSignerName());
        signer.put("signerDeptName", sig.getSignerDeptName());
        signer.put("signerTitle", sig.getSignerTitle());
        m.put("signer", signer);

        Map<String, Object> certInfo = new LinkedHashMap<>();
        if (cert != null) {
            certInfo.put("certId", cert.getId());
            certInfo.put("certNo", cert.getCertNo());
            certInfo.put("keyFingerprint", cert.getKeyFingerprint());
            certInfo.put("caSerial", cert.getCaSerial());
            certInfo.put("caSubjectDn", cert.getCaSubjectDn());
            certInfo.put("validFrom", cert.getValidFrom() == null ? null : cert.getValidFrom().toString());
            certInfo.put("validTo", cert.getValidTo() == null ? null : cert.getValidTo().toString());
            certInfo.put("issuedModeText", cert.getIssuedModeText());
            certInfo.put("hasLeafCert", TextUtil.hasText(cert.getCertPem()));
            certInfo.put("hasChainCert", TextUtil.hasText(cert.getChainPem()));
        } else {
            certInfo.put("certMissing", true);
        }
        m.put("certificate", certInfo);

        Map<String, Object> algorithm = new LinkedHashMap<>();
        algorithm.put("signAlgo", sig.getSignAlgo());
        algorithm.put("digestAlgo", sig.getDigestAlgo());
        m.put("algorithm", algorithm);

        Map<String, Object> content = new LinkedHashMap<>();
        content.put("contentDigest", sig.getContentDigest());
        content.put("hasSnapshot", TextUtil.hasText(sig.getContentSnapshot()));
        m.put("content", content);

        Map<String, Object> time = new LinkedHashMap<>();
        time.put("signedTime", sig.getSignedTime() == null ? null : sig.getSignedTime().toString());
        time.put("timeSource", sig.getTimeSource());
        time.put("timeSourceText", TimeSourceEnum.getLabel(sig.getTimeSource()));
        m.put("time", time);

        Map<String, Object> status = new LinkedHashMap<>();
        status.put("signStatus", sig.getSignStatus());
        status.put("signStatusText", SignStatusEnum.getLabel(sig.getSignStatus()));
        status.put("verifyStatus", sig.getVerifyStatus());
        status.put("verifyStatusText", SignVerifyStatusEnum.getLabel(sig.getVerifyStatus()));
        status.put("verifyTime", sig.getVerifyTime() == null ? null : sig.getVerifyTime().toString());
        status.put("verifyCount", sig.getVerifyCount());
        status.put("invalidReason", sig.getInvalidReason());
        status.put("invalidTime", sig.getInvalidTime() == null ? null : sig.getInvalidTime().toString());
        status.put("invalidByName", sig.getInvalidByName());
        m.put("status", status);

        Map<String, Object> verifyReport = new LinkedHashMap<>();
        verifyReport.put("conclusion", verify.getConclusion());
        verifyReport.put("conclusionLevel", verify.getConclusionLevel());
        verifyReport.put("signatureValid", verify.getSignatureValid());
        verifyReport.put("contentMatched", verify.getContentMatched());
        verifyReport.put("digestAtSign", verify.getDigestAtSign());
        verifyReport.put("digestNow", verify.getDigestNow());
        verifyReport.put("checkedAt", verify.getCheckedAt() == null ? null : verify.getCheckedAt().toString());
        m.put("verifyReport", verifyReport);
        return m;
    }

    private String buildVerifyReport(BizEmrSignature sig, SignVerifyVO v) {
        StringBuilder sb = new StringBuilder();
        sb.append("签名证据核验报告\n");
        sb.append("================\n");
        sb.append("签名编号：").append(sig.getSignNo()).append('\n');
        sb.append("对象：").append(SignBizTypeEnum.getLabel(sig.getBizType())).append(" · ").append(sig.getBizNo()).append('\n');
        sb.append("签名人：").append(sig.getSignerName()).append('\n');
        sb.append("签名时刻：").append(sig.getSignedTime()).append('\n');
        sb.append("核查时刻：").append(v.getCheckedAt()).append('\n');
        sb.append('\n');
        sb.append("结论：").append(v.getConclusion()).append('\n');
        sb.append('\n');
        sb.append("① 签名值校验：").append(Boolean.TRUE.equals(v.getSignatureValid()) ? "通过" : "不通过").append('\n');
        sb.append("   用证书公钥验签名值；不通过 = 证据本身被换过。\n");
        sb.append("② 内容比对：").append(Boolean.TRUE.equals(v.getContentMatched()) ? "一致" : "已变更").append('\n');
        sb.append("   重算当前内容摘要与签名时摘要比对；不一致 = 签名后内容被改过。\n");
        sb.append('\n');
        sb.append("签名时摘要：").append(v.getDigestAtSign()).append('\n');
        sb.append("当前重算：").append(v.getDigestNow()).append('\n');
        return sb.toString();
    }

    private String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    private List<BizEmrSignature> signaturesOf(Integer bizType, Long bizId) {
        return bizEmrSignatureMapper.selectList(new LambdaQueryWrapper<BizEmrSignature>()
                .eq(BizEmrSignature::getBizType, bizType)
                .eq(BizEmrSignature::getBizId, bizId)
                .orderByAsc(BizEmrSignature::getChainNo)
                .orderByAsc(BizEmrSignature::getId));
    }

    private SignableContentService providerOf(Integer bizType) {
        SignableContentService p = findProvider(bizType);
        if (p == null) {
            throw new BusinessException("签名对象类型「" + SignBizTypeEnum.getLabel(bizType)
                    + "」尚未接入签名能力（未找到内容提供者）；请确认对应业务模块已加载");
        }
        return p;
    }

    private SignableContentService findProvider(Integer bizType) {
        SignBizTypeEnum t = SignBizTypeEnum.fromCode(bizType);
        if (t == null) {
            return null;
        }
        for (SignableContentService p : providers) {
            if (p.bizType() == t) {
                return p;
            }
        }
        return null;
    }

    private String nextSignNo() {
        String prefix = SIGN_NO_PREFIX + LocalDate.now().format(DateFormats.COMPACT_DATE);
        // 优先 Redis 原子自增（永不撞）；Redis 不可用时回落"当天已用条数 +1"。
        // 回落分支在**同一业务事务内**撞唯一索引时没法靠重试解决
        // （事务已被标记 rollback-only，重试只会得到 "Transaction silently rolled back"），
        // 所以 Redis 是正常路径，count 只是"Redis 挂了也要能签名"的兜底。
        try {
            long seq = redisSequenceService.next("SIGN");
            // Redis 当日键丢失/过期重建后会从 1 重数，与库里当天已用的 uk_sign_no 相撞：
            // 外层重试每次只消耗 3 个号，一天已用几千个号永远追不上。发现候选号已存在，
            // 就按库里当天最大号把计数器一次性抬过去（nextAbove）。
            if (isSignNoUsed(prefix, seq)) {
                seq = redisSequenceService.nextAbove("SIGN", maxUsedSeq(prefix));
            }
            return prefix + String.format("%06d", seq);
        } catch (Exception e) {
            log.warn("签名号取号失败，回落为计数方式（{}）", e.getMessage());
            return prefix + String.format("%06d", bizEmrSignatureMapper.countBySignNoPrefix(prefix) + 1);
        }
    }

    /** 候选签名号是否已被占用（sign_no 全表唯一，不滤 del_flag）。 */
    private boolean isSignNoUsed(String prefix, long seq) {
        String candidate = prefix + String.format("%06d", seq);
        Long cnt = bizEmrSignatureMapper.selectCount(new LambdaQueryWrapper<BizEmrSignature>()
                .eq(BizEmrSignature::getSignNo, candidate));
        return cnt != null && cnt > 0;
    }

    /** 当天号段已用的最大序号（无记录返回 0）。 */
    private long maxUsedSeq(String prefix) {
        String maxSignNo = bizEmrSignatureMapper.selectMaxSignNoByPrefix(prefix);
        if (!TextUtil.hasText(maxSignNo) || maxSignNo.length() <= prefix.length()) {
            return 0;
        }
        try {
            return Long.parseLong(maxSignNo.substring(prefix.length()));
        } catch (NumberFormatException e) {
            return bizEmrSignatureMapper.countBySignNoPrefix(prefix);
        }
    }

    private SignatureVO toVO(BizEmrSignature s, boolean withSnapshot) {
        SignatureVO vo = new SignatureVO();
        vo.setId(s.getId());
        vo.setSignNo(s.getSignNo());
        vo.setBizType(s.getBizType());
        vo.setBizTypeText(SignBizTypeEnum.getLabel(s.getBizType()));
        vo.setBizId(s.getBizId());
        vo.setBizNo(s.getBizNo());
        vo.setPatientId(s.getPatientId());
        vo.setPatientName(s.getPatientName());
        vo.setDeptName(s.getDeptName());
        vo.setSignScene(s.getSignScene());
        vo.setSignSceneText(SignSceneEnum.getLabel(s.getSignScene()));
        vo.setChainNo(s.getChainNo());
        vo.setPrevSignId(s.getPrevSignId());
        vo.setSignerId(s.getSignerId());
        vo.setSignerName(s.getSignerName());
        vo.setSignerDeptName(s.getSignerDeptName());
        vo.setSignerTitle(s.getSignerTitle());
        // 职称库里存的是字典码（如 201），签名证据要给医生看，翻译成「主治医师」；
        // 码值原样留在 signerTitle，审计与对账仍按码值
        vo.setSignerTitleText(TextUtil.hasText(s.getSignerTitle())
                ? dictCacheService.getDicDataLabel(DictTypeConst.HOSPITAL_TITLE, s.getSignerTitle())
                : null);
        vo.setCertId(s.getCertId());
        vo.setCertNo(s.getCertNo());
        vo.setDigestAlgo(s.getDigestAlgo());
        vo.setSignAlgo(s.getSignAlgo());
        vo.setContentDigest(s.getContentDigest());
        vo.setContentDigestShort(shortDigest(s.getContentDigest()));
        vo.setSignedTime(s.getSignedTime());
        vo.setTimeSource(s.getTimeSource());
        vo.setTimeSourceText(TimeSourceEnum.getLabel(s.getTimeSource()));
        vo.setSignStatus(s.getSignStatus());
        vo.setSignStatusText(SignStatusEnum.getLabel(s.getSignStatus()));
        vo.setVerifyStatus(s.getVerifyStatus());
        vo.setVerifyStatusText(SignVerifyStatusEnum.getLabel(s.getVerifyStatus()));
        vo.setVerifyTime(s.getVerifyTime());
        vo.setVerifyCount(s.getVerifyCount());
        vo.setInvalidReason(s.getInvalidReason());
        vo.setInvalidTime(s.getInvalidTime());
        vo.setInvalidByName(s.getInvalidByName());
        vo.setHasSnapshot(TextUtil.hasText(s.getContentSnapshot()));
        if (withSnapshot) {
            vo.setContentSnapshot(s.getContentSnapshot());
        }
        boolean invalidated = Objects.equals(SignStatusEnum.INVALID.getCode(), s.getSignStatus());
        vo.setCanVerify(true);
        vo.setCanInvalidate(!invalidated);
        if (invalidated) {
            vo.setActionHint("签名已于 " + s.getInvalidTime() + " 被 " + s.getInvalidByName()
                    + " 作废（" + s.getInvalidReason() + "），不可重复作废；仍可验签查看证据是否完好");
        } else {
            vo.setActionHint(null);
        }
        return vo;
    }
}
