package com.his.clinical.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.enums.CdrPublicHealthReportStatusEnum;
import com.his.common.enums.CdrPublicHealthReportTypeEnum;
import com.his.common.enums.ChronicReportIcdEnum;
import com.his.common.enums.DelFlagEnum;
import com.his.common.enums.ReportChannelModeEnum;
import com.his.common.enums.ReportTargetEnum;
import com.his.common.enums.ReviewStatusEnum;
import com.his.common.exception.BusinessException;
import com.his.spi.service.RedisSequenceService;
import com.his.common.util.TextUtil;
import com.his.clinical.dto.PublicHealthCandidateQueryDTO;
import com.his.clinical.dto.PublicHealthSubmitDTO;
import com.his.clinical.entity.BizMedicalRecord;
import com.his.clinical.entity.BizPublicHealthReport;
import com.his.clinical.mapper.BizMedicalRecordMapper;
import com.his.clinical.mapper.BizPublicHealthReportMapper;
import com.his.clinical.service.PublicHealthReportService;
import com.his.clinical.vo.BizPublicHealthReportVO;
import com.his.clinical.vo.PublicHealthCandidateVO;
import com.his.spi.vo.ReportFieldVO;
import com.his.spi.vo.ReportPreviewVO;
import com.his.spi.vo.ReportSectionVO;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 公卫上报服务实现
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PublicHealthReportServiceImpl extends ServiceImpl<BizPublicHealthReportMapper, BizPublicHealthReport> implements PublicHealthReportService {

    private final RedisSequenceService redisSequenceService;
    private final BizMedicalRecordMapper bizMedicalRecordMapper;

    @Override
    public PageResult<BizPublicHealthReportVO> selectReportPage(Long patientId, Integer reportType, Integer reportStatus,
                                                                String patientName, String keyword, int pageNum, int pageSize) {
        LambdaQueryWrapper<BizPublicHealthReport> wrapper = new LambdaQueryWrapper<>();
        // 本实体不是 BaseEntity 子类，没有 @TableLogic —— del_flag 必须显式收口，否则软删的行照样查出来
        wrapper.eq(BizPublicHealthReport::getDelFlag, 0)
                .eq(patientId != null, BizPublicHealthReport::getPatientId, patientId)
                .eq(reportType != null, BizPublicHealthReport::getReportType, reportType)
                .eq(reportStatus != null, BizPublicHealthReport::getReportStatus, reportStatus)
                .orderByDesc(BizPublicHealthReport::getCreateTime);
        // MP 的 like(cond, col, v) 是普通方法调用，实参先求值 —— 必须先 trim 成局部变量再判空，
        // 否则未传参时 getX().trim() 直接 NPE 兜成 500
        String nameKw = patientName == null ? null : patientName.trim();
        wrapper.like(nameKw != null && !nameKw.isEmpty(), BizPublicHealthReport::getPatientName, nameKw);
        String kw = keyword == null ? null : keyword.trim();
        if (kw != null && !kw.isEmpty()) {
            wrapper.and(w -> w.like(BizPublicHealthReport::getReportNo, kw)
                    .or().like(BizPublicHealthReport::getDiagnosis, kw)
                    .or().like(BizPublicHealthReport::getDiagnosisCode, kw));
        }

        Page<BizPublicHealthReport> page = this.page(new Page<>(pageNum, pageSize), wrapper);
        List<BizPublicHealthReportVO> voList = page.getRecords().stream()
                .map(this::toVo).collect(Collectors.toList());
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), voList);
    }

    @Override
    public BizPublicHealthReportVO getReportDetail(Long reportId) {
        return toVo(this.getById(reportId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BizPublicHealthReportVO submitReport(PublicHealthSubmitDTO submitDTO) {
        // 业务规则（§4.3 第三类）：传染病不在本入口承接。
        // 同一病例若在公卫台账再建一行，就与传染病报告卡两处上报，时限倒计时与疾控直报口径只在那张卡上。
        if (Objects.equals(CdrPublicHealthReportTypeEnum.INFECTIOUS.getCode(), submitDTO.getReportType())) {
            throw new BusinessException(400, "传染病上报请走传染病报告卡");
        }
        BizPublicHealthReport report = new BizPublicHealthReport();
        BeanUtils.copyProperties(submitDTO, report);
        report.setReportNo(redisSequenceService.generatePublicHealthReportNo());
        report.setReportStatus(ReviewStatusEnum.PENDING.getCode());
        report.setReportTime(LocalDateTime.now());
        if (!TextUtil.hasText(report.getReportBy())) {
            report.setReportBy(UserUtils.getCurrentUser().getRealName());
        }
        // 本实体不是 BaseEntity 子类，三列不会自动填充，必须显式写
        LocalDateTime now = LocalDateTime.now();
        report.setCreateBy(report.getReportBy());
        report.setCreateTime(now);
        report.setUpdateBy(report.getReportBy());
        report.setUpdateTime(now);
        if (report.getDelFlag() == null) {
            report.setDelFlag(DelFlagEnum.NORMAL.getCode());
        }
        this.save(report);
        return toVo(report);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean auditReport(Long reportId, boolean approved, String auditBy, String remark) {
        String auditor = auditBy;
        if (!TextUtil.hasText(auditor)) {
            var current = UserUtils.getCurrentUser();
            auditor = current == null ? null : current.getRealName();
        }
        BizPublicHealthReport report = this.getById(reportId);
        if (report == null) {
            throw new BusinessException("上报记录不存在");
        }
        if (report.getReportStatus() != 1) {
            throw new BusinessException("仅「待审核」的记录可审核（当前状态 " + report.getReportStatus() + "）");
        }

        // 2-审核通过 / 3-审核驳回（驳回后可修改再提，但不再发新号）
        report.setReportStatus(approved ? ReviewStatusEnum.APPROVED.getCode() : ReviewStatusEnum.REJECTED.getCode());
        report.setAuditBy(auditor);
        report.setAuditTime(LocalDateTime.now());
        report.setUpdateBy(auditor);
        report.setUpdateTime(LocalDateTime.now());
        report.setAuditRemark(remark);
        boolean saved = this.updateById(report);
        if (saved && approved) {
            // 审核通过＝院内允许外报，此处即通道缺口：真实接口接好后应在这一步外发，现只留日志
            ReportTargetEnum target = resolveTarget(report.getReportType());
            log.info("[外发缺口] 目标={} 单据={} 类型={} —— 通道未接入，公卫条线须人工录入对方系统",
                    target.getLabel(), report.getReportNo(),
                    CdrPublicHealthReportTypeEnum.getLabel(report.getReportType()));
        }
        return saved;
    }

    /**
     * 按上报类型定承接方：死因监测走疾控死因库，慢性病与其他走卫健条线，其余按传染病直报口径。
     */
    private static ReportTargetEnum resolveTarget(Integer reportType) {
        return switch (reportType == null ? 0 : reportType) {
            case 2 -> ReportTargetEnum.CDC_DEATH;
            case 3, 4 -> ReportTargetEnum.HEALTH_COMMISSION;
            default -> ReportTargetEnum.CDC_INFECTIOUS;
        };
    }

    /**
     * 报文预览：健康档案/公卫条线的三类上报（传染病、死因监测、慢性病与其他）承接方不同，
     * 这里按 {@code reportType} 选目标方，只组织文本，不改任何状态、不触发外发。
     */
    @Override
    public ReportPreviewVO preview(Long reportId) {
        BizPublicHealthReport report = this.getById(reportId);
        if (report == null || Objects.equals(report.getDelFlag(), DelFlagEnum.DELETED.getCode())) {
            throw new BusinessException("上报记录不存在或已删除");
        }

        Integer typeCode = report.getReportType();
        ReportTargetEnum target = resolveTarget(typeCode);

        ReportPreviewVO vo = new ReportPreviewVO();
        vo.setTargetCode(target.getCode());
        vo.setTargetLabel(target.getLabel());
        vo.setTitle("公卫上报报告");
        vo.setBizNo(report.getReportNo());
        // 公卫条线当前无接口通道，一律按手工录入对方系统呈现
        vo.setChannelMode(ReportChannelModeEnum.MANUAL.getCode());
        vo.setChannelModeLabel(ReportChannelModeEnum.getLabel(ReportChannelModeEnum.MANUAL.getCode()));

        List<ReportFieldVO> head = new ArrayList<>();
        head.add(new ReportFieldVO("上报单号", report.getReportNo()));
        head.add(new ReportFieldVO("上报类型", CdrPublicHealthReportTypeEnum.getLabel(typeCode)));
        vo.setHead(head);

        List<ReportSectionVO> sections = new ArrayList<>();
        sections.add(section("患者信息",
                pv("患者姓名", report.getPatientName()),
                pv("患者编号", report.getPatientNo()),
                pv("关联病历", report.getRecordId() == null ? "" : String.valueOf(report.getRecordId()))));

        sections.add(section("上报信息",
                pv("上报单号", report.getReportNo()),
                pv("上报类型", CdrPublicHealthReportTypeEnum.getLabel(typeCode)),
                pv("上报状态", CdrPublicHealthReportStatusEnum.getLabel(report.getReportStatus())),
                pv("上报人", report.getReportBy()),
                pv("上报时间", pvTime(report.getReportTime())),
                pv("审核人", report.getAuditBy()),
                pv("审核时间", pvTime(report.getAuditTime())),
                pv("审核意见", report.getAuditRemark())));

        sections.add(section("诊断信息",
                pv("诊断名称", report.getDiagnosis()),
                pv("诊断编码（ICD-10）", report.getDiagnosisCode())));

        sections.add(section("上报内容",
                pv("主诉与现病史", report.getReportContent()),
                pv("备注", report.getRemark())));
        vo.setSections(sections);

        List<String> gaps = new ArrayList<>();
        if (!TextUtil.hasText(report.getDiagnosis())) {
            gaps.add("诊断名称为空，报告卡「诊断」栏无法填写");
        }
        if (!TextUtil.hasText(report.getDiagnosisCode())) {
            gaps.add("诊断编码（ICD-10）为空，对方系统按编码归类统计，空码会被退回补正");
        }
        if (!TextUtil.hasText(report.getReportContent())) {
            gaps.add("上报内容为空，公卫条线要求写明主要症状、检查结果与处置经过");
        }
        if (Objects.equals(report.getReportStatus(), ReviewStatusEnum.PENDING.getCode())) {
            gaps.add("本条尚为「待审核」，未经院内审核通过的上报对方不予受理");
        }
        if (Objects.equals(report.getReportStatus(), ReviewStatusEnum.REJECTED.getCode())
                && !TextUtil.hasText(report.getAuditRemark())) {
            gaps.add("已驳回但未填驳回理由，退回后无法判断需补正哪一项");
        }
        vo.setGaps(gaps);
        vo.setSubmitHint("按「" + target.getLabel() + "」要求的分项逐条录入；上报后把对方回执号回到本页登记，"
                + "在此之前本单据仅代表院内审核结论。");
        return vo;
    }

    // ---------------- 慢病发现：门诊病历 → 公卫上报 ----------------

    @Override
    public PageResult<PublicHealthCandidateVO> listCandidate(PublicHealthCandidateQueryDTO queryDTO) {
        Page<PublicHealthCandidateVO> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        IPage<PublicHealthCandidateVO> result = baseMapper.selectCandidatePage(
                page, ChronicReportIcdEnum.prefixRegex(), TextUtil.trimToNull(queryDTO.getKeyword()));
        for (PublicHealthCandidateVO item : result.getRecords()) {
            item.setDiseaseLabel(ChronicReportIcdEnum.labelOfDiagnosisCode(item.getDiagnosisCode()));
        }
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(),
                result.getPages(), result.getRecords());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchSubmitCandidate(List<Long> recordIds) {
        if (recordIds == null || recordIds.isEmpty()) {
            throw new BusinessException("请至少选择一条候选病历");
        }
        // 患者与诊断一律按病历回查：前端传什么不做数，否则上报行里的姓名与病历对不上也没人发现
        List<BizMedicalRecord> records = bizMedicalRecordMapper.selectBatchIds(recordIds);
        if (records == null || records.isEmpty()) {
            return 0;
        }
        var current = UserUtils.getCurrentUser();
        String operator = current == null ? null : current.getRealName();
        if (!TextUtil.hasText(operator)) {
            operator = "公卫科";
        }
        LocalDateTime now = LocalDateTime.now();
        int created = 0;
        for (BizMedicalRecord record : records) {
            if (record == null || Objects.equals(record.getDelFlag(), DelFlagEnum.DELETED.getCode())) {
                continue;
            }
            // 已报过就跳过：同一条病历重复点「生成上报」不该在台账里长出两张单
            boolean reported = this.count(new LambdaQueryWrapper<BizPublicHealthReport>()
                    .eq(BizPublicHealthReport::getRecordId, record.getId())
                    .eq(BizPublicHealthReport::getDelFlag, DelFlagEnum.NORMAL.getCode())) > 0;
            if (reported) {
                continue;
            }
            BizPublicHealthReport report = new BizPublicHealthReport();
            report.setReportNo(redisSequenceService.generatePublicHealthReportNo());
            report.setPatientId(record.getPatientId());
            report.setPatientNo(record.getPatientNo());
            report.setPatientName(record.getPatientName());
            report.setRecordId(record.getId());
            report.setReportType(CdrPublicHealthReportTypeEnum.CHRONIC.getCode());
            report.setDiagnosis(TextUtil.blankToDefault(record.getDiagnosisName(), record.getDiagnosis()));
            report.setDiagnosisCode(primaryIcd(record.getDiagnosisCode()));
            report.setReportContent(buildChronicContent(record));
            report.setReportStatus(ReviewStatusEnum.PENDING.getCode());
            report.setReportBy(operator);
            report.setReportTime(now);
            // delFlag 在实体自身、无 @TableLogic，必须显式写；三列审计字段照 submitReport 的写法一起显式落，不依赖填充器
            report.setDelFlag(DelFlagEnum.NORMAL.getCode());
            report.setCreateBy(operator);
            report.setCreateTime(now);
            report.setUpdateBy(operator);
            report.setUpdateTime(now);
            report.setRemark("慢病发现：由门诊病历 " + TextUtil.nullToEmpty(record.getRecordNo()) + " 生成");
            this.save(report);
            created++;
        }
        return created;
    }

    /**
     * 复合诊断码取主码：{@code A01.002+G01*} → {@code A01.002}。上报按主码归类，附加码留在病历里。
     */
    private static String primaryIcd(String diagnosisCode) {
        if (!TextUtil.hasText(diagnosisCode)) {
            return null;
        }
        String code = diagnosisCode.trim();
        int plus = code.indexOf('+');
        if (plus > 0) {
            code = code.substring(0, plus);
        }
        return TextUtil.trimToNull(code.replace("*", ""));
    }

    /**
     * 上报正文：慢病条线要求写明诊断、主诉与处置经过。病历里没有的不要编，留空让审核人补齐。
     */
    private static String buildChronicContent(BizMedicalRecord record) {
        StringBuilder sb = new StringBuilder();
        sb.append("诊断：").append(TextUtil.blankToDefault(record.getDiagnosisName(), record.getDiagnosis()));
        if (TextUtil.hasText(record.getChiefComplaint())) {
            sb.append("；主诉：").append(record.getChiefComplaint().trim());
        }
        if (TextUtil.hasText(record.getPresentIllness())) {
            sb.append("；现病史：").append(record.getPresentIllness().trim());
        }
        if (TextUtil.hasText(record.getTreatmentPlan())) {
            sb.append("；处置：").append(record.getTreatmentPlan().trim());
        }
        return TextUtil.cut(sb.toString(), 500);
    }

    private static ReportSectionVO section(String name, ReportFieldVO... fields) {
        ReportSectionVO section = new ReportSectionVO();
        section.setName(name);
        section.setFields(new ArrayList<>(List.of(fields)));
        return section;
    }

    private static ReportFieldVO pv(String label, String value) {
        return new ReportFieldVO(label, TextUtil.hasText(value) ? value : "—");
    }

    private static String pvTime(LocalDateTime time) {
        return time == null ? "" : time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    private BizPublicHealthReportVO toVo(BizPublicHealthReport entity) {
        BizPublicHealthReportVO vo = new BizPublicHealthReportVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}
