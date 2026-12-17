package com.his.clinical.support;

import com.his.clinical.entity.BizMedicalRecord;
import com.his.common.enums.InpatientRecordTypeEnum;
import com.his.common.enums.QcRecordSourceEnum;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.spi.vo.InpatientRecordBriefVO;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 质控对象快照 —— 把门诊病历与住院文书归一成同一套被检查字段。
 */
@Data
public class QcSnapshot {

    private QcRecordSourceEnum source;

    private Long recordId;

    private String recordNo;

    private Long patientId;

    private String patientName;

    private Integer gender;

    private Integer age;

    /**
     * 就诊科室ID（用于规则库的排除科室判定；门诊取病历归属科室）
     */
    private Long deptId;

    private String deptName;

    private Long doctorId;

    private String doctorName;

    /**
     * 住院文书类型；门诊病历为 null
     */
    private Integer recordType;

    private Integer recordStatus;

    /**
     * 电子签名状态（0-未签名 1-已签名）；门诊病历为 null（不适用）
     */
    private Integer signStatus;

    private String chiefComplaint;

    private String presentIllness;

    private String pastHistory;

    private String allergyHistory;

    private String diagnosisName;

    private String diagnosisCode;

    /**
     * 诊断文本（门诊取 diagnosis，住院取 diagnosis_name），用于性别-诊断矛盾检查
     */
    private String diagnosisText;

    private String treatmentPlan;

    /**
     * 本次就诊处方药品名（结诊前按病历ID查，用于过敏史—处方、配伍类规则）
     */
    private List<String> prescriptionDrugs;

    /**
     * 本次就诊检查/检验项目名（结诊前按病历ID查，用于项目—性别/年龄类规则）
     */
    private List<String> inspectionItems;

    /**
     * 文书正文（仅住院）
     */
    private String courseNote;

    private String recordTitle;

    private BigDecimal temperature;

    private Integer pulse;

    private Integer respiration;

    private Integer systolicPressure;

    private Integer diastolicPressure;

    private LocalDateTime recordTime;

    private LocalDateTime submitTime;

    private LocalDateTime archiveTime;

    /**
     * 入院时间（住院登记）
     */
    private LocalDateTime admissionTime;

    /**
     * 出院时间（未出院为 null）
     */
    private LocalDateTime dischargeTime;

    /**
     * 病案首页主诊断
     */
    private String mainDiagnosisName;

    private String mainDiagnosisCode;

    /**
     * 病案首页入院途径 / 离院方式
     */
    private Integer admitWay;

    private Integer dischargeWay;

    /**
     * 门诊病历快照
     */
    public static QcSnapshot ofOutpatient(BizMedicalRecord r) {
        QcSnapshot s = new QcSnapshot();
        s.source = QcRecordSourceEnum.OUTPATIENT;
        s.recordId = r.getId();
        s.recordNo = r.getRecordNo();
        s.patientId = r.getPatientId();
        s.patientName = r.getPatientName();
        s.gender = r.getGender();
        s.age = r.getAge();
        s.deptId = r.getDeptId();
        s.deptName = r.getDeptName();
        s.doctorId = r.getDoctorId();
        s.doctorName = r.getDoctorName();
        s.recordType = null;
        s.recordStatus = r.getRecordStatus();
        s.chiefComplaint = r.getChiefComplaint();
        s.presentIllness = r.getPresentIllness();
        s.pastHistory = r.getPastHistory();
        s.allergyHistory = r.getAllergyHistory();
        s.diagnosisName = r.getDiagnosisName();
        s.diagnosisCode = r.getDiagnosisCode();
        // 门诊的 diagnosis 是诊断文本；缺失时退回 diagnosis_name
        s.diagnosisText = TextUtil.hasText(r.getDiagnosis()) ? r.getDiagnosis() : r.getDiagnosisName();
        s.treatmentPlan = r.getTreatmentPlan();
        s.temperature = parseDecimal(r.getTemperature());
        s.pulse = parseInteger(r.getPulse());
        s.respiration = parseInteger(r.getRespiration());
        s.systolicPressure = parseInteger(r.getSystolicPressure());
        s.diastolicPressure = parseInteger(r.getDiastolicPressure());
        // 门诊没有 record_time，就诊日期即记录时间
        s.recordTime = TimeUtil.dayStart(r.getVisitDate());
        s.submitTime = r.getSubmitTime();
        // 门诊没有归档时间列（归档另记病历归档），留空即"未归档"，
        // 归档类规则（L05/L06）本来也只适用于住院文书
        s.archiveTime = null;
        return s;
    }

    /**
     * 住院文书快照
     */
    public static QcSnapshot ofInpatient(InpatientRecordBriefVO r) {
        QcSnapshot s = new QcSnapshot();
        s.source = QcRecordSourceEnum.INPATIENT;
        s.recordId = r.getId();
        s.recordNo = r.getRecordNo();
        s.patientId = r.getPatientId();
        s.patientName = r.getPatientName();
        s.gender = r.getGender();
        s.age = r.getAge();
        s.deptId = r.getDeptId();
        s.deptName = r.getDeptName();
        s.doctorId = r.getDoctorId();
        s.doctorName = r.getDoctorName();
        s.recordType = r.getRecordType();
        s.recordStatus = r.getRecordStatus();
        // 电子签名：0 未签名 / 1 已签名；门诊病历无此列（签章走另一套），保持 null 即不适用
        s.signStatus = r.getSignStatus();
        s.chiefComplaint = r.getChiefComplaint();
        s.presentIllness = r.getPresentIllness();
        s.pastHistory = r.getPastHistory();
        s.allergyHistory = r.getAllergyHistory();
        s.diagnosisName = r.getDiagnosisName();
        s.diagnosisCode = r.getDiagnosisCode();
        s.diagnosisText = r.getDiagnosisName();
        s.treatmentPlan = r.getTreatmentPlan();
        s.courseNote = r.getCourseNote();
        s.recordTitle = r.getRecordTitle();
        s.temperature = r.getTemperature();
        s.pulse = r.getPulse();
        s.respiration = r.getRespiration();
        s.systolicPressure = r.getSystolicPressure();
        s.diastolicPressure = r.getDiastolicPressure();
        s.recordTime = r.getRecordTime();
        s.submitTime = r.getSubmitTime();
        s.archiveTime = r.getArchiveTime();
        // 时限规则要入院/出院时间，首页规则要首页关键项；两者都来自住院侧补出的字段
        s.admissionTime = r.getAdmissionTime();
        s.dischargeTime = r.getDischargeTime();
        s.mainDiagnosisName = r.getMainDiagnosisName();
        s.mainDiagnosisCode = r.getMainDiagnosisCode();
        s.admitWay = r.getAdmitWay();
        s.dischargeWay = r.getDischargeWay();
        return s;
    }

    private static BigDecimal parseDecimal(String text) {
        if (!TextUtil.hasText(text)) {
            return null;
        }
        try {
            return new BigDecimal(text.trim());
        } catch (NumberFormatException ex) {
            // 自由文本（如「36.5℃」）解析不了就视为未记录，不要当成越界
            return null;
        }
    }

    private static Integer parseInteger(String text) {
        if (!TextUtil.hasText(text)) {
            return null;
        }
        // 先原样试，再剥掉非数字字符试（「72次/分」）
        String trimmed = text.trim();
        try {
            return Integer.valueOf(trimmed);
        } catch (NumberFormatException ignored) {
            String digits = trimmed.replaceAll("[^0-9-]", "");
            if (digits.isEmpty() || "-".equals(digits)) {
                return null;
            }
            try {
                return Integer.valueOf(digits);
            } catch (NumberFormatException ex) {
                return null;
            }
        }
    }

    /**
     * 是否为住院入院记录（record_type = 1）
     */
    public boolean isInpatientEntry() {
        return source == QcRecordSourceEnum.INPATIENT && recordType != null && recordType == 1;
    }

    /**
     * 是否为住院记录类文书（非入院记录）
     */
    public boolean isInpatientNote() {
        return source == QcRecordSourceEnum.INPATIENT && !isInpatientEntry();
    }

    /**
     * 文书类型中文名，用于问题描述里定位"是哪份文书"
     */
    public String recordTypeText() {
        if (source == QcRecordSourceEnum.OUTPATIENT) {
            return "门诊病历";
        }
        return recordType == null ? "住院文书" : InpatientRecordTypeEnum.getLabel(recordType);
    }
}
