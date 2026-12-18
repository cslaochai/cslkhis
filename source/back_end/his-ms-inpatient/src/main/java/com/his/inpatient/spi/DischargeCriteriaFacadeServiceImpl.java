package com.his.inpatient.spi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.his.common.util.TextUtil;
import com.his.inpatient.entity.BizAdmission;
import com.his.inpatient.entity.BizDischargeAssessment;
import com.his.inpatient.entity.BizDischargeCriteria;
import com.his.inpatient.entity.BizInpatientDiagnosis;
import com.his.inpatient.mapper.BizAdmissionMapper;
import com.his.inpatient.mapper.BizDischargeAssessmentMapper;
import com.his.inpatient.mapper.BizDischargeCriteriaMapper;
import com.his.inpatient.mapper.BizInpatientDiagnosisMapper;
import com.his.spi.service.DischargeCriteriaFacadeService;
import com.his.spi.vo.DischargeCriteriaBriefVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 出院标准只读端口实现（数据宿主=住院域）。
 * <p>
 * 叶子端口：只注入本域 mapper，不碰 {@code DischargeAssessmentService} 编排层——
 * 端口一牵编排服务就把整张住院服务图拖进临床路径模块，早晚成环。
 * <p>
 * 匹配口径与 {@code DischargeAssessmentServiceImpl#matchCriteria} 保持一致：
 * 按 ICD 前缀最长命中取一组病种项；差异只在这里多接受「逗号分隔前缀串」，
 * 因为路径模板的 {@code icd10_prefix} 是 K80,K81 这种形态。
 */
@Service
@RequiredArgsConstructor
public class DischargeCriteriaFacadeServiceImpl implements DischargeCriteriaFacadeService {

    private static final int DIAG_TYPE_MAIN = 1;

    private final BizDischargeCriteriaMapper criteriaMapper;
    private final BizAdmissionMapper admissionMapper;
    private final BizInpatientDiagnosisMapper diagnosisMapper;
    private final BizDischargeAssessmentMapper assessmentMapper;
    private final ObjectMapper objectMapper;

    @Override
    public List<DischargeCriteriaBriefVO> listByIcd(String icdCode) {
        if (!TextUtil.hasText(icdCode)) {
            return List.of();
        }
        List<BizDischargeCriteria> all = activeCriteria();
        // 路径模板的 icd10_prefix 可能是 "K80,K81"：逐个试，命中即返回（不再拼大范围）
        for (String prefix : icdCode.split(",")) {
            List<BizDischargeCriteria> matched = matchByCode(all, prefix.trim());
            if (!matched.isEmpty()) {
                return matched.stream().map(this::toBrief).toList();
            }
        }
        return List.of();
    }

    @Override
    public List<DischargeCriteriaBriefVO> listByAdmission(Long admissionId) {
        if (admissionId == null) {
            return List.of();
        }
        BizAdmission admission = admissionMapper.selectById(admissionId);
        if (admission == null) {
            return List.of();
        }
        List<BizDischargeCriteria> matched = matchByCode(activeCriteria(), primaryDiagnosisCode(admission));
        if (matched.isEmpty()) {
            return List.of();
        }
        Map<String, JsonNode> assessed = latestAssessmentItems(admissionId);
        List<DischargeCriteriaBriefVO> items = new ArrayList<>(matched.size());
        for (BizDischargeCriteria criteria : matched) {
            DischargeCriteriaBriefVO vo = toBrief(criteria);
            JsonNode node = assessed.get(criteria.getCriteriaCode());
            if (node != null) {
                vo.setMet(node.has("met") && node.get("met").isBoolean() ? node.get("met").asBoolean() : null);
                vo.setValue(node.path("value").asText(null));
                vo.setEvidence(node.path("evidence").asText(null));
            }
            items.add(vo);
        }
        return items;
    }

    private List<BizDischargeCriteria> activeCriteria() {
        return criteriaMapper.selectList(new LambdaQueryWrapper<BizDischargeCriteria>()
                .eq(BizDischargeCriteria::getStatus, 1)
                .orderByAsc(BizDischargeCriteria::getSortNo));
    }

    /** 入院诊断码优先，缺失或未命中时退到诊断明细里的主要诊断（与出院评估同口径） */
    private String primaryDiagnosisCode(BizAdmission admission) {
        if (TextUtil.hasText(admission.getAdmitDiagnosisCode())) {
            return admission.getAdmitDiagnosisCode();
        }
        List<BizInpatientDiagnosis> main = diagnosisMapper.selectList(new LambdaQueryWrapper<BizInpatientDiagnosis>()
                .eq(BizInpatientDiagnosis::getAdmissionId, admission.getAdmissionId())
                .eq(BizInpatientDiagnosis::getDiagType, DIAG_TYPE_MAIN)
                .orderByAsc(BizInpatientDiagnosis::getSeqNo)
                .last("LIMIT 1"));
        return main.isEmpty() ? null : main.get(0).getIcdCode();
    }

    private List<BizDischargeCriteria> matchByCode(List<BizDischargeCriteria> all, String diagnosisCode) {
        if (!TextUtil.hasText(diagnosisCode)) {
            return List.of();
        }
        String bestDisease = null;
        int bestLength = 0;
        for (BizDischargeCriteria criteria : all) {
            if (!TextUtil.hasText(criteria.getIcd10Prefix())) {
                continue;
            }
            for (String prefix : criteria.getIcd10Prefix().split(",")) {
                String p = prefix.trim();
                if (!p.isEmpty() && diagnosisCode.startsWith(p) && p.length() > bestLength) {
                    bestLength = p.length();
                    bestDisease = criteria.getDiseaseCode();
                }
            }
        }
        if (bestDisease == null) {
            return List.of();
        }
        String disease = bestDisease;
        return all.stream()
                .filter(c -> disease.equals(c.getDiseaseCode()))
                .sorted(Comparator.comparing(c -> c.getSortNo() == null ? 0 : c.getSortNo()))
                .toList();
    }

    /** 最近一张出院评估单的逐项结果，按 criteria_code 建索引；无单或解析失败返回空表 */
    private Map<String, JsonNode> latestAssessmentItems(Long admissionId) {
        List<BizDischargeAssessment> list = assessmentMapper.selectList(
                new LambdaQueryWrapper<BizDischargeAssessment>()
                        .eq(BizDischargeAssessment::getAdmissionId, admissionId)
                        .orderByDesc(BizDischargeAssessment::getId)
                        .last("LIMIT 1"));
        if (list.isEmpty() || !TextUtil.hasText(list.get(0).getItemsJson())) {
            return Map.of();
        }
        Map<String, JsonNode> map = new HashMap<>();
        try {
            JsonNode root = objectMapper.readTree(list.get(0).getItemsJson());
            if (root != null && root.isArray()) {
                for (JsonNode node : root) {
                    String code = node.path("code").asText(null);
                    if (TextUtil.hasText(code)) {
                        map.put(code, node);
                    }
                }
            }
        } catch (Exception e) {
            // 历史脏 JSON 不该让路径页整体报错：退回「未评估」，由页面显示无结果
            return Map.of();
        }
        return map;
    }

    private DischargeCriteriaBriefVO toBrief(BizDischargeCriteria criteria) {
        DischargeCriteriaBriefVO vo = new DischargeCriteriaBriefVO();
        vo.setCriteriaCode(criteria.getCriteriaCode());
        vo.setCriteriaName(criteria.getCriteriaName());
        vo.setDiseaseCode(criteria.getDiseaseCode());
        vo.setIcd10Prefix(criteria.getIcd10Prefix());
        vo.setItemType(criteria.getItemType());
        vo.setThresholdJson(criteria.getThresholdJson());
        vo.setIsRequired(criteria.getIsRequired());
        vo.setSortNo(criteria.getSortNo());
        return vo;
    }
}