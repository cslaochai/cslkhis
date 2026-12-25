package com.his.medicaltech.service.impl;


import com.his.medicaltech.vo.BizReportVO;
import com.his.medicaltech.vo.BizLabResultVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.enums.DelFlagEnum;
import com.his.common.enums.SignBizTypeEnum;
import com.his.common.enums.SignSceneEnum;
import com.his.common.exception.BusinessException;
import com.his.common.support.SystemOperatorContext;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.spi.service.EmrApplyFacadeService;
import com.his.spi.vo.InspectionApplyBriefVO;
import com.his.spi.vo.LaboratoryApplyBriefVO;
import com.his.medicaltech.dto.LabResultItemSaveDTO;
import com.his.medicaltech.dto.LabResultSaveDTO;
import com.his.medicaltech.dto.SimInspectionResultDTO;
import com.his.medicaltech.dto.ReportPdfFileVO;
import com.his.medicaltech.entity.BizInspectionRecord;
import com.his.medicaltech.entity.BizLabResult;
import com.his.medicaltech.entity.BizLaboratoryRecord;
import com.his.medicaltech.entity.BizReport;
import com.his.medicaltech.entity.SysLaboratoryItem;
import com.his.medicaltech.entity.SysLaboratoryItemDetail;
import com.his.medicaltech.entity.SysInspectionItem;
import com.his.medicaltech.mapper.SysInspectionItemMapper;
import com.his.spi.dto.CheckupTechOrderDTO;
import com.his.spi.vo.CheckupTechVOs;
import com.his.medicaltech.mapper.SysLaboratoryItemDetailMapper;
import com.his.medicaltech.mapper.SysLaboratoryItemMapper;
import com.his.spi.vo.DeptBriefVO;
import com.his.common.enums.InsRecordStatusEnum;
import com.his.common.enums.CheckupItemSourceEnum;
import com.his.common.enums.LabAbnormalFlagEnum;
import com.his.common.enums.LabRecordStatusEnum;
import com.his.common.enums.ReportStatusEnum;
import com.his.common.enums.ReportTypeEnum;
import com.his.medicaltech.mapper.BizInspectionRecordMapper;
import com.his.medicaltech.mapper.BizLabResultMapper;
import com.his.medicaltech.mapper.BizLaboratoryRecordMapper;
import com.his.medicaltech.mapper.BizReportMapper;
import com.his.medicaltech.service.CriticalValueService;
import com.his.medicaltech.service.MedicalTechService;
import com.his.medicaltech.support.LabAbnormalJudge;
import com.his.medicaltech.support.LabReferenceRange;
import com.his.medicaltech.support.LabReferenceRangeResolver;
import com.his.medicaltech.support.SimlabNotifyClient;
import com.his.medicaltech.vo.*;
import com.his.spi.dto.SignCommandDTO;
import com.his.spi.dto.TechResultPublishedDTO;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.BizTypeEnum;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.EmrSignatureFacadeService;
import com.his.spi.service.PrintRecordFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.dto.PrintRecordSaveDTO;
import com.his.medicaltech.dto.SpecimenLabelPrintDTO;
import com.his.common.enums.PrintBizTypeEnum;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.lang3.StringUtils;
import com.his.spi.service.SysMessageService;
import com.his.spi.service.SystemFacadeService;
import com.his.common.utils.UserUtils;
import com.his.spi.vo.SignatureVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 医技服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MedicalTechServiceImpl extends ServiceImpl<BizInspectionRecordMapper, BizInspectionRecord> implements MedicalTechService {

    /** 标签快照序列化：字段全是字符串/数字，单例复用即可 */
    private static final ObjectMapper LABEL_SNAPSHOT_MAPPER = new ObjectMapper();
    /** 标本管标签版式标识（版式写死在渲染端，台账只记标识便于对版） */
    private static final String SPECIMEN_LABEL_RENDER_CODE = "specimen_v1";
    /** 标本管标签纸张规格（50×25mm） */
    private static final String SPECIMEN_LABEL_PAPER_SPEC = "50x25";

    private final BizInspectionRecordMapper bizInspectionRecordMapper;
    private final BizLaboratoryRecordMapper bizLaboratoryRecordMapper;
    private final BizLabResultMapper bizLabResultMapper;
    private final BizReportMapper bizReportMapper;
    private final SysLaboratoryItemMapper sysLaboratoryItemMapper;
    private final SysInspectionItemMapper sysInspectionItemMapper;
    private final SysLaboratoryItemDetailMapper sysLaboratoryItemDetailMapper;
    private final EmrApplyFacadeService emrApplyFacadeService;
    private final SysMessageService sysMessageService;
    private final LabReferenceRangeResolver labReferenceRangeResolver;
    private final CriticalValueService criticalValueService;
    private final EmrSignatureFacadeService emrSignatureFacadeService;
    private final RedisSequenceService redisSequenceService;
    private final PrintRecordFacadeService printRecordFacadeService;
    private final DeptScopeService deptScopeService;
    /**
     * 员工主数据只读取数端口（签名笔迹引用：审核医师档案预维护的笔迹）
     */
    private final SystemFacadeService systemFacadeService;
    /**
     * 放射分岗（sql/138）：只有它知道某个检查项目是不是放射（检查项目字典的项目类型）
     */
    private final com.his.medicaltech.mapper.RadioReportMapper radioReportMapper;
    /**
     * 简化 PACS（sql/137）：详情出参顺带带出影像帧，工作站不必二次请求
     */
    private final com.his.medicaltech.service.ExamImageService examImageService;
    /**
     * 报告签名 PDF：审核通过时自动生成（含医师笔迹 + 文件级数字签名）
     */
    private final com.his.medicaltech.service.ReportPdfService reportPdfService;
    /**
     * 仿真平台下发客户端：缴费建单 / 签到后把检查单快照推给 cssimlab，失败不阻断主流程
     */
    private final SimlabNotifyClient simlabNotifyClient;
    /**
     * 结果发布事件：审核落库后广播一次，体检等消费方自行回填（只依赖 his-core-spi 契约，
     * 医技不反向依赖任何业务模块）
     */
    private final ApplicationEventPublisher eventPublisher;

    private static String truncateForNote(String text) {
        if (text == null) {
            return null;
        }
        String value = text.trim();
        return value.length() <= 200 ? value : value.substring(0, 200);
    }

    @Override
    public PageResult<BizInspectionRecord> selectInspectionRecordPage(Long patientId, Long inspectionDeptId, int pageNum, int pageSize) {
        List<Long> deptIds = deptScopeService.scopedDeptIds(inspectionDeptId);
        LambdaQueryWrapper<BizInspectionRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(patientId != null, BizInspectionRecord::getPatientId, patientId)
                .eq(inspectionDeptId != null, BizInspectionRecord::getInspectionDeptId, inspectionDeptId)
                .in(deptIds != null, BizInspectionRecord::getInspectionDeptId, deptIds)
                .orderByDesc(BizInspectionRecord::getCreateTime);
        Page<BizInspectionRecord> page = this.page(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), page.getRecords());
    }

    @Override
    public List<BizInspectionRecord> selectInspectionRecordList(Long patientId, Long inspectionDeptId) {
        List<Long> deptIds = deptScopeService.scopedDeptIds(inspectionDeptId);
        LambdaQueryWrapper<BizInspectionRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(patientId != null, BizInspectionRecord::getPatientId, patientId)
                .eq(inspectionDeptId != null, BizInspectionRecord::getInspectionDeptId, inspectionDeptId)
                .in(deptIds != null, BizInspectionRecord::getInspectionDeptId, deptIds)
                .orderByDesc(BizInspectionRecord::getCreateTime);
        return this.list(wrapper);
    }

    @Override
    public PageResult<BizInspectionRecordVO> selectInspectionRecordPageVO(Long patientId, Long inspectionDeptId,
                                                                          int pageNum, int pageSize) {
        PageResult<BizInspectionRecord> page = selectInspectionRecordPage(patientId, inspectionDeptId, pageNum, pageSize);
        return PageResult.of(page.getTotal(), page.getPageNum(), page.getPageSize(), page.getPages(),
                toInspectionListVo(page.getRecords()));
    }

    @Override
    public List<BizInspectionRecordVO> selectInspectionRecordListVO(Long patientId, Long inspectionDeptId) {
        return toInspectionListVo(selectInspectionRecordList(patientId, inspectionDeptId));
    }

    /**
     * 列表口径的裸拷贝：不带 itemType 等详情专用扩展字段，与旧 Controller 行为一致
     */
    private List<BizInspectionRecordVO> toInspectionListVo(List<BizInspectionRecord> list) {
        if (list == null) {
            return new ArrayList<>();
        }
        return list.stream().map(entity -> {
            BizInspectionRecordVO vo = new BizInspectionRecordVO();
            BeanUtils.copyProperties(entity, vo);
            return vo;
        }).collect(Collectors.toList());
    }

    @Override
    public InspectionDetailVO getInspectionDetail(Long recordId) {
        BizInspectionRecord record = this.getById(recordId);
        if (record == null) {
            throw new BusinessException("检查记录不存在");
        }
        // 读口径：执行科室 / 开单医师本人 / 申请科室 三者之一即可（技师站与医生站共用此入口）
        assertReportReadable(record.getInspectionDeptId(), record.getApplyDoctorId(), record.getApplyDeptId());

        // 查询关联报告
        LambdaQueryWrapper<BizReport> reportWrapper = new LambdaQueryWrapper<>();
        reportWrapper.eq(BizReport::getRecordId, recordId);
        BizReport report = bizReportMapper.selectOne(reportWrapper);

        InspectionDetailVO vo = new InspectionDetailVO();
        BizInspectionRecordVO recordVO = toInspectionRecordVO(record);
        // 详情带全量报告 PDF 元数据（签名值 text 大字段仅此处回填，供前端验签/下载）
        recordVO.setReportPdfSign(record.getReportPdfSign());
        vo.setRecord(recordVO);
        vo.setReport(toReportVO(report));
        vo.setImages(examImageService.listByApply(ReportTypeEnum.INSPECTION.getCode(), record.getApplyId()));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean checkIn(Long recordId) {
        BizInspectionRecord record = this.getById(recordId);
        if (record == null) {
            throw new BusinessException("检查记录不存在");
        }
        deptScopeService.assertDeptAccessible(record.getInspectionDeptId());
        record.setCheckInTime(LocalDateTime.now());
        record.setRecordStatus(2);
        this.updateById(record);
        simlabNotifyClient.notifyArrived(record);
        // 批次E（E4 口径收口）：这里原本回写申请单 apply_status=2 并注释「已签到」，
        // 而收费侧同一个 2 的语义是「已缴费」—— 同一个码值被两个模块当成两件事写。
        // 现在执行进度只由本表的 record_status 表达，医技侧不再回写申请单。
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean startInspection(Long recordId) {
        BizInspectionRecord record = this.getById(recordId);
        if (record == null) {
            throw new BusinessException("检查记录不存在");
        }
        deptScopeService.assertDeptAccessible(record.getInspectionDeptId());
        record.setRecordStatus(3); // 检查中
        this.updateById(record);
        // 批次E：不再回写申请单（执行进度只在本表 record_status 上）
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean executeInspection(Long recordId, String executeBy, String resultDescription,
                                     String resultConclusion, String suggestions, String pin) {
        BizInspectionRecord record = this.getById(recordId);
        if (record == null) {
            throw new BusinessException("检查记录不存在");
        }
        deptScopeService.assertDeptAccessible(record.getInspectionDeptId());
        // sql/138 分岗闸门：放射项目的报告不许从这里产生。
        // 光在前端把「录入」按钮藏掉不算分岗 —— 接口还在那儿，技师换个调用方式照样能写诊断。
        Integer itemType = radioReportMapper.selectItemTypeByCode(record.getInspectionItemCode());
        if (itemType != null && itemType == 1) {
            throw new BusinessException("「" + record.getInspectionItemName()
                    + "」是放射检查，报告由放射诊断医师在「放射诊断工作站」书写；"
                    + "技师在这里只做「拍片完成」");
        }
        // sql/173 分岗闸门：心电项目的报告也不许从这里产生 —— 心电没有「录入一段文字」就能完事的报告，
        // 它必须先有波形（以及 Holter 分析），全流程在「心电工作站」闭环。
        if (itemType != null && itemType == 3) {
            throw new BusinessException("「" + record.getInspectionItemName()
                    + "」是心电检查，请在「心电工作站」完成签到、波形采集与报告书写");
        }
        record.setExecuteTime(LocalDateTime.now());
        record.setExecuteBy(executeBy);
        // 报告医师取当前登录签名人（与 signInspectionReport 的签名人同一口径），供报告单落款
        record.setReportBy(UserUtils.getCurrentUser().getRealName());
        record.setResultDescription(resultDescription);
        record.setResultConclusion(resultConclusion);
        record.setRecordStatus(InsRecordStatusEnum.RESULTED.getCode()); // 已出结果
        this.updateById(record);

        // 创建检查报告记录
        BizReport report = new BizReport();
        report.setReportNo(redisSequenceService.generateReportNo());
        report.setReportType(ReportTypeEnum.INSPECTION.getCode()); // 检查报告
        report.setRecordId(recordId);
        report.setRecordNo(record.getRecordNo());
        report.setPatientId(record.getPatientId());
        report.setPatientNo(record.getPatientNo());
        report.setPatientName(record.getPatientName());
        report.setGender(record.getGender());
        report.setAge(record.getAge());
        report.setVisitDate(record.getVisitDate());
        report.setItemName(record.getInspectionItemName());
        report.setExamDeptName(record.getInspectionDeptName());
        report.setApplyDoctorId(record.getApplyDoctorId());
        report.setApplyDeptName(record.getApplyDeptName());
        report.setApplyDoctorName(record.getApplyDoctorName());
        report.setClinicalDiagnosis(record.getClinicalDiagnosis());
        report.setReportContent(resultDescription);
        report.setConclusion(resultConclusion);
        report.setSuggestions(suggestions);
        report.setReportStatus(ReportStatusEnum.PENDING_REVIEW.getCode());
        // 报告医师身份落库：审核时要按员工 ID 判「不能自己审自己」——
        // 只留姓名字符串的话，同名同姓的两位医师会被判成同一人。
        report.setWriteBy(record.getReportBy());
        report.setWriteById(UserUtils.getCurrentUser().getEmployeeId());
        report.setWriteTime(LocalDateTime.now());
        bizReportMapper.insert(report);

        // 批次E（E4）：不再回写申请单 apply_status。原来这里把申请单写成「已出报告」，
        // 而申请单口径只有 1已提交/2已缴费/6已取消 —— 「已出报告」是执行态，
        // 它由本表 record_status=4 与报告单的报告状态共同表达。

        // 报告医师签名：必须放在"结果与报告都落库之后" —— 被签内容包括检查描述与检查结论，
        // 而签名层是重新从库里读的，先签等于签出一份空报告。
        SignatureVO sign = signInspectionReport(record, false, pin);
        record.setReportSignId(sign.getId());
        record.setReportSignedTime(sign.getSignedTime());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean finishShoot(Long recordId) {
        BizInspectionRecord record = this.getById(recordId);
        if (record == null) {
            throw new BusinessException("检查记录不存在");
        }
        deptScopeService.assertDeptAccessible(record.getInspectionDeptId());
        Integer itemType = radioReportMapper.selectItemTypeByCode(record.getInspectionItemCode());
        if (itemType == null) {
            throw new BusinessException("检查项目 " + record.getInspectionItemCode()
                    + " 不在检查项目字典里，无法判定是不是放射检查");
        }
        if (itemType != 1) {
            throw new BusinessException("「" + record.getInspectionItemName()
                    + "」不是放射检查（项目类型 " + itemType + "），请直接用「录入」书写结果");
        }
        if (record.getRecordStatus() != null
                && record.getRecordStatus() >= InsRecordStatusEnum.RESULTED.getCode()) {
            throw new BusinessException("该检查已是「"
                    + InsRecordStatusEnum.fromCode(record.getRecordStatus()).getDesc()
                    + "」，不要重复提交拍片完成");
        }
        record.setExecuteTime(LocalDateTime.now());
        record.setExecuteBy(UserUtils.getCurrentUser().getRealName());
        record.setRecordStatus(InsRecordStatusEnum.RESULTED.getCode());
        this.updateById(record);
        // 不建报告、不签名：拍片是技师的活，诊断结论是医师的活（sql/138）
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean auditInspection(Long recordId, String pin) {
        BizInspectionRecord record = this.getById(recordId);
        if (record == null) {
            throw new BusinessException("检查记录不存在");
        }
        deptScopeService.assertDeptAccessible(record.getInspectionDeptId());
        // 报告审核后就是法律文书：重复审核会重新签名、重生成 PDF，把已交付报告的证据链改掉。
        // 要改结果必须先走报告退回/重发流程，不能靠再点一次审核覆盖。
        if (InsRecordStatusEnum.REVIEWED.getCode().equals(record.getRecordStatus())
                || InsRecordStatusEnum.PUBLISHED.getCode().equals(record.getRecordStatus())) {
            throw new BusinessException("检查报告已审核，不能重复审核；如需修改请先退回报告");
        }
        // 关联报告先取出来：双签闸要判「写报告的人」是谁，后面改报告状态也用这一份
        LambdaQueryWrapper<BizReport> reportWrapper = new LambdaQueryWrapper<>();
        reportWrapper.eq(BizReport::getRecordId, recordId);
        BizReport report = bizReportMapper.selectOne(reportWrapper);
        // 双签闸：报告医师与审核医师必须两人（与放射/心电工作站同一口径）。闸必须在签名之前，
        // 否则会先落一份审核医师签名再回滚，白耗证书解密与 PIN 校验。
        assertNotSelfAudit(report == null ? null : report.getWriteById(),
                report != null && TextUtil.hasText(report.getWriteBy()) ? report.getWriteBy() : record.getReportBy(),
                "检查报告");
        // 先签名、后改状态：签名层的准入规则要求记录处于「已出结果」，先把状态写成
        // 「已审核」会让签名层把自己拒掉（"已审核的不能重复签"）。
        SignatureVO sign = signInspectionReport(record, true, pin);
        record.setAuditSignId(sign.getId());
        record.setAuditSignedTime(sign.getSignedTime());
        // 审核人只认登录态：客户端传什么名字都不可信（可伪造成别人，签名不可否认性归零）
        String auditByName = UserUtils.getCurrentUser().getRealName();
        record.setAuditBy(auditByName);
        // 审核时间取签名时刻，保证「审核时间」与「签名时间」是同一瞬间（否则两处差几百毫秒）
        record.setAuditTime(sign.getSignedTime());
        record.setRecordStatus(InsRecordStatusEnum.REVIEWED.getCode()); // 已审核
        this.updateById(record);
        // 审核落库即广播（AFTER_COMMIT 才触发，回滚不推）：体检挂的检查结果行由体检侧自己回填
        eventPublisher.publishEvent(new TechResultPublishedDTO(CheckupItemSourceEnum.INSPECTION.getCode(), recordId));

        // 审核通过后自动生成签名报告 PDF（含报告医师/审核医师签名区、审核医师手写笔迹 + 文件级数字签名）。
        // 生成失败不阻断审核：PDF 是交付物不是审核前置条件，失败留日志可在报告页重试。
        try {
            ReportPdfFileVO pdfFile = reportPdfService.generateInspectionPdf(record, pin);
            if (pdfFile != null) {
                record.setReportPdfPath(pdfFile.getRelativePath());
                record.setReportPdfHash(pdfFile.getFileHash());
                record.setReportPdfSign(pdfFile.getSignValue());
                record.setReportPdfCertId(pdfFile.getCertId());
                record.setReportPdfSignedTime(pdfFile.getSignedTime());
                this.updateById(record);
            }
        } catch (Exception e) {
            log.error("检查报告签名 PDF 生成失败 recordNo={}", record.getRecordNo(), e);
        }

        // 更新关联的报告状态为已审核（report 在方法开头已取，不重复查库）
        if (report != null) {
            report.setReportStatus(ReportStatusEnum.PUBLISHED.getCode()); // 已审核
            report.setAuditBy(auditByName);
            report.setAuditTime(LocalDateTime.now());
            bizReportMapper.updateById(report);
        }

        // 发送通知给开单医生
        sendNotification(record.getApplyDoctorId(), record.getApplyDoctorName(), BizTypeEnum.INSPECTION.getType(), "检查报告",
                "患者 " + record.getPatientName() + " 的" + record.getInspectionItemName() + "检查报告已出，请查看。",
                recordId);
        return true;
    }

    @Override
    public com.his.medicaltech.dto.ReportPdfVerifyVO verifyInspectionReportPdf(Long recordId) {
        BizInspectionRecord record = this.getById(recordId);
        if (record == null) {
            throw new BusinessException("检查记录不存在");
        }
        deptScopeService.assertDeptAccessible(record.getInspectionDeptId());
        return reportPdfService.verifyPdf(record.getReportPdfPath(), record.getReportPdfHash(),
                record.getReportPdfSign(), record.getReportPdfCertId());
    }

    @Override
    public com.his.medicaltech.dto.ReportPdfVerifyVO verifyLaboratoryReportPdf(Long recordId) {
        BizLaboratoryRecord record = bizLaboratoryRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException("检验记录不存在");
        }
        deptScopeService.assertDeptAccessible(record.getLaboratoryDeptId());
        return reportPdfService.verifyPdf(record.getReportPdfPath(), record.getReportPdfHash(),
                record.getReportPdfSign(), record.getReportPdfCertId());
    }

    @Override
    public PageResult<BizLaboratoryRecord> selectLaboratoryRecordPage(Long patientId, Long laboratoryDeptId, int pageNum, int pageSize) {
        List<Long> deptIds = deptScopeService.scopedDeptIds(laboratoryDeptId);
        LambdaQueryWrapper<BizLaboratoryRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(patientId != null, BizLaboratoryRecord::getPatientId, patientId)
                .eq(laboratoryDeptId != null, BizLaboratoryRecord::getLaboratoryDeptId, laboratoryDeptId)
                .in(deptIds != null, BizLaboratoryRecord::getLaboratoryDeptId, deptIds)
                .orderByDesc(BizLaboratoryRecord::getCreateTime);

        Page<BizLaboratoryRecord> page = bizLaboratoryRecordMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), page.getRecords());
    }

    @Override
    public List<BizLaboratoryRecord> selectLaboratoryRecordList(Long patientId, Long laboratoryDeptId) {
        List<Long> deptIds = deptScopeService.scopedDeptIds(laboratoryDeptId);
        LambdaQueryWrapper<BizLaboratoryRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(patientId != null, BizLaboratoryRecord::getPatientId, patientId)
                .eq(laboratoryDeptId != null, BizLaboratoryRecord::getLaboratoryDeptId, laboratoryDeptId)
                .in(deptIds != null, BizLaboratoryRecord::getLaboratoryDeptId, deptIds)
                .orderByDesc(BizLaboratoryRecord::getCreateTime);
        return bizLaboratoryRecordMapper.selectList(wrapper);
    }

    @Override
    public PageResult<BizLaboratoryRecordVO> selectLaboratoryRecordPageVO(Long patientId, Long laboratoryDeptId,
                                                                          int pageNum, int pageSize) {
        PageResult<BizLaboratoryRecord> page = selectLaboratoryRecordPage(patientId, laboratoryDeptId, pageNum, pageSize);
        return PageResult.of(page.getTotal(), page.getPageNum(), page.getPageSize(), page.getPages(),
                toLaboratoryListVo(page.getRecords()));
    }

    @Override
    public List<BizLaboratoryRecordVO> selectLaboratoryRecordListVO(Long patientId, Long laboratoryDeptId) {
        return toLaboratoryListVo(selectLaboratoryRecordList(patientId, laboratoryDeptId));
    }

    private List<BizLaboratoryRecordVO> toLaboratoryListVo(List<BizLaboratoryRecord> list) {
        if (list == null) {
            return new ArrayList<>();
        }
        return list.stream().map(this::toLaboratoryRecordVO).collect(Collectors.toList());
    }

    @Override
    public LaboratoryDetailVO getLaboratoryDetail(Long recordId) {
        BizLaboratoryRecord record = bizLaboratoryRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException("检验记录不存在");
        }
        // 读口径：执行科室 / 开单医师本人 / 申请科室 三者之一即可（技师站与医生站共用此入口）
        assertReportReadable(record.getLaboratoryDeptId(), record.getApplyDoctorId(), record.getApplyDeptId());

        // 查询检验结果
        LambdaQueryWrapper<BizLabResult> resultWrapper = new LambdaQueryWrapper<>();
        resultWrapper.eq(BizLabResult::getRecordId, recordId)
                .orderByAsc(BizLabResult::getSortOrder);
        List<BizLabResult> results = bizLabResultMapper.selectList(resultWrapper);
        // 历史行单位/参考区间缺快照时，读路径按主数据兜底回填（不落库，仅本次展示）
        results.forEach(r -> backfillLabMaster(r, record));

        LaboratoryDetailVO result = new LaboratoryDetailVO();
        BizLaboratoryRecordVO recordVO = toLaboratoryRecordVO(record);
        // 详情带全量报告 PDF 元数据（签名值 text 大字段仅此处回填，供前端验签/下载）
        recordVO.setReportPdfSign(record.getReportPdfSign());
        result.setRecord(recordVO);
        result.setResults(results.stream().map(this::toLabResultVO).collect(Collectors.toList()));

        // 查询关联报告
        LambdaQueryWrapper<BizReport> reportWrapper = new LambdaQueryWrapper<>();
        reportWrapper.eq(BizReport::getRecordId, recordId);
        BizReport report = bizReportMapper.selectOne(reportWrapper);
        result.setReport(toReportVO(report));
        result.setImages(examImageService.listByApply(ReportTypeEnum.LAB_TEST.getCode(), record.getApplyId()));
        return result;
    }

    /**
     * 检查记录实体转 VO
     */
    private BizInspectionRecordVO toInspectionRecordVO(BizInspectionRecord record) {
        if (record == null) {
            return null;
        }
        BizInspectionRecordVO vo = new BizInspectionRecordVO();
        BeanUtils.copyProperties(record, vo);
        // 报告 PDF 签名值（text 大字段）不进列表/下拉；详情入口（getInspectionDetail）再单独回填
        vo.setReportPdfSign(null);
        // sql/138：顺带告诉前端这条检查是不是放射（决定技师看到的是「拍片完成」还是「录入」）。
        // 项目字典里查不到的老项目返回 null，前端按「非放射」处理 —— 宁可让它走老流程，
        // 也不要因为字典缺一条就把人卡在"不知道该点哪个"上。
        vo.setItemType(radioReportMapper.selectItemTypeByCode(record.getInspectionItemCode()));
        return vo;
    }

    /**
     * 检验记录实体转 VO
     */
    private BizLaboratoryRecordVO toLaboratoryRecordVO(BizLaboratoryRecord record) {
        if (record == null) {
            return null;
        }
        BizLaboratoryRecordVO vo = new BizLaboratoryRecordVO();
        BeanUtils.copyProperties(record, vo);
        // 报告 PDF 签名值（text 大字段）不进列表/下拉；详情入口（getLaboratoryDetail）再单独回填
        vo.setReportPdfSign(null);
        return vo;
    }

    /**
     * 检验结果实体转 VO
     * <p>
     * {@code abnormalFlagText} 必须在后端算：未判定时 {@code abnormalFlag} 也是 0，
     * 与「正常」同值，前端拿 flag 写三目判断就会把「不知道」显示成「正常」。
     * 语义只在这里定义一次，所有页面（检验工作站、医生工作站）共用。
     */
    private BizLabResultVO toLabResultVO(BizLabResult result) {
        if (result == null) {
            return null;
        }
        BizLabResultVO vo = new BizLabResultVO();
        BeanUtils.copyProperties(result, vo);
        vo.setAbnormalFlagText(LabAbnormalJudge.getText(result.getAbnormalFlag(), result.getJudgeNote()));
        return vo;
    }

    /**
     * 报告实体转 VO
     */
    private BizReportVO toReportVO(BizReport report) {
        if (report == null) {
            return null;
        }
        BizReportVO vo = new BizReportVO();
        BeanUtils.copyProperties(report, vo);
        return vo;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public boolean saveResult(LabResultSaveDTO labResultSaveDTO) {
        // 查询检验记录，获取检验项目信息
        BizLaboratoryRecord record = bizLaboratoryRecordMapper.selectById(labResultSaveDTO.getRecordId());
        if (record == null) {
            throw new BusinessException("检验记录不存在");
        }

        List<LabResultItemSaveDTO> itemList = labResultSaveDTO.getResults();
        List<BizLabResult> results = new ArrayList<>();
        if (itemList != null) {
            for (LabResultItemSaveDTO item : itemList) {
                BizLabResult result = new BizLabResult();
                // 优先使用前端传入的值，如果没有则使用检验记录中的值
                result.setLaboratoryItemId(item.getLaboratoryItemId() != null ? item.getLaboratoryItemId() : record.getLaboratoryItemId());
                result.setLaboratoryItemCode(item.getLaboratoryItemCode() != null ? item.getLaboratoryItemCode() : record.getLaboratoryItemCode());
                result.setLaboratoryItemName(item.getLaboratoryItemName() != null ? item.getLaboratoryItemName() : record.getLaboratoryItemName());
                result.setResultValue(item.getResultValue());
                result.setResultUnit(item.getResultUnit());
                result.setReferenceRange(item.getReferenceRange());
                // 异常标志不再信前端传值：真正的判定统一在 inputLabResult 里做，
                // 那里能拿到 record.gender（参考区间有性别分支时必需）。
                // 这里只保留前端传入值作为「无法判定时的兜底」。
                result.setAbnormalFlag(item.getAbnormalFlag());
                result.setAbnormalDesc(item.getAbnormalDesc());
                results.add(result);
            }
        }
        boolean success = this.inputLabResult(record.getId(),
                labResultSaveDTO.getExecuteBy(), results, labResultSaveDTO.getDiagnosis(),
                labResultSaveDTO.getSuggestions(), labResultSaveDTO.getPin());
        return success;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean receiveSpecimen(Long recordId, String receiveBy) {
        BizLaboratoryRecord record = bizLaboratoryRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException("检验记录不存在");
        }
        deptScopeService.assertDeptAccessible(record.getLaboratoryDeptId());
        record.setReceiveTime(LocalDateTime.now());
        record.setReceiveBy(receiveBy);
        record.setRecordStatus(3);
        bizLaboratoryRecordMapper.updateById(record);
        // 批次E：不再回写申请单（医技侧只维护自己的执行记录状态）
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean inputLabResult(Long recordId, String executeBy, List<BizLabResult> results,
                                  String diagnosis, String suggestions, String pin) {
        BizLaboratoryRecord record = bizLaboratoryRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException("检验记录不存在");
        }
        deptScopeService.assertDeptAccessible(record.getLaboratoryDeptId());
        record.setExecuteTime(LocalDateTime.now());
        record.setExecuteBy(executeBy);
        // 报告医师取当前登录签名人（与 signLabReport 的签名人同一口径），供报告单落款
        record.setReportBy(UserUtils.getCurrentUser().getRealName());
        record.setDiagnosis(diagnosis);
        record.setSuggestions(suggestions);
        record.setRecordStatus(LabRecordStatusEnum.RESULTED.getCode());
        bizLaboratoryRecordMapper.updateById(record);

        // 组套明细骨架兜底：前端只提交组套单行或缺明细时，按主数据明细补齐 WBC/RBC 等子项，
        // 已填的明细结果按编码/名称带回；组套兜底行本身不进结果表。
        results = expandLabDetails(record, results);

        // 保存检验结果
        for (BizLabResult result : results) {
            result.setRecordId(recordId);
            result.setRecordNo(record.getRecordNo());
            if (result.getLaboratoryItemCode() == null) {
                result.setLaboratoryItemCode(record.getLaboratoryItemCode());
            }
            if (result.getLaboratoryItemName() == null) {
                result.setLaboratoryItemName(record.getLaboratoryItemName());
            }
            backfillLabMaster(result, record);
            judgeAbnormal(result, record);
            bizLabResultMapper.insert(result);
        }

        // 危急值识别与上报。放在结果落库之后、状态流转之前 ——
        // 它是旁路动作，任何失败都不能影响「结果已录入」这个事实。
        criticalValueService.detectAndReport(record, results);

        // 批次E（E4）：不再回写申请单 apply_status。「已出结果」由本表 record_status=5 表达，
        // 申请单口径只有 1已提交/2已缴费/6已取消。原来这里还顺手抛了「未能找到相应的检验记录」——
        // 那是把一个纯执行动作和申请单的存在性绑死，申请单被清理后连结果都录不进去。

        // 报告医师签名：必须放在检验结果明细落库之后 —— 被签内容包含检验结果明细，
        // 只签一个 record 头等于签了个空信封（把"白细胞 1.0"改成"10.0"照样验得过去）。
        SignatureVO sign = signLabReport(record, false, pin);
        record.setReportSignId(sign.getId());
        record.setReportSignedTime(sign.getSignedTime());
        return true;
    }

    /**
     * 后台自动判定异常标志。
     * <p>
     * <b>为什么必须由后台判定：</b> 此前 {@code abnormal_flag} 完全依赖前端传入、缺省 0，
     * 后台从不判定 —— 实测库里「白细胞计数 = 1（参考 4-10）」这种结果 flag 仍是 0，
     * 也就是说后台从来没有能力发现异常结果，而且不会报任何错。
     * <p>
     * 三点刻意的保守设计：
     * <ol>
     *   <li><b>只在判定得出结果时覆盖</b>。判定不出来（区间无法解析 / 结果非数值）时
     *       保留前端传入值，并把原因写进 {@code judgeNote} ——
     *       把「不知道」静默写成「正常」是这类逻辑最危险的失败方式。</li>
     *   <li>参考区间优先用报告上的区间，为空才查主数据；<b>不静默改写医院报告上的口径</b>。</li>
     *   <li>带性别分支的区间（如男120-160/女110-150）在性别缺失时不判定，
     *       取男取女都可能漏诊。</li>
     * </ol>
     */
    private void judgeAbnormal(BizLabResult result, BizLaboratoryRecord record) {
        try {
            LabReferenceRange range = labReferenceRangeResolver.resolve(
                    result.getReferenceRange(),
                    result.getLaboratoryItemCode(),
                    result.getLaboratoryItemName(),
                    record.getGender());
            LabAbnormalJudge.Verdict verdict = LabAbnormalJudge.judge(result.getResultValue(), range);

            if (verdict.judged()) {
                result.setAbnormalFlag(verdict.flag());
                // 判定为正常时把描述清空：留着旧的「偏高」会与 flag 自相矛盾
                result.setAbnormalDesc(verdict.flag() == LabAbnormalFlagEnum.NORMAL.getCode()
                        ? null : verdict.description());
                result.setJudgeNote(truncateForNote("自动判定，判据 " + range.describe()));
            } else {
                // 判定不出来时保留前端传入值；前端也没传就留 null（「未知」），
                // 而不是填 0（「正常」）。0 是一个结论，null 才是「没有结论」——
                // 把「不知道」写成「正常」正是这类逻辑最危险的失败方式。
                result.setJudgeNote(truncateForNote(verdict.note()));
            }
        } catch (Exception ex) {
            // 判定是个增强动作，炸了也不能让「录入检验结果」失败
            log.error("[检验判定] 项目 {} 自动判定异常失败，保留原值",
                    result.getLaboratoryItemName(), ex);
            result.setJudgeNote("自动判定异常，保留原值");
        }
    }

    /**
     * 结果行单位 / 参考区间主数据回填：前端未带时按明细编码/名称匹配组套明细，
     * 匹配不到再退回大项目主数据。报告上单位与参考区间不允许整列空着。
     */
    private void backfillLabMaster(BizLabResult result, BizLaboratoryRecord record) {
        if (StringUtils.isNotBlank(result.getResultUnit()) && StringUtils.isNotBlank(result.getReferenceRange())) {
            return;
        }
        SysLaboratoryItemDetail detail = null;
        if (StringUtils.isNotBlank(result.getLaboratoryItemCode())) {
            detail = sysLaboratoryItemDetailMapper.selectOne(new LambdaQueryWrapper<SysLaboratoryItemDetail>()
                    .eq(SysLaboratoryItemDetail::getItemCode, result.getLaboratoryItemCode().trim().toUpperCase())
                    .eq(SysLaboratoryItemDetail::getStatus, 1)
                    .last("LIMIT 1"));
        }
        if (detail == null && StringUtils.isNotBlank(result.getLaboratoryItemName())) {
            detail = sysLaboratoryItemDetailMapper.selectOne(new LambdaQueryWrapper<SysLaboratoryItemDetail>()
                    .eq(SysLaboratoryItemDetail::getItemName, result.getLaboratoryItemName().trim())
                    .eq(SysLaboratoryItemDetail::getStatus, 1)
                    .last("LIMIT 1"));
        }
        if (detail != null) {
            if (StringUtils.isBlank(result.getResultUnit())) {
                result.setResultUnit(detail.getUnit());
            }
            if (StringUtils.isBlank(result.getReferenceRange())) {
                result.setReferenceRange(detail.getReferenceRange());
            }
            return;
        }
        SysLaboratoryItem master = null;
        if (result.getLaboratoryItemId() != null) {
            master = sysLaboratoryItemMapper.selectById(result.getLaboratoryItemId());
        }
        if (master == null && StringUtils.isNotBlank(record.getLaboratoryItemCode())) {
            master = sysLaboratoryItemMapper.selectOne(new LambdaQueryWrapper<SysLaboratoryItem>()
                    .eq(SysLaboratoryItem::getItemCode, record.getLaboratoryItemCode())
                    .last("LIMIT 1"));
        }
        if (master != null) {
            if (StringUtils.isBlank(result.getResultUnit())) {
                result.setResultUnit(master.getUnit());
            }
            if (StringUtils.isBlank(result.getReferenceRange())) {
                result.setReferenceRange(master.getReferenceValue());
            }
        }
    }

    /**
     * 组套明细展开兜底：以主数据 {@code sys_laboratory_item_detail} 为骨架补齐子项。
     * <p>
     * 前端未加载明细时只会提交一条组套兜底行（编码/名称等于大项目），报告上就只剩「血常规」
     * 一行。这里按明细骨架重建结果集：已提交的明细结果按编码/名称带回，未填子项留空待录；
     * 组套兜底行丢弃；骨架之外的自由行原样追加。
     */
    private List<BizLabResult> expandLabDetails(BizLaboratoryRecord record, List<BizLabResult> submitted) {
        if (record.getLaboratoryItemId() == null) {
            return submitted == null ? new ArrayList<>() : submitted;
        }
        List<SysLaboratoryItemDetail> details = sysLaboratoryItemDetailMapper.selectList(
                new LambdaQueryWrapper<SysLaboratoryItemDetail>()
                        .eq(SysLaboratoryItemDetail::getLaboratoryItemId, record.getLaboratoryItemId())
                        .eq(SysLaboratoryItemDetail::getStatus, 1)
                        .orderByAsc(SysLaboratoryItemDetail::getId));
        if (details.isEmpty()) {
            return submitted == null ? new ArrayList<>() : submitted;
        }

        Map<String, BizLabResult> byCode = new HashMap<>();
        Map<String, BizLabResult> byName = new HashMap<>();
        List<BizLabResult> freeRows = new ArrayList<>();
        String groupCode = normalizeCode(record.getLaboratoryItemCode());
        String groupName = StringUtils.trimToEmpty(record.getLaboratoryItemName());
        if (submitted != null) {
            for (BizLabResult row : submitted) {
                // 组套行以编码为强标识：编码等于组套编码才跳过；单项组套的组套名与子项名相同，
                // 仅凭名称判等会把子项行误判成组套行跳过，导致子项结果落库为空。编码为空时才退用名称判等。
                String rowCode = normalizeCode(row.getLaboratoryItemCode());
                boolean isGroupRow = Objects.equals(rowCode, groupCode)
                        || (StringUtils.isBlank(row.getLaboratoryItemCode())
                                && Objects.equals(StringUtils.trimToEmpty(row.getLaboratoryItemName()), groupName));
                if (isGroupRow) {
                    continue;
                }
                if (StringUtils.isNotBlank(row.getLaboratoryItemCode())) {
                    byCode.putIfAbsent(normalizeCode(row.getLaboratoryItemCode()), row);
                }
                if (StringUtils.isNotBlank(row.getLaboratoryItemName())) {
                    byName.putIfAbsent(row.getLaboratoryItemName().trim(), row);
                }
                freeRows.add(row);
            }
        }

        List<BizLabResult> expanded = new ArrayList<>();
        Set<BizLabResult> matched = new HashSet<>();
        int sort = 0;
        for (SysLaboratoryItemDetail detail : details) {
            BizLabResult src = byCode.get(normalizeCode(detail.getItemCode()));
            if (src == null) {
                src = byName.get(StringUtils.trimToEmpty(detail.getItemName()));
            }
            BizLabResult row = new BizLabResult();
            row.setLaboratoryItemId(record.getLaboratoryItemId());
            row.setLaboratoryItemCode(detail.getItemCode());
            row.setLaboratoryItemName(detail.getItemName());
            row.setResultUnit(detail.getUnit());
            row.setReferenceRange(detail.getReferenceRange());
            if (src != null) {
                row.setResultValue(src.getResultValue());
                row.setAbnormalFlag(src.getAbnormalFlag());
                row.setAbnormalDesc(src.getAbnormalDesc());
                matched.add(src);
            }
            row.setSortOrder(sort++);
            expanded.add(row);
        }
        freeRows.stream().filter(r -> !matched.contains(r)).forEach(expanded::add);
        return expanded;
    }

    private String normalizeCode(String code) {
        return code == null ? null : code.trim().toUpperCase();
    }

    /**
     * 科室名快照为空时按科室 ID 回查主数据兜底（历史申请单只落了科室 ID 的情形）。
     */
    private String deptNameOf(Long deptId, String snapshotName) {
        if (StringUtils.isNotBlank(snapshotName)) {
            return snapshotName;
        }
        if (deptId == null) {
            return snapshotName;
        }
        DeptBriefVO dept = systemFacadeService.findDepartment(deptId);
        return dept != null && StringUtils.isNotBlank(dept.getDeptName()) ? dept.getDeptName() : snapshotName;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean auditLaboratory(Long recordId, String pin) {
        BizLaboratoryRecord record = bizLaboratoryRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException("检验记录不存在");
        }
        deptScopeService.assertDeptAccessible(record.getLaboratoryDeptId());
        // 双签闸：检验报告同样必须两级签署（录入结果的检验者 ≠ 审核者）。
        // 检验记录没有独立的报告行（biz_report 不落 LAB_TEST），只能按报告医师姓名比；
        // 报告医师是录入时按登录态落库的，客户端填不了别人的名字。
        assertNotSelfAudit(null, record.getReportBy(), "检验报告");
        // 先签名、后改状态（同 auditInspection 的理由：签名层要求"已出结果未审核"）
        SignatureVO sign = signLabReport(record, true, pin);
        record.setAuditSignId(sign.getId());
        record.setAuditSignedTime(sign.getSignedTime());
        // 审核人只认登录态：不取客户端传的名字
        record.setAuditBy(UserUtils.getCurrentUser().getRealName());
        record.setAuditTime(sign.getSignedTime());
        record.setRecordStatus(LabRecordStatusEnum.RELEASED.getCode());
        bizLaboratoryRecordMapper.updateById(record);
        // 审核落库即广播（AFTER_COMMIT 才触发，回滚不推）：体检挂的检验结果行由体检侧自己回填
        eventPublisher.publishEvent(new TechResultPublishedDTO(CheckupItemSourceEnum.LABORATORY.getCode(), recordId));

        // 审核通过后自动生成签名报告 PDF（检验结果表格 + 审核医师手写笔迹 + 文件级数字签名）。失败不阻断审核。
        try {
            List<BizLabResult> results = bizLabResultMapper.selectList(
                    new LambdaQueryWrapper<BizLabResult>()
                            .eq(BizLabResult::getRecordId, recordId)
                            .orderByAsc(BizLabResult::getSortOrder));
            results.forEach(r -> backfillLabMaster(r, record));
            ReportPdfFileVO pdfFile = reportPdfService.generateLaboratoryPdf(record, results, pin);
            if (pdfFile != null) {
                record.setReportPdfPath(pdfFile.getRelativePath());
                record.setReportPdfHash(pdfFile.getFileHash());
                record.setReportPdfSign(pdfFile.getSignValue());
                record.setReportPdfCertId(pdfFile.getCertId());
                record.setReportPdfSignedTime(pdfFile.getSignedTime());
                bizLaboratoryRecordMapper.updateById(record);
            }
        } catch (Exception e) {
            log.error("检验报告签名 PDF 生成失败 recordNo={}", record.getRecordNo(), e);
        }

        // 发送通知给开单医生
        sendNotification(record.getApplyDoctorId(), record.getApplyDoctorName(), BizTypeEnum.REPORT.getType(), "检验报告",
                "患者 " + record.getPatientName() + " 的" + record.getLaboratoryItemName() + "检验结果已出，请查看。",
                recordId);
        return true;
    }

    /**
     * 发送站内通知给医生
     */
    private void sendNotification(Long receiverId, String receiverName, String bizType, String title, String content, Long bizId) {
        if (receiverId == null) {
            return;
        }
        sysMessageService.sendSystemMessage(receiverId, receiverName, title, content, bizType, bizId);
    }

    /**
     * 报告读门禁（检验/检查执行记录共用）。
     *
     * <p><b>为什么不能只按执行科室收口</b>：执行科室是检验科/放射科，而站内信是按
     * {@code apply_doctor_id} 投给开单医师的。data_scope=3 的临床医师只有本科室，
     * 永远不在执行科室集合里 —— 于是「报告已出，请查看」点开必抛「不在当前岗位的数据范围内」，
     * 全院开单医师都读不到自己申请的检验/检查结果。危急值签收已按同一理由放开
     * （{@code CriticalValueServiceImpl#requireForClosure}），这里对齐。
     *
     * <p>三条放行口径：①执行科室在岗位范围内（技师读本科室报告）；②开单医师是本人
     * （医师读自己申请的报告）；③申请科室在岗位范围内（科主任/护士站看本科患者已出的报告）。
     * 写操作（录结果、审核、发布、回写状态）只认执行科室，走 {@link #assertReportWritable}。
     */
    private void assertReportReadable(Long execDeptId, Long applyDoctorId, Long applyDeptId) {
        CurrentUser current = UserUtils.getCurrentUser();
        if (current != null && current.getEmployeeId() != null
                && applyDoctorId != null && applyDoctorId.equals(current.getEmployeeId())) {
            return;
        }
        if (deptScopeService.canAccessDept(execDeptId) || deptScopeService.canAccessDept(applyDeptId)) {
            return;
        }
        throw new BusinessException("该数据所属科室不在当前岗位的数据范围内");
    }

    /**
     * 报告单（biz_report）读门禁：报告单没有科室ID列，沿 recordId 回溯执行记录，
     * 按执行记录的三条读口径放行。
     */
    private void assertReportReadable(BizReport report) {
        if (report == null || report.getRecordId() == null) {
            return;
        }
        if (ReportTypeEnum.LAB_TEST.getCode().equals(report.getReportType())) {
            BizLaboratoryRecord lab = bizLaboratoryRecordMapper.selectById(report.getRecordId());
            if (lab != null) {
                assertReportReadable(lab.getLaboratoryDeptId(), lab.getApplyDoctorId(), lab.getApplyDeptId());
            }
            return;
        }
        BizInspectionRecord ins = bizInspectionRecordMapper.selectById(report.getRecordId());
        if (ins != null) {
            assertReportReadable(ins.getInspectionDeptId(), ins.getApplyDoctorId(), ins.getApplyDeptId());
        }
    }

    /**
     * 报告单写门禁（发布）：报告归执行科室，只有该科室能改发布状态
     */
    private void assertReportWritable(BizReport report) {
        if (report == null || report.getRecordId() == null) {
            return;
        }
        if (ReportTypeEnum.LAB_TEST.getCode().equals(report.getReportType())) {
            BizLaboratoryRecord lab = bizLaboratoryRecordMapper.selectById(report.getRecordId());
            if (lab != null) {
                deptScopeService.assertDeptAccessible(lab.getLaboratoryDeptId());
            }
            return;
        }
        BizInspectionRecord ins = bizInspectionRecordMapper.selectById(report.getRecordId());
        if (ins != null) {
            deptScopeService.assertDeptAccessible(ins.getInspectionDeptId());
        }
    }

    /**
     * 报告双签闸：审核人不得是报告医师本人。
     *
     * <p>报告是法律文书，书写与审核必须两人（LIS/PACS 通行做法）。通用检查/检验此前没有这道闸，
     * 同一账号先写后审会落成「姚悦 → 姚悦」，库里看起来像一个人既写又签。
     * <p><b>优先按员工 ID 比</b>：同名同姓的两位医师用姓名判会互相误判（要么拦错人，要么放过去）；
     * 只有历史行/仿真报告没落 writeById 时才退回姓名比。
     */
    private void assertNotSelfAudit(Long writerId, String writerName, String reportLabel) {
        CurrentUser current = UserUtils.getCurrentUser();
        if (current == null || current.getEmployeeId() == null) {
            throw new BusinessException("取不到当前登录用户，无法确定审核人");
        }
        boolean samePerson = writerId != null && writerId.equals(current.getEmployeeId());
        if (writerId == null) {
            samePerson = TextUtil.hasText(writerName) && writerName.equals(current.getRealName());
        }
        if (samePerson) {
            throw new BusinessException("不能审核自己书写的" + reportLabel
                    + "：报告医师与审核医师必须是两个人，请由另一位具备审核权限的医师审核");
        }
    }

    /**
     * 检查报告签名（{@code audit=false} 报告医师 / {@code audit=true} 审核医师）
     */
    private SignatureVO signInspectionReport(BizInspectionRecord r, boolean audit, String pin) {
        return signReport(SignBizTypeEnum.INSPECTION_REPORT.getCode(), r.getId(), r.getRecordNo(),
                audit ? SignSceneEnum.REPORT_AUDIT : SignSceneEnum.REPORT_ISSUE,
                r.getInspectionDeptId(), r.getInspectionDeptName(), "检查报告", pin);
    }

    /**
     * 检验报告签名（同上）
     */
    private SignatureVO signLabReport(BizLaboratoryRecord r, boolean audit, String pin) {
        return signReport(SignBizTypeEnum.LAB_REPORT.getCode(), r.getId(), r.getRecordNo(),
                audit ? SignSceneEnum.REPORT_AUDIT : SignSceneEnum.REPORT_ISSUE,
                r.getLaboratoryDeptId(), r.getLaboratoryDeptName(), "检验报告", pin);
    }

    /**
     * 报告签名的统一入口。
     *
     * <p><b>签名人取自登录态，不取入参里的 {@code executeBy / auditBy}</b>：
     * 那两个字段是前端传的姓名字符串（{@code String}），谁都能填成别人的名字 ——
     * 用它签名等于签名可随意伪造，不可否认性为零。
     *
     * <p>签名失败一律抛出、让事务回滚：**一份"没有医师签名却显示已出结果"的报告
     * 比一次执行失败危险得多** —— 它会安静地流到临床。
     */
    private SignatureVO signReport(Integer bizType, Long bizId, String bizNo, SignSceneEnum scene,
                                   Long deptId, String deptName, String bizLabel, String pin) {
        Long signerId = UserUtils.getCurrentUser().getEmployeeId();
        if (signerId == null) {
            throw new BusinessException(bizLabel + " " + bizNo + " 签名失败：取不到当前登录用户，无法确定签名人");
        }
        SignCommandDTO cmd = new SignCommandDTO();
        cmd.setBizType(bizType);
        cmd.setBizId(bizId);
        cmd.setSignScene(scene.getCode());
        cmd.setSignerId(signerId);
        cmd.setSignerName(UserUtils.getCurrentUser().getRealName());
        cmd.setSignerDeptId(deptId);
        cmd.setSignerDeptName(deptName);
        cmd.setPin(pin);
        try {
            return emrSignatureFacadeService.sign(cmd);
        } catch (BusinessException e) {
            throw new BusinessException(bizLabel + " " + bizNo + " " + scene.getLabel() + "失败：" + e.getMessage());
        }
    }

    @Override
    public PageResult<BizReport> selectReportPage(Long patientId, Integer reportType, Integer reportStatus,
                                                  int pageNum, int pageSize) {
        LambdaQueryWrapper<BizReport> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(patientId != null, BizReport::getPatientId, patientId)
                .eq(reportType != null, BizReport::getReportType, reportType)
                .eq(reportStatus != null, BizReport::getReportStatus, reportStatus)
                .orderByDesc(BizReport::getCreateTime);

        Page<BizReport> page = bizReportMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), page.getRecords());
    }

    @Override
    public PageResult<BizReportVO> selectReportPageVO(Long patientId, Integer reportType, Integer reportStatus,
                                                      int pageNum, int pageSize) {
        PageResult<BizReport> page = selectReportPage(patientId, reportType, reportStatus, pageNum, pageSize);
        List<BizReportVO> voList = new ArrayList<>();
        if (page.getRecords() != null) {
            voList = page.getRecords().stream().map(this::toReportVO).collect(Collectors.toList());
        }
        return PageResult.of(page.getTotal(), page.getPageNum(), page.getPageSize(), page.getPages(), voList);
    }

    @Override
    public BizReport getReportDetail(Long reportId) {
        BizReport report = bizReportMapper.selectById(reportId);
        assertReportReadable(report);
        return report;
    }

    @Override
    public BizReportVO getReportDetailVO(Long reportId) {
        BizReport report = getReportDetail(reportId);
        if (report == null) {
            return null;
        }
        BizReportVO vo = toReportVO(report);
        vo.setImages(examImageService.listByReportId(report.getId()));
        vo.setLabItems(loadLabItems(report));
        return vo;
    }

    /**
     * 检验报告带出结果明细（项目 / 结果值 / 参考区间 / 异常判定）。
     *
     * <p>院内工作站与患者端小程序共用：检查报告（reportType=1）没有逐项结果，返回空列表。
     * 异常文案走 {@link #toLabResultVO} 统一算，前端不要拿 abnormalFlag 自己写三目。
     */
    private List<BizLabResultVO> loadLabItems(BizReport report) {
        if (report.getRecordId() == null || !ReportTypeEnum.LAB_TEST.getCode().equals(report.getReportType())) {
            return List.of();
        }
        return bizLabResultMapper.selectList(new LambdaQueryWrapper<BizLabResult>()
                        .eq(BizLabResult::getRecordId, report.getRecordId())
                        .orderByAsc(BizLabResult::getSortOrder)
                        .orderByAsc(BizLabResult::getId))
                .stream().map(this::toLabResultVO).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean publishReport(Long reportId, String publishBy) {
        BizReport report = bizReportMapper.selectById(reportId);
        if (report == null) {
            throw new BusinessException("报告不存在");
        }
        assertReportWritable(report);
        report.setReportStatus(4);
        report.setPublishBy(publishBy);
        report.setPublishTime(LocalDateTime.now());
        return bizReportMapper.updateById(report) > 0;
    }

    // 标本管理

    @Override
    public PageResult<BizLaboratoryRecord> selectSpecimenPage(Long patientId, Integer recordStatus,
                                                              String keyword, int pageNum, int pageSize) {
        List<Long> deptIds = deptScopeService.scopedDeptIds(null);
        LambdaQueryWrapper<BizLaboratoryRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(patientId != null, BizLaboratoryRecord::getPatientId, patientId)
                .eq(recordStatus != null, BizLaboratoryRecord::getRecordStatus, recordStatus)
                .in(deptIds != null, BizLaboratoryRecord::getLaboratoryDeptId, deptIds)
                .and(keyword != null && !keyword.isEmpty(), w -> w
                        .like(BizLaboratoryRecord::getSpecimenNo, keyword)
                        .or().like(BizLaboratoryRecord::getPatientName, keyword)
                        .or().like(BizLaboratoryRecord::getLaboratoryItemName, keyword)
                        .or().like(BizLaboratoryRecord::getPatientNo, keyword))
                .orderByDesc(BizLaboratoryRecord::getCreateTime);

        Page<BizLaboratoryRecord> page = bizLaboratoryRecordMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), page.getRecords());
    }

    @Override
    public PageResult<BizLaboratoryRecordVO> selectSpecimenPageVO(Long patientId, Integer recordStatus,
                                                                  String keyword, int pageNum, int pageSize) {
        PageResult<BizLaboratoryRecord> page = selectSpecimenPage(patientId, recordStatus, keyword, pageNum, pageSize);
        return PageResult.of(page.getTotal(), page.getPageNum(), page.getPageSize(), page.getPages(),
                toLaboratoryListVo(page.getRecords()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean assignBarcode(Long recordId, String specimenNo) {
        BizLaboratoryRecord record = bizLaboratoryRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException("检验记录不存在");
        }
        record.setSpecimenNo(specimenNo);
        record.setSpecimenStatus(1); // 已分配条码
        bizLaboratoryRecordMapper.updateById(record);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean sampleSpecimen(Long recordId, String sampleBy) {
        BizLaboratoryRecord record = bizLaboratoryRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException("检验记录不存在");
        }
        record.setSampleTime(LocalDateTime.now());
        record.setSampleBy(sampleBy);
        record.setRecordStatus(2); // 已采样
        record.setSpecimenStatus(2); // 已采集
        bizLaboratoryRecordMapper.updateById(record);
        // 批次E：不再回写申请单。原来这里把申请单写成「已缴费（2）」并注释「已缴费/已采样」，
        // 在「采样」这个动作里去改「缴费」字段，是这次口径收口要消灭的典型写法。
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean rejectSpecimen(Long recordId, String reason) {
        BizLaboratoryRecord record = bizLaboratoryRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException("检验记录不存在");
        }
        record.setSpecimenStatus(99); // 异常/退回
        record.setSuggestions(reason);
        bizLaboratoryRecordMapper.updateById(record);
        return true;
    }

    @Override
    public SpecimenLabelVO getSpecimenLabel(Long recordId) {
        BizLaboratoryRecord record = requireLaboratoryRecord(recordId);
        SpecimenLabelVO labelVO = toSpecimenLabelVO(record);
        // 没码就没打过标签，不必再查台账
        labelVO.setPrintCount(StringUtils.isBlank(record.getSpecimenNo()) ? 0
                : printRecordFacadeService.countByBiz(PrintBizTypeEnum.SPECIMEN_TUBE.getCode(), record.getId()));
        return labelVO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SpecimenLabelVO printSpecimenLabel(SpecimenLabelPrintDTO printDTO) {
        BizLaboratoryRecord record = requireLaboratoryRecord(printDTO.getRecordId());
        // 无码先发码：码是标签的全部信息，没码打出来就是一张废纸
        if (StringUtils.isBlank(record.getSpecimenNo())) {
            record.setSpecimenNo(redisSequenceService.generateSpecimenNo());
            record.setSpecimenStatus(1); // 已分配条码
            bizLaboratoryRecordMapper.updateById(record);
        }
        PrintRecordSaveDTO saveDTO = new PrintRecordSaveDTO();
        saveDTO.setBizType(PrintBizTypeEnum.SPECIMEN_TUBE.getCode());
        saveDTO.setBizId(record.getId());
        saveDTO.setCodeValue(record.getSpecimenNo());
        saveDTO.setPatientId(record.getPatientId());
        // 原因/打印机名按列宽截断，不靠 DTO 校验拦人（§3）
        saveDTO.setPrintReason(StringUtils.left(StringUtils.defaultString(printDTO.getPrintReason()), 200));
        saveDTO.setRenderCode(SPECIMEN_LABEL_RENDER_CODE);
        saveDTO.setPaperSpec(SPECIMEN_LABEL_PAPER_SPEC);
        saveDTO.setPrinterName(StringUtils.left(StringUtils.defaultString(printDTO.getPrinterName()), 64));
        saveDTO.setSnapshotJson(specimenLabelSnapshot(record));
        int printNo = printRecordFacadeService.record(saveDTO);

        SpecimenLabelVO labelVO = toSpecimenLabelVO(record);
        labelVO.setPrintNo(printNo);
        labelVO.setPrintCount(printNo);
        return labelVO;
    }

    private BizLaboratoryRecord requireLaboratoryRecord(Long recordId) {
        if (recordId == null) {
            throw new BusinessException("检验记录ID不能为空");
        }
        BizLaboratoryRecord record = bizLaboratoryRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException("检验记录不存在");
        }
        return record;
    }

    private SpecimenLabelVO toSpecimenLabelVO(BizLaboratoryRecord record) {
        SpecimenLabelVO labelVO = new SpecimenLabelVO();
        BeanUtils.copyProperties(record, labelVO);
        labelVO.setPaperSpec(SPECIMEN_LABEL_PAPER_SPEC);
        labelVO.setRenderCode(SPECIMEN_LABEL_RENDER_CODE);
        return labelVO;
    }

    private String specimenLabelSnapshot(BizLaboratoryRecord record) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("specimenNo", record.getSpecimenNo());
        snapshot.put("patientName", record.getPatientName());
        snapshot.put("gender", record.getGender());
        snapshot.put("age", record.getAge());
        snapshot.put("patientNo", record.getPatientNo());
        snapshot.put("applyDeptName", record.getApplyDeptName());
        snapshot.put("laboratoryItemName", record.getLaboratoryItemName());
        snapshot.put("specimenType", record.getSpecimenType());
        snapshot.put("printedAt", LocalDateTime.now().toString());
        try {
            return LABEL_SNAPSHOT_MAPPER.writeValueAsString(snapshot);
        } catch (JsonProcessingException e) {
            // 快照是留痕的增强项，序列化失败不能挡住打印主线；字段全是字符串/数字，实际不会走到
            log.warn("标本标签快照序列化失败 recordId={}", record.getId(), e);
            return null;
        }
    }

    @Override
    public SpecimenStatsVO getSpecimenStats() {
        List<Long> deptIds = deptScopeService.scopedDeptIds(null);
        // 今日标本总数
        LambdaQueryWrapper<BizLaboratoryRecord> todayWrapper = new LambdaQueryWrapper<>();
        todayWrapper.ge(BizLaboratoryRecord::getCreateTime, TimeUtil.dayStart(java.time.LocalDate.now()))
                .in(deptIds != null, BizLaboratoryRecord::getLaboratoryDeptId, deptIds);
        long todayCount = bizLaboratoryRecordMapper.selectCount(todayWrapper);

        // 各状态数量
        long pendingSample = bizLaboratoryRecordMapper.selectCount(new LambdaQueryWrapper<BizLaboratoryRecord>()
                .eq(BizLaboratoryRecord::getRecordStatus, 1)
                .in(deptIds != null, BizLaboratoryRecord::getLaboratoryDeptId, deptIds));
        long sampled = bizLaboratoryRecordMapper.selectCount(new LambdaQueryWrapper<BizLaboratoryRecord>()
                .eq(BizLaboratoryRecord::getRecordStatus, 2)
                .in(deptIds != null, BizLaboratoryRecord::getLaboratoryDeptId, deptIds));
        long testing = bizLaboratoryRecordMapper.selectCount(new LambdaQueryWrapper<BizLaboratoryRecord>()
                .in(BizLaboratoryRecord::getRecordStatus, 3, 4)
                .in(deptIds != null, BizLaboratoryRecord::getLaboratoryDeptId, deptIds));
        long abnormal = bizLaboratoryRecordMapper.selectCount(new LambdaQueryWrapper<BizLaboratoryRecord>()
                .eq(BizLaboratoryRecord::getSpecimenStatus, 99)
                .in(deptIds != null, BizLaboratoryRecord::getLaboratoryDeptId, deptIds));

        SpecimenStatsVO stats = new SpecimenStatsVO();
        stats.setTodayCount(todayCount);
        stats.setPendingSample(pendingSample);
        stats.setSampled(sampled);
        stats.setTesting(testing);
        stats.setAbnormal(abnormal);
        return stats;
    }

    // 缴费驱动建执行记录（批次E：从 his-charge 迁入并补幂等）

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long ensureInspectionRecordFromApply(Long applyId) {
        if (applyId == null) {
            throw new BusinessException("检查申请单ID为空，无法生成检查记录");
        }
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        // 幂等闸门：同一张申请单只允许有一条检查记录。
        // getOne(wrapper, false) 不抛异常，存量重复数据不会把缴费直接打挂。
        BizInspectionRecord exists = this.getOne(new LambdaQueryWrapper<BizInspectionRecord>()
                .eq(BizInspectionRecord::getApplyId, applyId)
                .orderByAsc(BizInspectionRecord::getId), false);
        if (exists != null) {
            // 退费后再缴费：**同一个申请单 = 同一个工作项**，复活原来那条，而不是再造一条。
            // 造新条会让「一张申请单对应几条检查记录」这个不确定性继续存在，
            // 检查科叫号、结果回填、报告关联就都得靠"猜哪一条是对的"。
            if (InsRecordStatusEnum.CANCELLED.getCode().equals(exists.getRecordStatus())) {
                this.update(new LambdaUpdateWrapper<BizInspectionRecord>()
                        .eq(BizInspectionRecord::getId, exists.getId())
                        .set(BizInspectionRecord::getRecordStatus, InsRecordStatusEnum.REGISTERED.getCode())
                        .set(BizInspectionRecord::getCancelTime, null)
                        .set(BizInspectionRecord::getCancelReason, null));
                log.info("[检查记录] 申请单 {} 的检查记录 {} 曾被取消，本次缴费将其复活为「已登记」",
                        applyId, exists.getRecordNo());
                simlabNotifyClient.notifyAssigned(exists);
                return exists.getId();
            }
            log.info("[检查记录] 申请单 {} 已存在检查记录 {}（id={}），跳过重复生成",
                    applyId, exists.getRecordNo(), exists.getId());
            return exists.getId();
        }

        InspectionApplyBriefVO apply = emrApplyFacadeService.getInspectionApplyById(applyId);
        if (apply == null) {
            throw new BusinessException("未能找到对应的检查申请数据");
        }

        BizInspectionRecord record = new BizInspectionRecord();
        record.setRecordNo(redisSequenceService.generateInspectionRecordNo());
        record.setApplyId(apply.getId());
        record.setApplyNo(apply.getApplyNo());
        record.setPatientId(apply.getPatientId());
        record.setPatientNo(apply.getPatientNo());
        record.setPatientName(apply.getPatientName());
        record.setGender(apply.getGender());
        record.setAge(apply.getAge());
        record.setVisitDate(apply.getVisitDate());
        record.setApplyDeptId(apply.getDeptId());
        record.setApplyDeptName(apply.getDeptName());
        record.setApplyDoctorId(apply.getDoctorId());
        record.setApplyDoctorName(apply.getDoctorName());
        record.setInspectionItemId(apply.getInspectionItemId());
        record.setInspectionItemCode(apply.getInspectionItemCode());
        record.setInspectionItemName(apply.getInspectionItemName());
        record.setInspectionDeptId(apply.getInspectionDeptId());
        record.setInspectionDeptName(deptNameOf(apply.getInspectionDeptId(), apply.getInspectionDeptName()));
        record.setBodyPart(apply.getBodyPart());
        record.setInspectionPurpose(apply.getInspectionPurpose());
        record.setClinicalDiagnosis(apply.getClinicalDiagnosis());
        record.setPrice(apply.getPrice());
        record.setRecordStatus(InsRecordStatusEnum.REGISTERED.getCode()); // 1-已登记
        record.setCreateBy(operatorUser.getRealName());
        record.setCreateTime(LocalDateTime.now());
        bizInspectionRecordMapper.insert(record);
        simlabNotifyClient.notifyAssigned(record);
        return record.getId();
    }

    // 体检联动（批次四期：体检套餐项目落医技执行单）

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<CheckupTechVOs.OrderResult> createCheckupTechOrders(CheckupTechOrderDTO dto) {
        if (dto == null || dto.getCheckupRecordId() == null
                || dto.getItems() == null || dto.getItems().isEmpty()) {
            return List.of();
        }
        LocalDateTime now = TimeUtil.nowSeconds();
        String operator = TextUtil.hasText(dto.getApplyDoctorName()) ? dto.getApplyDoctorName() : "体检中心";

        // 幂等：同一体检登记 + 同一目录项目只落一张执行单（重复登记/重试不会造重复单据）
        Map<Long, BizInspectionRecord> existsIns = bizInspectionRecordMapper.selectList(
                        new LambdaQueryWrapper<BizInspectionRecord>()
                                .eq(BizInspectionRecord::getSourceType, 2)
                                .eq(BizInspectionRecord::getSourceId, dto.getCheckupRecordId()))
                .stream().collect(Collectors.toMap(BizInspectionRecord::getInspectionItemId, r -> r, (a, b) -> a));
        Map<Long, BizLaboratoryRecord> existsLab = bizLaboratoryRecordMapper.selectList(
                        new LambdaQueryWrapper<BizLaboratoryRecord>()
                                .eq(BizLaboratoryRecord::getSourceType, 1)
                                .eq(BizLaboratoryRecord::getSourceId, dto.getCheckupRecordId()))
                .stream().collect(Collectors.toMap(BizLaboratoryRecord::getLaboratoryItemId, r -> r, (a, b) -> a));

        List<CheckupTechVOs.OrderResult> out = new ArrayList<>();
        for (CheckupTechOrderDTO.Item item : dto.getItems()) {
            if (item.getItemId() == null) {
                continue;
            }
            if (Objects.equals(item.getItemSource(), 2)) {
                out.add(createCheckupInspection(dto, item, operator, now, existsIns.get(item.getItemId())));
            } else if (Objects.equals(item.getItemSource(), 1)) {
                out.add(createCheckupLaboratory(dto, item, operator, now, existsLab.get(item.getItemId())));
            }
            // 一般检查（3）不落医技单：没有执行科室与报告环节，仍由体检医生录结果
        }
        return out;
    }

    private CheckupTechVOs.OrderResult createCheckupInspection(CheckupTechOrderDTO dto, CheckupTechOrderDTO.Item item,
                                                               String operator, LocalDateTime now,
                                                               BizInspectionRecord exists) {
        if (exists != null) {
            return toOrderResult(2, item.getItemId(), exists.getId(), exists.getRecordNo(), exists.getRecordStatus());
        }
        SysInspectionItem catalog = sysInspectionItemMapper.selectById(item.getItemId());
        if (catalog == null || (catalog.getDelFlag() != null && catalog.getDelFlag() == 1)) {
            throw new BusinessException("检查项目不存在或已删除：" + TextUtil.trimToEmpty(item.getItemName()));
        }
        BizInspectionRecord record = new BizInspectionRecord();
        record.setRecordNo(redisSequenceService.generateInspectionRecordNo());
        // 体检不走申请单与收费：申请单号留空，靠 source_type/source_id 反查体检登记
        record.setApplyId(0L);
        record.setApplyNo("");
        record.setSourceType(2);
        record.setSourceId(dto.getCheckupRecordId());
        record.setPatientId(dto.getPatientId());
        record.setPatientNo(TextUtil.trimToEmpty(dto.getPatientNo()));
        record.setPatientName(dto.getPatientName());
        record.setGender(dto.getGender());
        record.setAge(dto.getAge());
        record.setVisitDate(dto.getCheckupDate());
        record.setApplyDeptName(TextUtil.trimToEmpty(dto.getApplyDeptName()));
        record.setApplyDoctorName(operator);
        record.setInspectionItemId(catalog.getId());
        record.setInspectionItemCode(TextUtil.trimToEmpty(catalog.getItemCode()));
        record.setInspectionItemName(catalog.getItemName());
        record.setInspectionDeptId(catalog.getDeptId());
        record.setInspectionDeptName(deptNameOf(catalog.getDeptId(), null));
        record.setBodyPart(catalog.getBodyPart());
        record.setInspectionPurpose("健康体检");
        record.setPrice(catalog.getPrice() == null ? item.getPrice() : catalog.getPrice());
        // 体检当天人已在现场：直接置已签到，仿真平台从签到起排队计时
        record.setRecordStatus(InsRecordStatusEnum.SIGNED_IN.getCode());
        record.setCheckInTime(now);
        record.setCreateBy(operator);
        bizInspectionRecordMapper.insert(record);
        simlabNotifyClient.notifyAssigned(record);
        simlabNotifyClient.notifyArrived(record);
        return toOrderResult(2, item.getItemId(), record.getId(), record.getRecordNo(), record.getRecordStatus());
    }

    private CheckupTechVOs.OrderResult createCheckupLaboratory(CheckupTechOrderDTO dto, CheckupTechOrderDTO.Item item,
                                                               String operator, LocalDateTime now,
                                                               BizLaboratoryRecord exists) {
        if (exists != null) {
            return toOrderResult(1, item.getItemId(), exists.getId(), exists.getRecordNo(), exists.getRecordStatus());
        }
        SysLaboratoryItem catalog = sysLaboratoryItemMapper.selectById(item.getItemId());
        if (catalog == null || (catalog.getDelFlag() != null && catalog.getDelFlag() == 1)) {
            throw new BusinessException("检验项目不存在或已删除：" + TextUtil.trimToEmpty(item.getItemName()));
        }
        BizLaboratoryRecord record = new BizLaboratoryRecord();
        record.setRecordNo(redisSequenceService.generateLaboratoryRecordNo());
        record.setApplyId(0L);
        record.setApplyNo("");
        record.setSourceType(1);
        record.setSourceId(dto.getCheckupRecordId());
        record.setPatientId(dto.getPatientId());
        record.setPatientNo(TextUtil.trimToEmpty(dto.getPatientNo()));
        record.setPatientName(dto.getPatientName());
        record.setGender(dto.getGender());
        record.setAge(dto.getAge());
        record.setVisitDate(dto.getCheckupDate());
        record.setApplyDeptName(TextUtil.trimToEmpty(dto.getApplyDeptName()));
        record.setApplyDoctorName(operator);
        record.setLaboratoryItemId(catalog.getId());
        record.setLaboratoryItemCode(TextUtil.trimToEmpty(catalog.getItemCode()));
        record.setLaboratoryItemName(catalog.getItemName());
        record.setLaboratoryDeptId(catalog.getDeptId());
        record.setLaboratoryDeptName(deptNameOf(catalog.getDeptId(), null));
        record.setSpecimenType(TextUtil.trimToEmpty(catalog.getSpecimenType()));
        record.setPrice(catalog.getPrice() == null ? item.getPrice() : catalog.getPrice());
        // 检验要等采样，置已登记即可，采样/接收由检验科推进
        record.setRecordStatus(LabRecordStatusEnum.REGISTERED.getCode());
        record.setCreateBy(operator);
        bizLaboratoryRecordMapper.insert(record);
        return toOrderResult(1, item.getItemId(), record.getId(), record.getRecordNo(), record.getRecordStatus());
    }

    private CheckupTechVOs.OrderResult toOrderResult(Integer techType, Long itemId, Long recordId,
                                                     String recordNo, Integer status) {
        CheckupTechVOs.OrderResult result = new CheckupTechVOs.OrderResult();
        result.setItemId(itemId);
        result.setItemSource(techType);
        result.setTechRecordId(recordId);
        result.setTechRecordNo(recordNo);
        result.setTechRecordType(techType);
        result.setTechRecordStatus(status);
        return result;
    }

    @Override
    public CheckupTechVOs.Snapshot getCheckupTechSnapshot(Integer techType, Long recordId) {
        if (techType == null || recordId == null) {
            return null;
        }
        if (Objects.equals(techType, 2)) {
            BizInspectionRecord record = bizInspectionRecordMapper.selectById(recordId);
            if (record == null) {
                return null;
            }
            CheckupTechVOs.Snapshot snapshot = new CheckupTechVOs.Snapshot();
            snapshot.setTechRecordType(2);
            snapshot.setTechRecordId(record.getId());
            snapshot.setTechRecordNo(record.getRecordNo());
            snapshot.setStatus(record.getRecordStatus());
            snapshot.setConclusion(record.getResultConclusion());
            snapshot.setCheckerName(TextUtil.hasText(record.getAuditBy()) ? record.getAuditBy() : record.getExecuteBy());
            snapshot.setResultTime(firstNonNull(record.getReportTime(), record.getAuditTime(), record.getExecuteTime()));
            return snapshot;
        }
        BizLaboratoryRecord record = bizLaboratoryRecordMapper.selectById(recordId);
        if (record == null) {
            return null;
        }
        CheckupTechVOs.Snapshot snapshot = new CheckupTechVOs.Snapshot();
        snapshot.setTechRecordType(1);
        snapshot.setTechRecordId(record.getId());
        snapshot.setTechRecordNo(record.getRecordNo());
        snapshot.setStatus(record.getRecordStatus());
        snapshot.setConclusion(record.getDiagnosis());
        snapshot.setCheckerName(TextUtil.hasText(record.getAuditBy()) ? record.getAuditBy() : record.getExecuteBy());
        snapshot.setResultTime(firstNonNull(record.getReportTime(), record.getAuditTime(), record.getExecuteTime()));
        List<BizLabResult> details = bizLabResultMapper.selectList(new LambdaQueryWrapper<BizLabResult>()
                .eq(BizLabResult::getRecordId, recordId)
                .orderByAsc(BizLabResult::getSortOrder));
        snapshot.setDetails(details.stream().map(d -> {
            CheckupTechVOs.Detail detail = new CheckupTechVOs.Detail();
            detail.setItemCode(d.getLaboratoryItemCode());
            detail.setItemName(d.getLaboratoryItemName());
            detail.setValue(d.getResultValue());
            detail.setUnit(d.getResultUnit());
            detail.setReferenceRange(d.getReferenceRange());
            // 体检异常口径只有 0正常/1异常/2待查，检验的偏高/偏低/异常统一记 1
            detail.setAbnormalFlag(Objects.equals(d.getAbnormalFlag(), LabAbnormalFlagEnum.NORMAL.getCode()) ? 0 : 1);
            detail.setAbnormalDesc(d.getAbnormalDesc());
            return detail;
        }).collect(Collectors.toList()));
        return snapshot;
    }

    private LocalDateTime firstNonNull(LocalDateTime... values) {
        for (LocalDateTime value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void applySimInspectionResult(SimInspectionResultDTO dto) {
        BizInspectionRecord record = this.getById(dto.getRecordId());
        if (record == null || (record.getDelFlag() != null
                && record.getDelFlag() == DelFlagEnum.DELETED.getCode())) {
            throw new BusinessException("检查记录不存在");
        }
        Integer status = record.getRecordStatus();
        if (InsRecordStatusEnum.REVIEWED.is(status) || InsRecordStatusEnum.PUBLISHED.is(status)
                || InsRecordStatusEnum.CANCELLED.is(status)) {
            throw new BusinessException("检查记录当前状态不允许回写仿真结果");
        }
        // 幂等：同一检查所见被重复回调时直接返回，不重复建报告
        if (InsRecordStatusEnum.RESULTED.is(status)
                && TextUtil.hasText(record.getResultDescription())
                && record.getResultDescription().equals(dto.getResultDescription())) {
            return;
        }

        // 外部回调无登录态：绑系统任务身份填审计四列；业务操作人列记仿真通道，留痕可追溯
        SystemOperatorContext.bindSystemTask();
        try {
            LocalDateTime now = LocalDateTime.now();
            String operator = "system:deviceSim";
            // 执行环节能落到具体机器：设备号进执行人列，报告人仍是仿真通道
            String executeOperator = TextUtil.hasText(dto.getDeviceId())
                    ? TextUtil.cutToNull("deviceSim:" + dto.getDeviceId(), 64)
                    : operator;
            record.setExecuteTime(now);
            record.setExecuteBy(executeOperator);
            record.setReportBy(operator);
            // StudyUID 落 result_image：HIS 单据上能反查到 PACS 里那一组影像
            if (TextUtil.hasText(dto.getStudyUid())) {
                record.setResultImage(TextUtil.cutToNull(dto.getStudyUid(), 500));
            }
            record.setResultDescription(dto.getResultDescription());
            record.setResultConclusion(dto.getResultConclusion());
            record.setRecordStatus(InsRecordStatusEnum.RESULTED.getCode());
            this.updateById(record);

            BizReport report = ensureSimReport(record);
            report.setReportContent(dto.getResultDescription());
            report.setConclusion(dto.getResultConclusion());
            report.setSuggestions(TextUtil.cutToNull(dto.getSuggestions(), 1000));
            report.setPositiveFlag(dto.getPositiveFlag() == null ? 3 : dto.getPositiveFlag());
            report.setIsCritical(0);
            report.setWriteBy(operator);
            report.setWriteById(1L);
            report.setWriteTime(now);
            report.setReportStatus(ReportStatusEnum.PENDING_REVIEW.getCode());
            if (report.getId() == null) {
                report.setReportNo(redisSequenceService.generateReportNo());
                report.setReportVersion(1);
                report.setFilmCount(0);
                bizReportMapper.insert(report);
            } else {
                bizReportMapper.updateById(report);
            }
        } finally {
            SystemOperatorContext.clear();
        }
    }

    /** 取该检查单已有的检查报告；没有则按记录快照新建（待审核，不签 CA）。 */
    private BizReport ensureSimReport(BizInspectionRecord record) {
        BizReport exists = bizReportMapper.selectOne(new LambdaQueryWrapper<BizReport>()
                .eq(BizReport::getRecordId, record.getId())
                .eq(BizReport::getReportType, ReportTypeEnum.INSPECTION.getCode())
                .orderByDesc(BizReport::getId)
                .last("LIMIT 1"));
        if (exists != null) {
            return exists;
        }
        BizReport report = new BizReport();
        report.setReportType(ReportTypeEnum.INSPECTION.getCode());
        report.setRecordId(record.getId());
        report.setRecordNo(record.getRecordNo());
        report.setPatientId(record.getPatientId());
        report.setPatientNo(record.getPatientNo());
        report.setPatientName(record.getPatientName());
        report.setGender(record.getGender());
        report.setAge(record.getAge());
        report.setVisitDate(record.getVisitDate());
        report.setItemName(record.getInspectionItemName());
        report.setExamDeptName(record.getInspectionDeptName());
        report.setApplyDeptName(record.getApplyDeptName());
        report.setApplyDoctorId(record.getApplyDoctorId());
        report.setApplyDoctorName(record.getApplyDoctorName());
        report.setClinicalDiagnosis(record.getClinicalDiagnosis());
        return report;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long ensureLaboratoryRecordFromApply(Long applyId) {
        if (applyId == null) {
            throw new BusinessException("检验申请单ID为空，无法生成检验记录");
        }
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizLaboratoryRecord exists = bizLaboratoryRecordMapper.selectOne(new LambdaQueryWrapper<BizLaboratoryRecord>()
                .eq(BizLaboratoryRecord::getApplyId, applyId)
                .orderByAsc(BizLaboratoryRecord::getId)
                .last("LIMIT 1"));
        if (exists != null) {
            if (LabRecordStatusEnum.CANCELLED.getCode() == (exists.getRecordStatus() == null ? -1 : exists.getRecordStatus())) {
                bizLaboratoryRecordMapper.update(null, new LambdaUpdateWrapper<BizLaboratoryRecord>()
                        .eq(BizLaboratoryRecord::getId, exists.getId())
                        .set(BizLaboratoryRecord::getRecordStatus, LabRecordStatusEnum.REGISTERED.getCode())
                        .set(BizLaboratoryRecord::getCancelTime, null)
                        .set(BizLaboratoryRecord::getCancelReason, null)
                        .set(BizLaboratoryRecord::getSpecimenStatus, 1));
                log.info("[检验记录] 申请单 {} 的检验记录 {} 曾被取消，本次缴费将其复活为「已登记」",
                        applyId, exists.getRecordNo());
                return exists.getId();
            }
            log.info("[检验记录] 申请单 {} 已存在检验记录 {}（id={}），跳过重复生成",
                    applyId, exists.getRecordNo(), exists.getId());
            return exists.getId();
        }

        LaboratoryApplyBriefVO apply = emrApplyFacadeService.getLaboratoryApplyById(applyId);
        if (apply == null) {
            throw new BusinessException("未能找到对应的检验申请数据");
        }

        BizLaboratoryRecord record = new BizLaboratoryRecord();
        record.setRecordNo(redisSequenceService.generateLaboratoryRecordNo());
        record.setApplyId(apply.getId());
        record.setApplyNo(apply.getApplyNo());
        record.setPatientId(apply.getPatientId());
        record.setPatientNo(apply.getPatientNo());
        record.setPatientName(apply.getPatientName());
        record.setGender(apply.getGender());
        record.setAge(apply.getAge());
        record.setVisitDate(apply.getVisitDate());
        record.setApplyDeptId(apply.getDeptId());
        record.setApplyDeptName(apply.getDeptName());
        record.setApplyDoctorId(apply.getDoctorId());
        record.setApplyDoctorName(apply.getDoctorName());
        record.setLaboratoryItemId(apply.getLaboratoryItemId());
        record.setLaboratoryItemCode(apply.getLaboratoryItemCode());
        record.setLaboratoryItemName(apply.getLaboratoryItemName());
        record.setLaboratoryDeptId(apply.getLaboratoryDeptId());
        record.setLaboratoryDeptName(deptNameOf(apply.getLaboratoryDeptId(), apply.getLaboratoryDeptName()));
        record.setSpecimenType(apply.getSpecimenType());
        record.setPrice(apply.getPrice());
        record.setRecordStatus(LabRecordStatusEnum.REGISTERED.getCode()); // 1-已登记
        record.setCreateBy(operatorUser.getRealName());
        record.setCreateTime(LocalDateTime.now());
        bizLaboratoryRecordMapper.insert(record);
        return record.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelInspectionByApplyId(Long applyId, String reason) {
        if (applyId == null) {
            return false;
        }
        BizInspectionRecord record = this.getOne(new LambdaQueryWrapper<BizInspectionRecord>()
                .eq(BizInspectionRecord::getApplyId, applyId)
                .orderByAsc(BizInspectionRecord::getId), false);
        if (record == null) {
            return false;
        }
        if (InsRecordStatusEnum.CANCELLED.getCode().equals(record.getRecordStatus())) {
            return false;
        }
        // 已开始执行的检查不允许靠「退费」抹掉：检查已经做了、报告可能已经出了，
        // 那不是退费能解决的问题，得走作废/冲红流程。这里宁可报错也不静默放过。
        if (record.getRecordStatus() != null
                && record.getRecordStatus() >= InsRecordStatusEnum.CHECKING.getCode()) {
            throw new BusinessException("检查记录 " + record.getRecordNo() + " 已开始执行（"
                    + InsRecordStatusEnum.fromCode(record.getRecordStatus()).getDesc()
                    + "），不允许退费；如确需取消请走检查作废流程");
        }
        this.update(new LambdaUpdateWrapper<BizInspectionRecord>()
                .eq(BizInspectionRecord::getId, record.getId())
                .set(BizInspectionRecord::getRecordStatus, InsRecordStatusEnum.CANCELLED.getCode())
                .set(BizInspectionRecord::getCancelTime, LocalDateTime.now())
                .set(BizInspectionRecord::getCancelReason, reason));
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelCheckupTechOrders(Long checkupRecordId, String reason) {
        if (checkupRecordId == null) {
            return;
        }
        LocalDateTime now = TimeUtil.nowSeconds();
        List<BizInspectionRecord> inspections = bizInspectionRecordMapper.selectList(
                new LambdaQueryWrapper<BizInspectionRecord>()
                        .eq(BizInspectionRecord::getSourceType, 2)
                        .eq(BizInspectionRecord::getSourceId, checkupRecordId));
        for (BizInspectionRecord record : inspections) {
            Integer status = record.getRecordStatus();
            // 已出结果/已审核/已发布的不动：报告已经进了档案，删登记不能连带抹掉
            if (status == null || status >= InsRecordStatusEnum.RESULTED.getCode()
                    || status.equals(InsRecordStatusEnum.CANCELLED.getCode())) {
                continue;
            }
            this.update(new LambdaUpdateWrapper<BizInspectionRecord>()
                    .eq(BizInspectionRecord::getId, record.getId())
                    .set(BizInspectionRecord::getRecordStatus, InsRecordStatusEnum.CANCELLED.getCode())
                    .set(BizInspectionRecord::getCancelTime, now)
                    .set(BizInspectionRecord::getCancelReason, reason));
        }
        List<BizLaboratoryRecord> laboratories = bizLaboratoryRecordMapper.selectList(
                new LambdaQueryWrapper<BizLaboratoryRecord>()
                        .eq(BizLaboratoryRecord::getSourceType, 1)
                        .eq(BizLaboratoryRecord::getSourceId, checkupRecordId));
        for (BizLaboratoryRecord record : laboratories) {
            Integer status = record.getRecordStatus();
            if (status == null || status >= LabRecordStatusEnum.RESULTED.getCode()
                    || status.equals(LabRecordStatusEnum.CANCELLED.getCode())) {
                continue;
            }
            bizLaboratoryRecordMapper.update(null, new LambdaUpdateWrapper<BizLaboratoryRecord>()
                    .eq(BizLaboratoryRecord::getId, record.getId())
                    .set(BizLaboratoryRecord::getRecordStatus, LabRecordStatusEnum.CANCELLED.getCode())
                    .set(BizLaboratoryRecord::getCancelTime, now)
                    .set(BizLaboratoryRecord::getCancelReason, reason));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelLaboratoryByApplyId(Long applyId, String reason) {
        if (applyId == null) {
            return false;
        }
        BizLaboratoryRecord record = bizLaboratoryRecordMapper.selectOne(new LambdaQueryWrapper<BizLaboratoryRecord>()
                .eq(BizLaboratoryRecord::getApplyId, applyId)
                .orderByAsc(BizLaboratoryRecord::getId)
                .last("LIMIT 1"));
        if (record == null) {
            return false;
        }
        if (record.getRecordStatus() != null
                && record.getRecordStatus() == LabRecordStatusEnum.CANCELLED.getCode()) {
            return false;
        }
        // 检验口径：2 已采样之后就算「已经做了」（标本都抽了），只能走作废
        if (record.getRecordStatus() != null
                && record.getRecordStatus() >= LabRecordStatusEnum.SAMPLED.getCode()) {
            throw new BusinessException("检验记录 " + record.getRecordNo() + " 已开始执行（"
                    + LabRecordStatusEnum.fromCode(record.getRecordStatus()).getDescription()
                    + "），不允许退费；如确需取消请走检验作废流程");
        }
        bizLaboratoryRecordMapper.update(null, new LambdaUpdateWrapper<BizLaboratoryRecord>()
                .eq(BizLaboratoryRecord::getId, record.getId())
                .set(BizLaboratoryRecord::getRecordStatus, LabRecordStatusEnum.CANCELLED.getCode())
                .set(BizLaboratoryRecord::getSpecimenStatus, 6) // 已退回
                .set(BizLaboratoryRecord::getCancelTime, LocalDateTime.now())
                .set(BizLaboratoryRecord::getCancelReason, reason));
        return true;
    }

}
