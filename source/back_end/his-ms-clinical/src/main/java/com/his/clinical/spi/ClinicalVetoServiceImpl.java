package com.his.clinical.spi;

import com.his.clinical.support.DiagnosisFitPolicy;
import com.his.clinical.support.DiagnosisFitQuery;
import com.his.clinical.support.DiagnosisFitVerdict;
import com.his.clinical.support.QcRuleEngine;
import com.his.clinical.support.QcSnapshot;
import com.his.clinical.vo.QcIssueVO;
import com.his.clinical.vo.QcResultVO;
import com.his.common.enums.QcRuleEncounterEnum;
import com.his.common.enums.QcRuleStageEnum;
import com.his.common.enums.QcRuleEnum;
import com.his.common.enums.QcSeverityEnum;
import com.his.common.enums.RecordQcTypeEnum;
import com.his.spi.dto.ClinicalFactCheckDTO;
import com.his.spi.service.ClinicalVetoService;
import com.his.spi.service.InpatientFacadeService;
import com.his.spi.vo.ClinicalRuleHitVO;
import com.his.spi.vo.InpatientRecordBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 临床规则否决端口实现（规则判定宿主模块）。
 *
 * <p>只注入规则引擎与判定策略两个支撑组件，不注入本模块的编排 Service —— 端口实现必须是叶子，
 * 否则任何调用方（住院提交、出院办理）都会被拖进整张服务图。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClinicalVetoServiceImpl implements ClinicalVetoService {

    /**
     * 规则编码 → 病历质控规则：严重度、名称都以质控规则清单为唯一来源，
     * 不在这里另抄一份级别表（抄了就会和质控页说的不是一回事）。
     */
    private static final Map<String, QcRuleEnum> RULE_OF_CODE = buildRuleIndex();

    private final QcRuleEngine qcRuleEngine;

    private final DiagnosisFitPolicy diagnosisFitPolicy;

    private final InpatientFacadeService inpatientFacadeService;

    private static Map<String, QcRuleEnum> buildRuleIndex() {
        Map<String, QcRuleEnum> map = new LinkedHashMap<>();
        map.put(DiagnosisFitPolicy.GENDER_DIAG_RULE_CODE, QcRuleEnum.L01);
        map.put(DiagnosisFitPolicy.AGE_DIAG_RULE_CODE, QcRuleEnum.L07);
        map.put(DiagnosisFitPolicy.EXCL_DIAG_RULE_CODE, QcRuleEnum.L08);
        map.put(DiagnosisFitPolicy.MAIN_DIAG_RULE_CODE, QcRuleEnum.L10);
        map.put(DiagnosisFitPolicy.DEPT_GENDER_RULE_CODE, QcRuleEnum.L11);
        map.put(DiagnosisFitPolicy.DEPT_AGE_RULE_CODE, QcRuleEnum.L12);
        map.put(DiagnosisFitPolicy.ALLERGY_RX_RULE_CODE, QcRuleEnum.L13);
        map.put(DiagnosisFitPolicy.GENDER_ITEM_RULE_CODE, QcRuleEnum.L14);
        map.put(DiagnosisFitPolicy.GENDER_HISTORY_RULE_CODE, QcRuleEnum.L15);
        return Map.copyOf(map);
    }

    @Override
    public List<ClinicalRuleHitVO> inspectInpatientRecord(Long recordId) {
        if (recordId == null) {
            return List.of();
        }
        InpatientRecordBriefVO brief = inpatientFacadeService.getInpatientRecord(recordId);
        if (brief == null) {
            // 文书查不到就不判：这是数据问题，硬拦会让"文书已被删"变成"提交永远失败"
            log.warn("[临床规则] 住院文书不存在，跳过否决项检查 recordId={}", recordId);
            return List.of();
        }
        QcSnapshot snapshot = QcSnapshot.ofInpatient(brief);
        // 住院用药走医嘱、检查检验也走医嘱，不进门诊的处方/检查申请单；
        // 检查检验这条事实能在住院侧按 admissionId 取到，就补进去（不然男性开子宫附件永远判不出来），
        // 用药这条留空：出院带药在出院单上，由出院闸按 medicationGuide 单独判
        snapshot.setPrescriptionDrugs(List.of());
        snapshot.setInspectionItems(inpatientFacadeService.listExamOrderItemNames(brief.getAdmissionId()));
        QcResultVO result = qcRuleEngine.inspect(snapshot, RecordQcTypeEnum.COMPREHENSIVE.getCode());
        List<ClinicalRuleHitVO> hits = new ArrayList<>();
        for (QcIssueVO issue : result.getIssues()) {
            if (issue.getSeverity() == null || issue.getSeverity() != QcSeverityEnum.FATAL.getCode()) {
                continue;
            }
            ClinicalRuleHitVO hit = new ClinicalRuleHitVO();
            hit.setRuleCode(issue.getRuleCode());
            hit.setRuleName(issue.getRuleName());
            hit.setSeverity(issue.getSeverity());
            hit.setMessage(issue.getErrorDetail());
            hits.add(hit);
        }
        return hits;
    }

    @Override
    public List<ClinicalRuleHitVO> checkClinicalFacts(ClinicalFactCheckDTO facts) {
        List<ClinicalRuleHitVO> hits = new ArrayList<>();
        if (facts == null) {
            return hits;
        }
        DiagnosisFitQuery query = toQuery(facts);
        // 七类判定全跑：数据缺的维度各自返回"无法判定"，不会互相顶替
        addHit(hits, diagnosisFitPolicy.judgeGender(query));
        addHit(hits, diagnosisFitPolicy.judgeAge(query));
        addHit(hits, diagnosisFitPolicy.judgeExclusion(query));
        addHit(hits, diagnosisFitPolicy.judgeMainDiagnosisType(query));
        addHit(hits, diagnosisFitPolicy.judgeDeptGender(query));
        addHit(hits, diagnosisFitPolicy.judgeDeptAge(query));
        addHit(hits, diagnosisFitPolicy.judgeAllergy(query));
        addHit(hits, diagnosisFitPolicy.judgeItemGender(query));
        addHit(hits, diagnosisFitPolicy.judgeHistoryGender(query));
        return hits;
    }

    @Override
    public List<ClinicalRuleHitVO> checkExamItemGender(ClinicalFactCheckDTO facts) {
        List<ClinicalRuleHitVO> hits = new ArrayList<>();
        if (facts == null) {
            return hits;
        }
        // 开立医嘱这一层只判这一条：其余维度此刻没有事实，跑了也只会返回"无法判定"
        addHit(hits, diagnosisFitPolicy.judgeItemGender(toQuery(facts)));
        return hits;
    }

    private void addHit(List<ClinicalRuleHitVO> hits, DiagnosisFitVerdict verdict) {
        if (verdict == null || !verdict.isConflict()) {
            return;
        }
        QcRuleEnum rule = RULE_OF_CODE.get(verdict.getRuleCode());
        ClinicalRuleHitVO hit = new ClinicalRuleHitVO();
        hit.setRuleCode(verdict.getRuleCode());
        hit.setRuleName(rule == null ? verdict.getRuleCode() : rule.getName());
        hit.setSeverity(rule == null ? QcSeverityEnum.MAJOR.getCode() : rule.getSeverity().getCode());
        hit.setTerm(verdict.getHitTerm());
        hit.setMessage(verdict.getMessage());
        hits.add(hit);
    }

    private DiagnosisFitQuery toQuery(ClinicalFactCheckDTO facts) {
        DiagnosisFitQuery query = new DiagnosisFitQuery();
        query.setGender(facts.getGender());
        query.setAge(facts.getAge());
        query.setBirthDate(facts.getBirthDate());
        query.setDeptId(facts.getDeptId());
        query.setDeptName(facts.getDeptName());
        query.setDiagnosisName(facts.getDiagnosisText());
        query.setIcdCode(facts.getIcdCode());
        query.setMainDiagnosisName(facts.getMainDiagnosisName());
        query.setMainDiagnosisCode(facts.getMainDiagnosisCode());
        query.setPastHistory(facts.getPastHistory());
        query.setAllergyHistory(facts.getAllergyHistory());
        query.setPrescriptionDrugs(facts.getDrugs());
        query.setInspectionItems(facts.getItems());
        QcRuleEncounterEnum encounter = QcRuleEncounterEnum.fromCode(facts.getEncounter());
        query.setEncounter(encounter == null ? QcRuleEncounterEnum.INPATIENT : encounter);
        QcRuleStageEnum stage = QcRuleStageEnum.fromCode(facts.getStage());
        query.setStage(stage == null ? QcRuleStageEnum.DURING : stage);
        query.setBizDate(LocalDate.now());
        return query;
    }
}
