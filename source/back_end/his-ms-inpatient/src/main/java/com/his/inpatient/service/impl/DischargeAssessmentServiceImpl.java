package com.his.inpatient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.his.common.constant.DoctorRoleConst;
import com.his.common.entity.CurrentUser;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.common.enums.AdmitStatusEnum;
import com.his.inpatient.dto.DischargeAssessmentSaveDTO;
import com.his.inpatient.entity.BizAdmission;
import com.his.inpatient.entity.BizDischargeAssessment;
import com.his.inpatient.entity.BizDischargeCriteria;
import com.his.inpatient.entity.BizInpatientOrder;
import com.his.inpatient.entity.BizInpatientDiagnosis;
import com.his.inpatient.entity.BizNursingAssessment;
import com.his.inpatient.entity.BizNursingRecord;
import com.his.inpatient.mapper.BizAdmissionMapper;
import com.his.inpatient.mapper.BizDischargeAssessmentMapper;
import com.his.inpatient.mapper.BizDischargeCriteriaMapper;
import com.his.inpatient.mapper.BizInpatientDiagnosisMapper;
import com.his.inpatient.mapper.BizInpatientOrderMapper;
import com.his.inpatient.mapper.BizNursingAssessmentMapper;
import com.his.inpatient.mapper.BizNursingRecordMapper;
import com.his.inpatient.service.DischargeAssessmentService;
import com.his.inpatient.vo.DischargeCriteriaItemVO;
import com.his.inpatient.vo.DischargeDraftVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 出院评估：只做「取数 + 算达标 + 预判」，结论由医生确认并签名。
 * <p>
 * 取不到数的标准项（管路、影像、人工项）一律返回 met=null，不猜、不默认通过。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DischargeAssessmentServiceImpl extends ServiceImpl<BizDischargeAssessmentMapper, BizDischargeAssessment>
        implements DischargeAssessmentService {

    private static final int TYPE_TEMPERATURE = 1;
    private static final int TYPE_COURSE = 2;
    private static final int TYPE_ROUTE = 3;
    private static final int TYPE_SCORE = 6;
    private static final int TYPE_MANUAL = 7;

    private static final int CONCLUSION_MATCH = 1;
    private static final int CONCLUSION_NOT_MATCH = 2;
    private static final int CONCLUSION_NEED_SENIOR = 3;

    /**
     * 通用出院评估清单：病种未配置专项标准时用它兜底。
     *
     * <p>真实医院里出院标准是按病种（临床路径）逐个配的，配置不全才是常态；没配到的病种
     * 不能因此不让患者出院。通用项全部是人工项（met=null），系统一个字不判，由医师逐项确认，
     * 与「取不到数就返回 met=null、不猜、不默认通过」同一口径。
     */
    private static final List<GenericItem> GENERIC_ITEMS = List.of(
            new GenericItem("GEN-VITAL", "生命体征平稳（体温≤37.3℃，心率、血压、血氧在科室允许区间）", 1),
            new GenericItem("GEN-SYMPTOM", "主要症状缓解，病情稳定，无需继续住院处理", 1),
            new GenericItem("GEN-MED", "用药方案已转为口服或出院带药，无需持续静脉用药", 1),
            new GenericItem("GEN-COMPLICATION", "无需要继续住院处理的新发并发症", 0));

    private record GenericItem(String code, String name, int required) {
    }

    /**
     * 可以签「医师签名」的岗位：医生 / 急诊医生 / 科主任。
     *
     * <p>护士可以生成草稿、补录评估项，但不能代替医师签名；否则出院记录上的
     * 签名人就是一个没有处方权的护士，医保审核和病案质控都过不去。
     */
    private static final Set<String> DOCTOR_SIGN_ROLES = DoctorRoleConst.SIGN_ROLES;

    private final BizDischargeCriteriaMapper criteriaMapper;
    private final BizDischargeAssessmentMapper assessmentMapper;
    private final BizAdmissionMapper admissionMapper;
    private final BizNursingRecordMapper nursingRecordMapper;
    private final BizInpatientOrderMapper orderMapper;
    private final BizInpatientDiagnosisMapper diagnosisMapper;
    private final BizNursingAssessmentMapper nursingAssessmentMapper;
    private final ObjectMapper objectMapper;

    @Override
    public List<DischargeCriteriaItemVO> criteria(Long admissionId) {
        BizAdmission admission = requireAdmission(admissionId);
        List<BizDischargeCriteria> matched = matchCriteria(admission);
        if (matched.isEmpty()) {
            assertMainDiagnosisPresent(admission);
            return genericItems();
        }
        return matched.stream().map(this::toItem).toList();
    }

    @Override
    public DischargeDraftVO draft(Long admissionId) {
        BizAdmission admission = requireAdmission(admissionId);
        List<BizDischargeCriteria> matched = matchCriteria(admission);
        // 两种情况必须分开：诊断真的没录，是要医生补数据；病种没配专项标准，不是医生的错，
        // 退回通用清单让医师逐项确认，不能让患者卡在「没标准就永远出不了院」。
        if (matched.isEmpty()) {
            assertMainDiagnosisPresent(admission);
            return genericDraft(admissionId);
        }

        List<DischargeCriteriaItemVO> items = new ArrayList<>(matched.size());
        for (BizDischargeCriteria criteria : matched) {
            items.add(evaluate(criteria, admission));
        }

        int suggested = suggest(items);
        DischargeDraftVO vo = new DischargeDraftVO();
        vo.setAdmissionId(admissionId);
        vo.setDiseaseCode(matched.get(0).getDiseaseCode());
        vo.setGeneric(false);
        vo.setItems(items);
        vo.setSuggestedConclusion(suggested);
        vo.setSummary(summarize(items, suggested));
        return vo;
    }

    /** 通用清单草稿：无病种标准可判，全部待人工确认，结论由医师定。 */
    private DischargeDraftVO genericDraft(Long admissionId) {
        List<DischargeCriteriaItemVO> items = genericItems();
        int suggested = suggest(items);
        DischargeDraftVO vo = new DischargeDraftVO();
        vo.setAdmissionId(admissionId);
        vo.setGeneric(true);
        vo.setItems(items);
        vo.setSuggestedConclusion(suggested);
        vo.setSummary("该病种未配置专项出院标准，按通用清单逐项确认；" + summarize(items, suggested));
        return vo;
    }

    private List<DischargeCriteriaItemVO> genericItems() {
        List<DischargeCriteriaItemVO> items = new ArrayList<>(GENERIC_ITEMS.size());
        for (GenericItem generic : GENERIC_ITEMS) {
            DischargeCriteriaItemVO item = new DischargeCriteriaItemVO();
            item.setCode(generic.code());
            item.setName(generic.name());
            item.setItemType(TYPE_MANUAL);
            item.setIsRequired(generic.required());
            item.setMet(null);
            item.setValue("待人工确认");
            item.setEvidence("该病种未配置专项出院标准，由医师按通用清单确认");
            items.add(item);
        }
        return items;
    }

    private void assertMainDiagnosisPresent(BizAdmission admission) {
        if (TextUtil.hasText(primaryDiagnosisCode(admission))) {
            return;
        }
        // 名称有、编码空 = 诊断录了但没编 ICD-10（病案首页与 DRG 都要编码），与「一条都没录」分开提示
        throw new BusinessException(400, hasMainDiagnosisName(admission)
                ? "入院主要诊断缺 ICD-10 编码，先补编码再生成评估"
                : "入院主要诊断未录入，先补录主要诊断");
    }

    private boolean hasMainDiagnosisName(BizAdmission admission) {
        if (TextUtil.hasText(admission.getAdmitDiagnosisName())) {
            return true;
        }
        List<BizInpatientDiagnosis> mainDiagnoses = diagnosisMapper.selectList(
                new LambdaQueryWrapper<BizInpatientDiagnosis>()
                        .eq(BizInpatientDiagnosis::getAdmissionId, admission.getAdmissionId())
                        .eq(BizInpatientDiagnosis::getDiagType, 1)
                        .orderByAsc(BizInpatientDiagnosis::getSeqNo)
                        .last("LIMIT 1"));
        return !mainDiagnoses.isEmpty() && TextUtil.hasText(mainDiagnoses.get(0).getIcdName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(DischargeAssessmentSaveDTO dto) {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        if (!DOCTOR_SIGN_ROLES.contains(user.getCurrentRole())) {
            throw new BusinessException("出院评估须由医师签名，护士可生成草稿后请医师签核");
        }
        // 签名只能签本人：防止 A 医生在 B 的评估单上代签，签名人列从此可追溯到登录人
        if (!Objects.equals(Objects.toString(dto.getSignature(), "").trim(), user.getRealName())) {
            throw new BusinessException("医师签名须与当前登录医师一致");
        }
        // 真实病区里能签出院评估的只有患者的主管医生；科主任可代为主持
        boolean attending = Objects.equals(requireAdmission(dto.getAdmissionId()).getAdmitDoctorId(), user.getEmployeeId());
        boolean director = "10037".equals(user.getCurrentRole());
        if (!attending && !director) {
            throw new BusinessException("只有患者主管医生或科主任可以签出院评估");
        }
        BizAdmission admission = requireAdmission(dto.getAdmissionId());
        if (!Objects.equals(AdmitStatusEnum.IN_HOSPITAL.getCode(), admission.getAdmitStatus())) {
            throw new BusinessException("该患者已出院，不能补做出院评估");
        }
        Integer conclusion = dto.getConclusion();
        if (!Objects.equals(CONCLUSION_MATCH, conclusion)
                && !Objects.equals(CONCLUSION_NOT_MATCH, conclusion)
                && !Objects.equals(CONCLUSION_NEED_SENIOR, conclusion)) {
            throw new BusinessException("评估结论取值不合法");
        }
        JsonNode items = readItems(dto.getItemsJson());
        if (Objects.equals(CONCLUSION_MATCH, conclusion)) {
            assertAllRequiredMet(items);
        }

        // 同一住院只保留一张生效单：旧的已签单一律作废，避免门闩读到两张互相矛盾的结论
        assessmentMapper.update(null, new LambdaUpdateWrapper<BizDischargeAssessment>()
                .eq(BizDischargeAssessment::getAdmissionId, admission.getAdmissionId())
                .eq(BizDischargeAssessment::getStatus, 1)
                .set(BizDischargeAssessment::getStatus, 2)
                .set(BizDischargeAssessment::getUpdateTime, LocalDateTime.now()));

        BizDischargeAssessment assessment = new BizDischargeAssessment();
        assessment.setAdmissionId(admission.getAdmissionId());
        assessment.setPatientId(admission.getPatientId());
        assessment.setPathwayEnrollId(dto.getPathwayEnrollId());
        assessment.setAssessTime(dto.getAssessTime() != null ? dto.getAssessTime() : LocalDateTime.now());
        assessment.setAssessorId(user.getEmployeeId());
        assessment.setAssessorName(user.getRealName());
        assessment.setItemsJson(dto.getItemsJson());
        assessment.setConclusion(conclusion);
        assessment.setConclusionNote(dto.getConclusionNote());
        assessment.setSignature(dto.getSignature());
        assessment.setSignedTime(LocalDateTime.now());
        assessment.setStatus(1);
        assessment.setEvaluatorVersion("1");
        assessmentMapper.insert(assessment);

        log.info("出院评估已签 admissionId={} conclusion={} assessor={}",
                admission.getAdmissionId(), conclusion, user.getRealName());
        return assessment.getId();
    }

    @Override
    public BizDischargeAssessment latest(Long admissionId) {
        return firstOf(assessmentMapper.selectList(new LambdaQueryWrapper<BizDischargeAssessment>()
                .eq(BizDischargeAssessment::getAdmissionId, admissionId)
                .orderByDesc(BizDischargeAssessment::getId)
                .last("LIMIT 1")));
    }

    @Override
    public BizDischargeAssessment latestSigned(Long admissionId) {
        return firstOf(assessmentMapper.selectList(new LambdaQueryWrapper<BizDischargeAssessment>()
                .eq(BizDischargeAssessment::getAdmissionId, admissionId)
                .eq(BizDischargeAssessment::getStatus, 1)
                .orderByDesc(BizDischargeAssessment::getId)
                .last("LIMIT 1")));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void seniorReview(Long id, Integer conclusion) {
        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        if (!DOCTOR_SIGN_ROLES.contains(user.getCurrentRole())) {
            throw new BusinessException("上级复签须由医师完成");
        }
        BizDischargeAssessment assessment = getById(id);
        if (assessment == null) {
            throw new BusinessException("出院评估单不存在");
        }
        if (!Objects.equals(1, assessment.getStatus())) {
            throw new BusinessException("评估单未签名，不能复签");
        }
        if (!Objects.equals(CONCLUSION_NEED_SENIOR, assessment.getConclusion())) {
            throw new BusinessException("只有「需上级确认」的评估单才需要复签");
        }
        if (!Objects.equals(CONCLUSION_MATCH, conclusion) && !Objects.equals(CONCLUSION_NOT_MATCH, conclusion)) {
            throw new BusinessException("复签结论只能是「符合」或「不符合」");
        }
        assessment.setConclusion(conclusion);
        assessment.setSeniorReviewerId(user.getEmployeeId());
        assessment.setSeniorReviewerName(user.getRealName());
        assessment.setSeniorReviewTime(LocalDateTime.now());
        assessment.setConclusionNote(appendNote(assessment.getConclusionNote(),
                "上级复签：" + user.getRealName() + " → " + (Objects.equals(CONCLUSION_MATCH, conclusion) ? "符合" : "不符合")));
        updateById(assessment);
    }

    // -------------------- 取数与判定 --------------------

    private BizAdmission requireAdmission(Long admissionId) {
        BizAdmission admission = admissionMapper.selectById(admissionId);
        if (admission == null) {
            throw new BusinessException("入院记录不存在");
        }
        return admission;
    }

    /**
     * 按主要诊断的 ICD-10 前缀匹配病种，取最长前缀命中的那一套标准，避免 J18 与 J18.9 两套同时生效。
     */
    private List<BizDischargeCriteria> matchCriteria(BizAdmission admission) {
        List<BizDischargeCriteria> all = criteriaMapper.selectList(new LambdaQueryWrapper<BizDischargeCriteria>()
                .eq(BizDischargeCriteria::getStatus, 1)
                .orderByAsc(BizDischargeCriteria::getSortNo));
        List<BizDischargeCriteria> matched = matchByCode(all, admission.getAdmitDiagnosisCode());
        if (!matched.isEmpty()) {
            return matched;
        }
        // 入院主诊断码为空，或住院期间主要诊断已细化/更正但入院诊断码未同步时，
        // 退到诊断明细里的主要诊断（diag_type=1、seq_no 最小）
        return matchByCode(all, mainDiagnosisDetailCode(admission));
    }

    /**
     * 本次住院的主要诊断码：入院诊断码优先，缺失时退到诊断明细主诊断。
     * 两处都空才算「真没录」，此时匹配不到标准是诊断缺口，不是标准缺口。
     */
    private String primaryDiagnosisCode(BizAdmission admission) {
        if (TextUtil.hasText(admission.getAdmitDiagnosisCode())) {
            return admission.getAdmitDiagnosisCode().trim();
        }
        return mainDiagnosisDetailCode(admission);
    }

    private String mainDiagnosisDetailCode(BizAdmission admission) {
        List<BizInpatientDiagnosis> mainDiagnoses = diagnosisMapper.selectList(
                new LambdaQueryWrapper<BizInpatientDiagnosis>()
                        .eq(BizInpatientDiagnosis::getAdmissionId, admission.getAdmissionId())
                        .eq(BizInpatientDiagnosis::getDiagType, 1)
                        .orderByAsc(BizInpatientDiagnosis::getSeqNo)
                        .last("LIMIT 1"));
        return mainDiagnoses.isEmpty() ? null : mainDiagnoses.get(0).getIcdCode();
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
        final String disease = bestDisease;
        return all.stream()
                .filter(c -> disease.equals(c.getDiseaseCode()))
                .sorted(Comparator.comparing(c -> c.getSortNo() == null ? 0 : c.getSortNo()))
                .toList();
    }

    private DischargeCriteriaItemVO evaluate(BizDischargeCriteria criteria, BizAdmission admission) {
        DischargeCriteriaItemVO item = toItem(criteria);
        Integer type = criteria.getItemType();
        if (type == null) {
            return manual(item, "未配置标准项类型");
        }
        return switch (type) {
            case TYPE_TEMPERATURE -> evalTemperature(item, criteria, admission);
            case TYPE_COURSE -> evalCourse(item, admission);
            case TYPE_ROUTE -> evalRoute(item, admission);
            case TYPE_SCORE -> evalScore(item, criteria, admission);
            default -> manual(item, "该项需人工确认");
        };
    }

    /**
     * 体温：以最新一条三测记录所在日为基准往前推 N 个自然日，要求每天都有记录且最高体温不超阈值。
     * 用「记录基准日」而不是「今天」，回填的历史数据也能算。
     */
    private DischargeCriteriaItemVO evalTemperature(DischargeCriteriaItemVO item, BizDischargeCriteria criteria,
                                                    BizAdmission admission) {
        int days = intOf(criteria.getThresholdJson(), "days", 3);
        double maxTemp = doubleOf(criteria.getThresholdJson(), "maxTemp", 37.3);
        List<BizNursingRecord> records = nursingRecordMapper.selectList(new LambdaQueryWrapper<BizNursingRecord>()
                .eq(BizNursingRecord::getAdmissionId, admission.getAdmissionId())
                .eq(BizNursingRecord::getNursingType, 1)
                .isNotNull(BizNursingRecord::getMeasureTime)
                .orderByDesc(BizNursingRecord::getMeasureTime)
                .last("LIMIT 200"));
        if (records.isEmpty()) {
            item.setMet(false);
            item.setValue("无三测记录");
            item.setEvidence("体温项要求连续 " + days + " 天记录，当前一条都没有");
            return item;
        }

        LocalDate base = records.get(0).getMeasureTime().toLocalDate();
        LocalDate from = base.minusDays(days - 1L);
        Map<LocalDate, BigDecimal> maxByDay = new HashMap<>();
        for (BizNursingRecord record : records) {
            LocalDate day = record.getMeasureTime().toLocalDate();
            if (day.isBefore(from) || day.isAfter(base) || record.getTemperature() == null) {
                continue;
            }
            maxByDay.merge(day, record.getTemperature(), (a, b) -> a.compareTo(b) >= 0 ? a : b);
        }

        List<String> missing = new ArrayList<>();
        BigDecimal peak = null;
        for (LocalDate day = from; !day.isAfter(base); day = day.plusDays(1)) {
            BigDecimal dayMax = maxByDay.get(day);
            if (dayMax == null) {
                missing.add(day.toString());
            } else if (peak == null || dayMax.compareTo(peak) > 0) {
                peak = dayMax;
            }
        }

        boolean met = missing.isEmpty() && peak != null && peak.doubleValue() <= maxTemp;
        item.setMet(met);
        item.setValue(peak == null ? "无有效体温值" : "窗口内最高 " + peak.stripTrailingZeros().toPlainString() + "℃");
        if (!missing.isEmpty()) {
            item.setEvidence("缺 " + String.join("、", missing) + " 的体温记录");
        } else if (!met) {
            item.setEvidence("最高体温超过 " + maxTemp + "℃");
        } else {
            item.setEvidence("连续 " + days + " 天体温均 ≤" + maxTemp + "℃");
        }
        return item;
    }

    /**
     * 疗程：抗菌药物疗程要认药，系统不猜，只把住院天数摆出来让医生确认。
     */
    private DischargeCriteriaItemVO evalCourse(DischargeCriteriaItemVO item, BizAdmission admission) {
        item.setMet(null);
        long days = 1;
        if (admission.getAdmitTime() != null) {
            days = ChronoUnit.DAYS.between(admission.getAdmitTime().toLocalDate(), LocalDate.now()) + 1;
        }
        item.setValue("已住院 " + days + " 天");
        item.setEvidence("抗菌药物疗程需医生确认，系统只提供住院天数参考");
        return item;
    }

    /**
     * 给药途径：执行中的长期药品医嘱里若还有静脉给药，视为未完成「静脉转口服」。
     */
    private DischargeCriteriaItemVO evalRoute(DischargeCriteriaItemVO item, BizAdmission admission) {
        List<BizInpatientOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<BizInpatientOrder>()
                .eq(BizInpatientOrder::getAdmissionId, admission.getAdmissionId())
                .eq(BizInpatientOrder::getOrderType, 1)
                .eq(BizInpatientOrder::getOrderClass, 1)
                .in(BizInpatientOrder::getOrderStatus, 2, 3));
        if (orders.isEmpty()) {
            item.setMet(null);
            item.setValue("无执行中的长期药品医嘱");
            item.setEvidence("未取到医嘱，需人工确认给药途径");
            return item;
        }
        List<BizInpatientOrder> ivOrders = orders.stream()
                .filter(o -> o.getRoute() != null && o.getRoute().contains("静"))
                .toList();
        item.setMet(ivOrders.isEmpty());
        if (ivOrders.isEmpty()) {
            item.setValue("无执行中的静脉用药");
            item.setEvidence("长期药品医嘱均已停止静脉给药");
        } else {
            item.setValue(ivOrders.size() + " 条静脉用药仍在执行");
            item.setEvidence("示例：" + ivOrders.get(0).getItemName());
        }
        return item;
    }

    /**
     * 评分：按量表取最近一次评估，分数不超过阈值即达标（NRS≤3 这类）。
     */
    private DischargeCriteriaItemVO evalScore(DischargeCriteriaItemVO item, BizDischargeCriteria criteria,
                                              BizAdmission admission) {
        // 体重/出入量这类「指标型」评分项没有量表，不能按 NRS 取数（否则取到疼痛评分，文案还会写「无 NRS 评分记录」）
        String metric = stringOf(criteria.getThresholdJson(), "metric", null);
        if (TextUtil.hasText(metric)) {
            return evalMetric(item, metric, admission);
        }
        String scale = stringOf(criteria.getThresholdJson(), "scale", "NRS");
        int assessType = assessTypeOf(scale);
        int max = intOf(criteria.getThresholdJson(), "max", 3);
        List<BizNursingAssessment> list = nursingAssessmentMapper.selectList(
                new LambdaQueryWrapper<BizNursingAssessment>()
                        .eq(BizNursingAssessment::getAdmissionId, admission.getAdmissionId())
                        .eq(BizNursingAssessment::getAssessType, assessType)
                        .orderByDesc(BizNursingAssessment::getAssessTime)
                        .last("LIMIT 1"));
        BizNursingAssessment latest = firstOf(list);
        if (latest == null || latest.getTotalScore() == null) {
            item.setMet(null);
            item.setValue("无 " + scale + " 评分记录");
            item.setEvidence("需护士完成评估或医生人工确认");
            return item;
        }
        item.setMet(latest.getTotalScore() <= max);
        item.setValue(scale + " " + latest.getTotalScore() + " 分");
        item.setEvidence(latest.getTotalScore() <= max
                ? "评分 ≤" + max + "，达标"
                : "评分 >" + max + "，未达标");
        return item;
    }

    /**
     * 指标型项（体重日增、出入量平衡等）：系统只摆出入量事实，体重变化由医生确认。
     * <p>不猜达标（met=null）：护理记录有入量/出量列，没有称重列，硬判会把「没数据」洗成「已达标」。
     */
    private DischargeCriteriaItemVO evalMetric(DischargeCriteriaItemVO item, String metric, BizAdmission admission) {
        List<BizNursingRecord> records = nursingRecordMapper.selectList(new LambdaQueryWrapper<BizNursingRecord>()
                .eq(BizNursingRecord::getAdmissionId, admission.getAdmissionId())
                .isNotNull(BizNursingRecord::getMeasureTime)
                .orderByDesc(BizNursingRecord::getMeasureTime)
                .last("LIMIT 200"));
        if (records.isEmpty()) {
            return manual(item, "无护理记录，体重与出入量需医生确认");
        }
        LocalDate base = records.get(0).getMeasureTime().toLocalDate();
        int intake = 0;
        int output = 0;
        boolean any = false;
        for (BizNursingRecord record : records) {
            if (!base.equals(record.getMeasureTime().toLocalDate())) {
                continue;
            }
            if (record.getIntakeVolume() != null) {
                intake += record.getIntakeVolume();
                any = true;
            }
            if (record.getOutputVolume() != null) {
                output += record.getOutputVolume();
                any = true;
            }
        }
        item.setMet(null);
        item.setValue(any ? "最近一日入量 " + intake + " ml / 出量 " + output + " ml" : "无出入量记录");
        item.setEvidence("weight_gain_kg".equals(metric)
                ? "体重日增需称重记录，系统未接入体重列，请医生确认"
                : "该系统指标需医生确认");
        return item;
    }

    private int assessTypeOf(String scale) {
        return switch (scale == null ? "" : scale) {
            case "Braden" -> 1;
            case "Morse" -> 2;
            case "NRS" -> 3;
            case "Caprini" -> 4;
            case "TUBE", "管路" -> 5;
            default -> 3;
        };
    }

    // -------------------- 结论与校验 --------------------

    private int suggest(List<DischargeCriteriaItemVO> items) {
        boolean anyFailed = false;
        boolean anyPending = false;
        for (DischargeCriteriaItemVO item : items) {
            if (!Objects.equals(1, item.getIsRequired())) {
                continue;
            }
            if (Boolean.FALSE.equals(item.getMet())) {
                anyFailed = true;
            } else if (item.getMet() == null) {
                anyPending = true;
            }
        }
        if (anyFailed) {
            return CONCLUSION_NOT_MATCH;
        }
        return anyPending ? CONCLUSION_NEED_SENIOR : CONCLUSION_MATCH;
    }

    private String summarize(List<DischargeCriteriaItemVO> items, int suggested) {
        int met = 0;
        int failed = 0;
        int pending = 0;
        for (DischargeCriteriaItemVO item : items) {
            if (Boolean.TRUE.equals(item.getMet())) {
                met++;
            } else if (Boolean.FALSE.equals(item.getMet())) {
                failed++;
            } else {
                pending++;
            }
        }
        String conclusion = switch (suggested) {
            case CONCLUSION_MATCH -> "全部达标，可签「符合」";
            case CONCLUSION_NOT_MATCH -> "存在未达标项，只能签「不符合」";
            default -> "存在待人工确认项，需医生确认后再定";
        };
        return "达标 " + met + " 项、未达标 " + failed + " 项、待人工 " + pending + " 项；" + conclusion;
    }

    private void assertAllRequiredMet(JsonNode items) {
        List<String> blocked = new ArrayList<>();
        for (JsonNode node : items) {
            if (node.path("isRequired").asInt(0) != 1) {
                continue;
            }
            JsonNode met = node.get("met");
            boolean ok = met != null && met.isBoolean() && met.asBoolean();
            if (!ok) {
                String name = node.path("name").asText(node.path("code").asText("未命名项"));
                blocked.add(name);
            }
        }
        if (!blocked.isEmpty()) {
            throw new BusinessException("以下必需项未达标或待确认，不能签「符合」：" + String.join("、", blocked));
        }
    }

    private JsonNode readItems(String json) {
        try {
            JsonNode node = objectMapper.readTree(json);
            if (node == null || !node.isArray()) {
                throw new BusinessException("逐项结果必须是数组");
            }
            return node;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("逐项结果 JSON 解析失败：" + e.getMessage());
        }
    }

    // -------------------- 小工具 --------------------

    private DischargeCriteriaItemVO toItem(BizDischargeCriteria criteria) {
        DischargeCriteriaItemVO item = new DischargeCriteriaItemVO();
        item.setCode(criteria.getCriteriaCode());
        item.setName(criteria.getCriteriaName());
        item.setItemType(criteria.getItemType());
        item.setIsRequired(criteria.getIsRequired());
        item.setThreshold(criteria.getThresholdJson());
        return item;
    }

    private DischargeCriteriaItemVO manual(DischargeCriteriaItemVO item, String evidence) {
        item.setMet(null);
        item.setValue("待人工确认");
        item.setEvidence(evidence);
        return item;
    }

    private int intOf(String json, String key, int defaultValue) {
        if (!TextUtil.hasText(json)) {
            return defaultValue;
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            return node.has(key) ? node.get(key).asInt(defaultValue) : defaultValue;
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private double doubleOf(String json, String key, double defaultValue) {
        if (!TextUtil.hasText(json)) {
            return defaultValue;
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            return node.has(key) ? node.get(key).asDouble(defaultValue) : defaultValue;
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private String stringOf(String json, String key, String defaultValue) {
        if (!TextUtil.hasText(json)) {
            return defaultValue;
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            return node.has(key) ? node.get(key).asText(defaultValue) : defaultValue;
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private <T> T firstOf(List<T> list) {
        return list == null || list.isEmpty() ? null : list.get(0);
    }

    private String appendNote(String origin, String append) {
        return TextUtil.hasText(origin) ? origin + "；" + append : append;
    }
}
