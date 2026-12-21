package com.his.clinical.spi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.clinical.entity.BizQualityControlIssue;
import com.his.clinical.mapper.BizQualityControlIssueMapper;
import com.his.clinical.service.QcStoreService;
import com.his.clinical.support.QcOperator;
import com.his.clinical.support.QcSnapshot;
import com.his.clinical.vo.QcIssueVO;
import com.his.clinical.vo.QcResultVO;
import com.his.common.enums.QcDimensionEnum;
import com.his.common.enums.QcRecordSourceEnum;
import com.his.common.enums.QcRuleEnum;
import com.his.common.enums.QcSeverityEnum;
import com.his.common.enums.QcTriggerSourceEnum;
import com.his.common.enums.RecordQcTypeEnum;
import com.his.common.enums.InpatientRecordTypeEnum;
import com.his.spi.dto.QcMissingDischargeRecordDTO;
import com.his.spi.service.QcMissingDischargeRecordFacadeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 病案时限缺陷登记实现：把「出院记录整份没建」落成一张 F08 质控单。
 *
 * <p>为什么挂病案首页：出院记录缺失时不存在任何文书主键，缺陷属于整份病案
 * （record_source=INPAT_SUMMARY，record_id=首页ID），与 doc 级质控分开，不去伪造一份空文书。
 *
 * <p>为什么不跑 QcRuleEngine：引擎按文书字段逐条判，没有文书的病例它无从下手；
 * 这里只登记一条已确认的时限缺陷，结论口径（扣分、甲乙级、通过线）仍沿用引擎那一把尺子。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QcMissingDischargeRecordFacadeServiceImpl implements QcMissingDischargeRecordFacadeService {

    /**
     * 系统操作人（与定时补扫同一身份口径：让人一眼看出这张单是哪个任务开的）
     */
    private static final String SYSTEM_OPERATOR = "system:qcAutoRescan";
    private static final Long SYSTEM_EMPLOYEE_ID = 0L;

    /**
     * 满分与甲/乙级分数线，逐字对齐 QcRuleEngine（100 / 90 / 75）；乙级线同时是「通过」线
     */
    private static final int FULL_SCORE = 100;
    private static final int GRADE_A_SCORE = 90;
    private static final int GRADE_B_SCORE = 75;

    private final QcStoreService qcStoreService;

    private final BizQualityControlIssueMapper issueMapper;

    @Override
    public boolean reportMissingDischargeRecord(QcMissingDischargeRecordDTO dto) {
        if (dto == null || dto.getSummaryId() == null || dto.getPatientId() == null) {
            log.warn("[病案时限缺陷] 入参不完整，跳过（admissionId={}）", dto == null ? null : dto.getAdmissionId());
            return false;
        }
        // 幂等：同一份病案首页已有 F08 明细就不再开单，否则每小时扫一次就是每小时一张重复质控单
        Long exists = issueMapper.selectCount(new LambdaQueryWrapper<BizQualityControlIssue>()
                .eq(BizQualityControlIssue::getRecordSource, QcRecordSourceEnum.INPAT_SUMMARY.getCode())
                .eq(BizQualityControlIssue::getRecordId, dto.getSummaryId())
                .eq(BizQualityControlIssue::getRuleCode, QcRuleEnum.F08.getCode()));
        if (exists != null && exists > 0) {
            return false;
        }

        QcSnapshot snapshot = new QcSnapshot();
        snapshot.setSource(QcRecordSourceEnum.INPAT_SUMMARY);
        snapshot.setRecordId(dto.getSummaryId());
        snapshot.setRecordNo(dto.getAdmissionNo());
        snapshot.setPatientId(dto.getPatientId());
        snapshot.setPatientName(dto.getPatientName());
        snapshot.setDeptId(dto.getDeptId());
        snapshot.setDeptName(dto.getDeptName());
        snapshot.setDoctorId(dto.getDoctorId());
        snapshot.setDoctorName(dto.getDoctorName());
        snapshot.setRecordType(InpatientRecordTypeEnum.DISCHARGE_RECORD.getCode());
        snapshot.setDischargeTime(dto.getDischargeTime());

        long overdueHours = dto.getOverdueHours() == null ? 24L : Math.max(dto.getOverdueHours(), 24L);
        QcIssueVO issue = QcIssueVO.of(QcRuleEnum.F08,
                String.format("患者已出院 %d 小时，该住院一份出院记录都没有建立，"
                        + "超出「出院后 24 小时内完成」的规范时限", overdueHours),
                "biz_inpatient_record 中该住院不存在 record_type=7 的文书");

        QcResultVO result = new QcResultVO();
        result.setRecordSource(snapshot.getSource().getCode());
        result.setRecordId(snapshot.getRecordId());
        result.setRecordNo(snapshot.getRecordNo());
        result.setPatientId(snapshot.getPatientId());
        result.setPatientName(snapshot.getPatientName());
        result.setDeptName(snapshot.getDeptName());
        result.setRecordType(snapshot.getRecordType());
        result.setRecordTypeText(snapshot.recordTypeText());
        result.setDimensions(List.of(QcDimensionEnum.REGULARITY.getCode()));
        result.setIssues(List.of(issue));
        result.setIssueCount(1);
        int deduct = QcSeverityEnum.MAJOR.getDeduct();
        int score = Math.max(0, FULL_SCORE - deduct);
        result.setScore(score);
        result.setSeverityMax(QcSeverityEnum.MAJOR.getCode());
        // 重要缺陷不是否决项：按引擎口径仍是「通过」，只是扣分后可能从甲级掉到乙级
        result.setVetoCount(0);
        result.setPass(score >= GRADE_B_SCORE);
        result.setGrade(score >= GRADE_A_SCORE ? "甲" : (score >= GRADE_B_SCORE ? "乙" : "丙"));
        result.setSummary(String.format("命中 1 条时限缺陷（否决项 0 条），得分 %d 分，质量等级%s级",
                score, result.getGrade()));

        qcStoreService.save(snapshot, result, RecordQcTypeEnum.COMPREHENSIVE.getCode(),
                QcTriggerSourceEnum.AUTO_RESCAN, new QcOperator(SYSTEM_EMPLOYEE_ID, SYSTEM_OPERATOR));
        log.info("[病案时限缺陷] 已登记 F08 质控单：admissionId={} summaryId={} 超时 {} 小时",
                dto.getAdmissionId(), dto.getSummaryId(), overdueHours);
        return true;
    }
}
