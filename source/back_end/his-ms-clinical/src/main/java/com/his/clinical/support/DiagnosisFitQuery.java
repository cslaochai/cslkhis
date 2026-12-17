package com.his.clinical.support;

import com.his.common.enums.QcRecordSourceEnum;
import com.his.common.enums.QcRuleEncounterEnum;
import com.his.common.enums.QcRuleStageEnum;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 诊断适配判定的入参：被查的诊断 + 患者人口学特征 + 业务场景。
 *
 * <p>判定逻辑不读库、不依赖快照类型，业务场景（就诊类型、触发环节、业务日期、
 * 科室）全部由调用方给出，同一套逻辑才能在门诊结诊、医保稽核、病案归档复用。
 */
@Data
public class DiagnosisFitQuery {

    /**
     * ICD-10 诊断编码（可空；编码段类规则靠它命中）
     */
    private String icdCode;

    /**
     * 诊断名称/文本（门诊取诊断文本，缺失时退回诊断名称）
     */
    private String diagnosisName;

    /**
     * 病案首页主要诊断编码（住院主诊类型规则用；门诊为空）
     */
    private String mainDiagnosisCode;

    /**
     * 病案首页主要诊断名称（住院主诊类型规则用；门诊为空）
     */
    private String mainDiagnosisName;

    /**
     * 患者性别（1-男 2-女 9-未知）
     */
    private Integer gender;

    /**
     * 患者年龄（岁；病历快照只有岁，月/天精度须另给出生日期）
     */
    private Integer age;

    /**
     * 出生日期（可空；缺它时按"月/天"配置的年龄规则无法判定）
     */
    private LocalDate birthDate;

    /**
     * 过敏史原文（过敏史—处方规则的左值来源）
     */
    private String allergyHistory;

    /**
     * 既往史原文（性别—既往史规则的被查文本）
     */
    private String pastHistory;

    /**
     * 本次就诊处方药品名（含通用名）
     */
    private List<String> prescriptionDrugs;

    /**
     * 本次就诊检查/检验项目名
     */
    private List<String> inspectionItems;

    /**
     * 就诊科室ID（用于规则排除科室；可空=不按科室排除）
     */
    private Long deptId;

    /**
     * 就诊科室名称（科室适配规则按名称关键词匹配：妇科/产科/儿科/男科）
     */
    private String deptName;

    /**
     * 就诊类型（1-门诊 2-住院 3-急诊）
     */
    private QcRuleEncounterEnum encounter;

    /**
     * 触发环节（1-事前 2-事中 3-事后）
     */
    private QcRuleStageEnum stage;

    /**
     * 业务日期（判定规则生效期；空则按当天）
     */
    private LocalDate bizDate;

    /**
     * 由质控快照构造：门诊与住院共用，来源决定就诊类型。
     */
    public static DiagnosisFitQuery of(QcSnapshot snapshot) {
        DiagnosisFitQuery query = new DiagnosisFitQuery();
        query.setIcdCode(snapshot.getDiagnosisCode());
        query.setDiagnosisName(snapshot.getDiagnosisText());
        query.setMainDiagnosisCode(snapshot.getMainDiagnosisCode());
        query.setMainDiagnosisName(snapshot.getMainDiagnosisName());
        query.setGender(snapshot.getGender());
        query.setAge(snapshot.getAge());
        query.setDeptId(snapshot.getDeptId());
        query.setDeptName(snapshot.getDeptName());
        query.setAllergyHistory(snapshot.getAllergyHistory());
        query.setPastHistory(snapshot.getPastHistory());
        query.setPrescriptionDrugs(snapshot.getPrescriptionDrugs());
        query.setInspectionItems(snapshot.getInspectionItems());
        query.setEncounter(snapshot.getSource() == QcRecordSourceEnum.OUTPATIENT
                ? QcRuleEncounterEnum.OUTPATIENT : QcRuleEncounterEnum.INPATIENT);
        // 结诊定稿与质控页都属于"事中/事后"：规则铺底用 2,3，两个入口都能生效
        query.setStage(QcRuleStageEnum.DURING);
        query.setBizDate(snapshot.getRecordTime() == null ? LocalDate.now() : snapshot.getRecordTime().toLocalDate());
        return query;
    }
}
