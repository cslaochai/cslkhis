package com.his.patient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.CheckupAbnormalFlagEnum;
import com.his.common.enums.CheckupReportStatusEnum;
import com.his.common.enums.CheckupStatusEnum;
import com.his.common.enums.InsRecordStatusEnum;
import com.his.common.enums.LabRecordStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.common.utils.UserUtils;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.patient.dto.CheckupDTO;
import com.his.patient.entity.BizCheckupRecord;
import com.his.patient.entity.BizCheckupReport;
import com.his.patient.entity.BizCheckupResult;
import com.his.patient.mapper.BizCheckupRecordMapper;
import com.his.patient.mapper.BizCheckupReportMapper;
import com.his.patient.mapper.BizCheckupResultMapper;
import com.his.patient.service.CheckupReportPdfService;
import com.his.patient.service.CheckupReportService;
import com.his.patient.support.CheckupPublicHealthSupport;
import com.his.patient.vo.CheckupVO;
import com.his.spi.vo.ReportPdfFileVO;
import com.his.spi.service.PublicHealthFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.service.SystemFacadeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 体检报告：总检提交 → 终检签发/退回。
 *
 * <p>硬闸门都在签发这一步：医技结果未审核不签、防疫阳性未开报卡不签、总检人与终检人相同不签。
 * 草稿由系统自动建，医生只补结论与建议，不需要从空白报告开始写。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckupReportServiceImpl implements CheckupReportService {

    private static final int SUMMARY_MAX = 2000;

    private final BizCheckupReportMapper bizCheckupReportMapper;

    private final BizCheckupRecordMapper bizCheckupRecordMapper;

    private final BizCheckupResultMapper bizCheckupResultMapper;

    private final RedisSequenceService redisSequenceService;

    private final PublicHealthFacadeService publicHealthFacadeService;

    private final SystemFacadeService systemFacadeService;

    private final CheckupReportPdfService checkupReportPdfService;

    private final com.his.common.config.UploadProperties uploadProperties;

    @Override
    public BizCheckupReport getByRecordId(Long recordId) {
        if (recordId == null) {
            return null;
        }
        return bizCheckupReportMapper.selectOne(new LambdaQueryWrapper<BizCheckupReport>()
                .eq(BizCheckupReport::getRecordId, recordId)
                .eq(BizCheckupReport::getDelFlag, 0)
                .last("LIMIT 1"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BizCheckupReport ensureDraft(BizCheckupRecord record) {
        BizCheckupReport exists = getByRecordId(record.getId());
        if (exists != null) {
            return exists;
        }
        BizCheckupReport report = new BizCheckupReport();
        report.setReportNo(redisSequenceService.generateCheckupReportNo());
        report.setRecordId(record.getId());
        report.setRecordNo(record.getRecordNo());
        report.setPatientId(record.getPatientId());
        report.setPatientName(record.getPatientName());
        report.setGender(record.getGender());
        report.setAge(record.getAge());
        report.setPackageName(record.getPackageName());
        report.setCheckupDate(record.getCheckupDate());
        report.setReportStatus(CheckupReportStatusEnum.DRAFT.getCode());
        report.setVersion(1);
        report.setDelFlag(0);
        report.setCreateBy(TextUtil.trimToEmpty(record.getUpdateBy()));
        bizCheckupReportMapper.insert(report);
        return report;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean markFinishedIfComplete(BizCheckupRecord record, String operatorName) {
        if (record == null || record.getRecordStatus() == null) {
            return false;
        }
        if (record.getRecordStatus() != CheckupStatusEnum.REGISTERED.getCode()
                && record.getRecordStatus() != CheckupStatusEnum.IN_PROGRESS.getCode()) {
            // 已到待总检/已出报告的，只补草稿，不再推进状态
            if (record.getRecordStatus() == CheckupStatusEnum.FINISHED.getCode()) {
                ensureDraft(record);
            }
            return false;
        }
        long pending = countPending(record.getId());
        if (pending > 0) {
            return false;
        }
        record.setRecordStatus(CheckupStatusEnum.FINISHED.getCode());
        record.setUpdateBy(TextUtil.hasText(operatorName) ? operatorName : record.getUpdateBy());
        bizCheckupRecordMapper.updateById(record);
        ensureDraft(record);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CheckupVO.RecordVO submit(CheckupDTO.Conclusion dto) {
        CurrentUser user = requireUser();
        BizCheckupRecord record = requireRecord(dto.getRecordId());
        if (record.getRecordStatus() == CheckupStatusEnum.REPORTED.getCode()) {
            throw new BusinessException("报告已签发，不能重复总检");
        }
        long pending = countPending(record.getId());
        if (pending > 0) {
            throw new BusinessException("还有 " + pending + " 项结果未回传/未录入，不能提交总检");
        }
        if (record.getRecordStatus() != CheckupStatusEnum.FINISHED.getCode()) {
            throw new BusinessException("体检尚未完成，不能提交总检");
        }
        BizCheckupReport report = ensureDraft(record);
        Integer status = report.getReportStatus();
        if (Objects.equals(status, CheckupReportStatusEnum.PENDING_AUDIT.getCode())) {
            throw new BusinessException("报告已提交，等待终检医师审核");
        }
        if (Objects.equals(status, CheckupReportStatusEnum.ISSUED.getCode())) {
            throw new BusinessException("报告已签发，不能重复提交");
        }
        boolean reissued = Objects.equals(status, CheckupReportStatusEnum.RETURNED.getCode());
        if (reissued) {
            report.setVersion(report.getVersion() == null ? 2 : report.getVersion() + 1);
            // 退回后重出的是新版本：上一版的 PDF 与签名不再代表本次结论，先清空，签发时重新生成
            report.setPdfPath(null);
            report.setPdfHash(null);
            report.setPdfSign(null);
            report.setPdfCertId(null);
            report.setPdfSignedTime(null);
        }
        report.setConclusion(dto.getConclusion().trim());
        report.setSuggestion(TextUtil.trimToEmpty(dto.getSuggestion()));
        report.setAbnormalSummary(null);
        report.setInfectiousSummary(null);
        report.setWriteBy(user.getRealName());
        report.setWriteById(user.getEmployeeId());
        report.setWriteTime(TimeUtil.nowSeconds());
        report.setReportStatus(CheckupReportStatusEnum.PENDING_AUDIT.getCode());
        report.setAuditBy(null);
        report.setAuditById(null);
        report.setAuditTime(null);
        report.setAuditOpinion(null);
        refreshSummaries(report, listResults(record.getId()));
        bizCheckupReportMapper.updateById(report);
        if (reissued) {
            // updateById 忽略 null 字段，这里显式把上一版 PDF 元数据置空
            bizCheckupReportMapper.update(null, new LambdaUpdateWrapper<BizCheckupReport>()
                    .eq(BizCheckupReport::getId, report.getId())
                    .set(BizCheckupReport::getPdfPath, null)
                    .set(BizCheckupReport::getPdfHash, null)
                    .set(BizCheckupReport::getPdfSign, null)
                    .set(BizCheckupReport::getPdfCertId, null)
                    .set(BizCheckupReport::getPdfSignedTime, null));
        }

        // 登记上的结论只是报告快照，真正出具要等签发
        record.setConclusion(report.getConclusion());
        record.setDoctorName(report.getWriteBy());
        record.setUpdateBy(user.getRealName());
        bizCheckupRecordMapper.updateById(record);
        return toRecordVo(record, report);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CheckupVO.RecordVO audit(CheckupDTO.ReportAudit dto) {
        CurrentUser user = requireUser();
        BizCheckupRecord record = requireRecord(dto.getRecordId());
        BizCheckupReport report = getByRecordId(record.getId());
        if (report == null) {
            throw new BusinessException("报告草稿不存在，请先完成总检");
        }
        if (!Objects.equals(report.getReportStatus(), CheckupReportStatusEnum.PENDING_AUDIT.getCode())) {
            throw new BusinessException("报告不在待审核状态，当前：" + CheckupReportStatusEnum.getLabel(report.getReportStatus()));
        }
        if (record.getRecordStatus() == CheckupStatusEnum.REPORTED.getCode()) {
            throw new BusinessException("体检报告已出，不能重复签发");
        }
        assertNotSelf(report, user);
        List<BizCheckupResult> results = listResults(record.getId());
        assertTechAudited(results);
        assertInfectiousHandled(record, results);

        LocalDateTime now = TimeUtil.nowSeconds();
        report.setReportStatus(CheckupReportStatusEnum.ISSUED.getCode());
        report.setAuditBy(user.getRealName());
        report.setAuditById(user.getEmployeeId());
        report.setAuditTime(now);
        report.setAuditOpinion(TextUtil.trimToEmpty(dto.getOpinion()));
        report.setIssueTime(now);
        refreshSummaries(report, results);
        bizCheckupReportMapper.updateById(report);

        record.setRecordStatus(CheckupStatusEnum.REPORTED.getCode());
        record.setConclusion(report.getConclusion());
        record.setDoctorName(report.getWriteBy());
        record.setReportTime(now);
        record.setUpdateBy(user.getRealName());
        bizCheckupRecordMapper.updateById(record);

        // PDF 失败不回滚签发：报告法律效力由签名记录保证，文件可以事后重生成
        try {
            ReportPdfFileVO pdf = checkupReportPdfService.generate(report, results, dto.getPin());
            if (pdf != null) {
                report.setPdfPath(pdf.getRelativePath());
                report.setPdfHash(pdf.getFileHash());
                report.setPdfSign(pdf.getSignValue());
                report.setPdfCertId(pdf.getCertId());
                report.setPdfSignedTime(pdf.getSignedTime());
                bizCheckupReportMapper.updateById(report);
            }
        } catch (Exception e) {
            log.error("体检报告 PDF 生成失败 reportNo={}", report.getReportNo(), e);
        }
        return toRecordVo(record, report);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CheckupVO.RecordVO reject(CheckupDTO.ReportReject dto) {
        CurrentUser user = requireUser();
        BizCheckupRecord record = requireRecord(dto.getRecordId());
        BizCheckupReport report = getByRecordId(record.getId());
        if (report == null) {
            throw new BusinessException("报告草稿不存在");
        }
        if (!Objects.equals(report.getReportStatus(), CheckupReportStatusEnum.PENDING_AUDIT.getCode())) {
            throw new BusinessException("只有待审核报告可以退回");
        }
        assertNotSelf(report, user);
        report.setReportStatus(CheckupReportStatusEnum.RETURNED.getCode());
        report.setAuditBy(user.getRealName());
        report.setAuditById(user.getEmployeeId());
        report.setAuditTime(TimeUtil.nowSeconds());
        report.setAuditOpinion(dto.getOpinion().trim());
        bizCheckupReportMapper.updateById(report);
        return toRecordVo(record, report);
    }

    @Override
    public void fillRecord(CheckupVO.RecordVO vo, BizCheckupRecord record) {
        if (vo == null || record == null) {
            return;
        }
        BizCheckupReport report = getByRecordId(record.getId());
        if (report == null) {
            vo.setReportStatusText(record.getRecordStatus() == CheckupStatusEnum.REPORTED.getCode()
                    ? "已出报告" : "未生成");
        } else {
            vo.setReportId(report.getId());
            vo.setReportNo(report.getReportNo());
            vo.setReportStatus(report.getReportStatus());
            vo.setReportStatusText(CheckupReportStatusEnum.getLabelOrUnknown(report.getReportStatus()));
            vo.setSuggestion(report.getSuggestion());
            vo.setWriteBy(report.getWriteBy());
            vo.setWriteTime(report.getWriteTime());
            vo.setWriteBySignImage(systemFacadeService.getEmployeeSignImage(report.getWriteById()));
            vo.setAuditBy(report.getAuditBy());
            vo.setAuditTime(report.getAuditTime());
            vo.setAuditOpinion(report.getAuditOpinion());
            vo.setAuditBySignImage(systemFacadeService.getEmployeeSignImage(report.getAuditById()));
            vo.setIssueTime(report.getIssueTime());
            vo.setAbnormalSummary(report.getAbnormalSummary());
            vo.setInfectiousSummary(report.getInfectiousSummary());
            if (report.getIssueTime() != null) {
                vo.setReportTime(report.getIssueTime());
            }
        }
        vo.setTechPendingCount(countTechPending(record.getId()));
    }

    @Override
    public void refreshSummaries(BizCheckupReport report, List<BizCheckupResult> results) {
        List<String> abnormal = new ArrayList<>();
        List<String> infectious = new ArrayList<>();
        for (BizCheckupResult r : results) {
            boolean isAbnormal = Objects.equals(r.getAbnormalFlag(), CheckupAbnormalFlagEnum.ABNORMAL.getCode());
            if (isAbnormal) {
                abnormal.add(r.getItemName() + " " + TextUtil.trimToEmpty(r.getResultValue())
                        + (TextUtil.hasText(r.getUnit()) ? r.getUnit() : "")
                        + (TextUtil.hasText(r.getRefStandard()) ? "（参考 " + r.getRefStandard() + "）" : ""));
            }
            if (Objects.equals(r.getPublicHealthFlag(), 1)
                    && CheckupPublicHealthSupport.isPositive(r.getAbnormalFlag(), r.getResultValue(), r.getSummaryText())) {
                infectious.add(r.getItemName() + " " + TextUtil.trimToEmpty(r.getResultValue()));
            }
        }
        report.setAbnormalSummary(clip(abnormal.isEmpty() ? "本次体检未见异常项目"
                : "异常 " + abnormal.size() + " 项：" + String.join("；", abnormal)));
        report.setInfectiousSummary(infectious.isEmpty() ? null
                : "防疫/传染病项目阳性 " + infectious.size() + " 项：" + String.join("；", infectious));
    }

    // ==================== 校验 ====================

    private CurrentUser requireUser() {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        return user;
    }

    private BizCheckupRecord requireRecord(Long recordId) {
        BizCheckupRecord record = bizCheckupRecordMapper.selectById(recordId);
        if (record == null || (record.getDelFlag() != null && record.getDelFlag() == 1)) {
            throw new BusinessException("体检登记不存在或已删除");
        }
        return record;
    }

    private void assertNotSelf(BizCheckupReport report, CurrentUser user) {
        boolean same = report.getWriteById() != null && user.getEmployeeId() != null
                ? report.getWriteById().equals(user.getEmployeeId())
                : Objects.equals(report.getWriteBy(), user.getRealName());
        if (same) {
            throw new BusinessException("总检医师与终检医师不能为同一人，请由上级医师审核签发");
        }
    }

    /**
     * 挂了医技单的结果必须已经审核（检查 5+ / 检验 6+），已取消的记录不参与。
     */
    private void assertTechAudited(List<BizCheckupResult> results) {
        int pending = 0;
        for (BizCheckupResult r : results) {
            if (r.getTechRecordId() == null || r.getTechRecordId() <= 0) {
                continue;
            }
            Integer status = r.getTechRecordStatus();
            if (status == null) {
                pending++;
                continue;
            }
            boolean cancelled = Objects.equals(r.getTechRecordType(), 2)
                    ? status.equals(InsRecordStatusEnum.CANCELLED.getCode())
                    : status.equals(LabRecordStatusEnum.CANCELLED.getCode());
            if (cancelled) {
                continue;
            }
            boolean audited = Objects.equals(r.getTechRecordType(), 2)
                    ? status >= InsRecordStatusEnum.REVIEWED.getCode()
                    : status >= LabRecordStatusEnum.REVIEWED.getCode();
            if (!audited) {
                pending++;
            }
        }
        if (pending > 0) {
            throw new BusinessException("还有 " + pending
                    + " 项医技结果未审核，请先到检查/检验工作站完成审核再签发");
        }
    }

    /**
     * 防疫/传染病阳性必须已开有效报卡，否则不允许签发。
     */
    private void assertInfectiousHandled(BizCheckupRecord record, List<BizCheckupResult> results) {
        List<String> positives = new ArrayList<>();
        for (BizCheckupResult r : results) {
            if (Objects.equals(r.getPublicHealthFlag(), 1)
                    && CheckupPublicHealthSupport.isPositive(r.getAbnormalFlag(), r.getResultValue(), r.getSummaryText())) {
                positives.add(r.getItemName());
            }
        }
        if (positives.isEmpty()) {
            return;
        }
        LocalDateTime since = record.getCheckupDate() == null
                ? record.getCreateTime() : record.getCheckupDate().atStartOfDay();
        boolean reported = publicHealthFacadeService.hasActiveInfectiousReport(record.getPatientId(), since);
        if (!reported) {
            throw new BusinessException("防疫/传染病项目阳性（" + String.join("、", positives)
                    + "）尚未开传染病报告卡，不能签发体检报告");
        }
    }

    private long countPending(Long recordId) {
        return bizCheckupResultMapper.selectCount(new LambdaQueryWrapper<BizCheckupResult>()
                .eq(BizCheckupResult::getRecordId, recordId)
                .eq(BizCheckupResult::getDelFlag, 0)
                .and(w -> w.isNull(BizCheckupResult::getResultValue)
                        .or().eq(BizCheckupResult::getResultValue, "")));
    }

    private int countTechPending(Long recordId) {
        List<BizCheckupResult> rows = bizCheckupResultMapper.selectList(new LambdaQueryWrapper<BizCheckupResult>()
                .eq(BizCheckupResult::getRecordId, recordId)
                .eq(BizCheckupResult::getDelFlag, 0)
                .gt(BizCheckupResult::getTechRecordId, 0));
        int pending = 0;
        for (BizCheckupResult r : rows) {
            Integer status = r.getTechRecordStatus();
            if (status == null) {
                pending++;
                continue;
            }
            boolean cancelled = Objects.equals(r.getTechRecordType(), 2)
                    ? status.equals(InsRecordStatusEnum.CANCELLED.getCode())
                    : status.equals(LabRecordStatusEnum.CANCELLED.getCode());
            boolean audited = Objects.equals(r.getTechRecordType(), 2)
                    ? status >= InsRecordStatusEnum.REVIEWED.getCode()
                    : status >= LabRecordStatusEnum.REVIEWED.getCode();
            if (!cancelled && !audited) {
                pending++;
            }
        }
        return pending;
    }

    private List<BizCheckupResult> listResults(Long recordId) {
        return bizCheckupResultMapper.selectList(new LambdaQueryWrapper<BizCheckupResult>()
                .eq(BizCheckupResult::getRecordId, recordId)
                .eq(BizCheckupResult::getDelFlag, 0)
                .orderByAsc(BizCheckupResult::getItemType)
                .orderByAsc(BizCheckupResult::getId));
    }

    private CheckupVO.RecordVO toRecordVo(BizCheckupRecord record, BizCheckupReport report) {
        CheckupVO.RecordVO vo = new CheckupVO.RecordVO();
        vo.setId(record.getId());
        vo.setRecordNo(record.getRecordNo());
        vo.setPatientId(record.getPatientId());
        vo.setPatientName(record.getPatientName());
        vo.setGender(record.getGender());
        vo.setAge(record.getAge());
        vo.setPhone(record.getPhone());
        vo.setPersonType(record.getPersonType());
        vo.setPackageId(record.getPackageId());
        vo.setPackageName(record.getPackageName());
        vo.setTotalAmount(record.getTotalAmount());
        vo.setCheckupDate(record.getCheckupDate());
        vo.setRecordStatus(record.getRecordStatus());
        vo.setConclusion(record.getConclusion());
        vo.setDoctorName(record.getDoctorName());
        vo.setReportTime(record.getReportTime());
        vo.setRemark(record.getRemark());
        fillRecord(vo, record);
        if (report != null && report.getReportStatus() != null) {
            vo.setReportStatus(report.getReportStatus());
            vo.setReportStatusText(CheckupReportStatusEnum.getLabel(report.getReportStatus()));
        }
        return vo;
    }

    private String clip(String text) {
        return text.length() <= SUMMARY_MAX ? text : text.substring(0, SUMMARY_MAX);
    }

    @Override
    public java.io.File pdfFile(Long recordId) {
        BizCheckupReport report = getByRecordId(recordId);
        if (report == null || !TextUtil.hasText(report.getPdfPath())
                || !Objects.equals(report.getReportStatus(), CheckupReportStatusEnum.ISSUED.getCode())) {
            return null;
        }
        java.io.File file = uploadProperties.file(report.getPdfPath());
        return file.exists() ? file : null;
    }

    @Override
    public String pdfDownloadName(Long recordId) {
        BizCheckupReport report = getByRecordId(recordId);
        if (report == null) {
            return "体检报告.pdf";
        }
        String patientName = TextUtil.trimToEmpty(report.getPatientName());
        String packageName = TextUtil.trimToEmpty(report.getPackageName());
        String date = report.getCheckupDate() == null ? ""
                : "_" + report.getCheckupDate().format(com.his.common.util.DateFormats.DATE);
        // 患者姓名/套餐名是院内数据，正常不含路径分隔符；仍去掉下载端非法字符，避免头值被截断
        String base = ("患者" + patientName + "_" + packageName + "检查" + date)
                .replaceAll("[\\\\/:*?\"<>|\\r\\n]", "");
        return base + ".pdf";
    }
}