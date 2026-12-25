package com.his.clinical.service.impl;


import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.PathwayEnrollSourceEnum;
import com.his.common.enums.PathwayEnrollStatusEnum;
import com.his.common.enums.PathwayNoEnrollReasonEnum;
import com.his.common.enums.PathwayStatusEnum;
import com.his.common.enums.YesOrNoEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.clinical.dto.*;
import com.his.clinical.entity.BizPathway;
import com.his.clinical.entity.BizPathwayEnroll;
import com.his.clinical.entity.BizPathwayNoEnroll;
import com.his.clinical.entity.BizPathwayStep;
import com.his.clinical.entity.BizPathwayVariance;
import com.his.clinical.mapper.BizPathwayEnrollMapper;
import com.his.clinical.mapper.BizPathwayMapper;
import com.his.clinical.mapper.BizPathwayNoEnrollMapper;
import com.his.clinical.mapper.BizPathwayStepMapper;
import com.his.clinical.mapper.BizPathwayVarianceMapper;
import com.his.clinical.service.PathwayService;
import com.his.clinical.vo.*;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.DischargeCriteriaFacadeService;
import com.his.spi.service.RedisSequenceService;
import com.his.spi.vo.DischargeCriteriaBriefVO;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 临床路径服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PathwayServiceImpl extends ServiceImpl<BizPathwayMapper, BizPathway> implements PathwayService {
    /**
     * 原因类文本统一截 200（列宽 255，留余量，超长会把业务失败升级成 Data too long 500）
     */
    private static final int REASON_MAX = 200;
    /**
     * 入径及时口径：入院时间到入径时间（登记时刻）不超过 24 小时（1440 分钟）
     */
    private static final long TIMELY_MINUTES = 1440;
    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final DeptScopeService deptScopeService;
    private final BizPathwayMapper bizPathwayMapper;
    private final BizPathwayStepMapper bizPathwayStepMapper;
    private final BizPathwayEnrollMapper bizPathwayEnrollMapper;
    private final BizPathwayVarianceMapper bizPathwayVarianceMapper;
    private final BizPathwayNoEnrollMapper bizPathwayNoEnrollMapper;
    private final RedisSequenceService redisSequenceService;
    /** 出院标准只读端口（宿主住院域；路径页不自算达标，只展示住院域算好的结果） */
    private final DischargeCriteriaFacadeService dischargeCriteriaFacadeService;

    // 模板

    /**
     * 路径日派生：在径按今天封顶；终态按 finish_date 定格。下限 1（入径当天=第 1 路径日）。
     */
    private static Integer deriveCurrentDay(Integer status, LocalDate enrollDate, LocalDate finishDate, Integer totalDays) {
        if (enrollDate == null || totalDays == null || totalDays <= 0) {
            return null;
        }
        LocalDate end = Objects.equals(status, PathwayEnrollStatusEnum.ENROLLED.getCode()) || finishDate == null
                ? LocalDate.now() : finishDate;
        long day = ChronoUnit.DAYS.between(enrollDate, end) + 1;
        if (day < 1) {
            day = 1;
        }
        return (int) Math.min(day, totalDays);
    }

    private static Double rate(Long numerator, Long denominator) {
        if (denominator == null || denominator == 0) {
            return null;
        }
        return BigDecimal.valueOf(numerator == null ? 0 : numerator)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 1, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private static Long sum(List<Long> values) {
        return values.stream().filter(Objects::nonNull).mapToLong(Long::longValue).sum();
    }

    private static LocalDate parseDate(String dateTimeText) {
        if (!TextUtil.hasText(dateTimeText) || dateTimeText.length() < 10) {
            return null;
        }
        return LocalDate.parse(dateTimeText.substring(0, 10));
    }

    private static LocalDateTime parseDateTime(String dateTimeText) {
        if (!TextUtil.hasText(dateTimeText)) {
            return null;
        }
        try {
            return dateTimeText.length() >= 19
                    ? LocalDateTime.parse(dateTimeText.substring(0, 19), DATE_TIME_FMT)
                    : LocalDate.parse(dateTimeText.substring(0, 10)).atStartOfDay();
        } catch (Exception e) {
            log.warn("入院时间解析失败: {}", dateTimeText, e);
            return null;
        }
    }

    /**
     * 入院诊断编码是否命中模板准入编码前缀（逗号分隔，忽略大小写）
     */
    private static boolean matchIcdPrefix(String icd10Prefix, String diagnosisCode) {
        String code = diagnosisCode.trim().toUpperCase();
        return Arrays.stream(icd10Prefix.split("[,，]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(String::toUpperCase)
                .anyMatch(code::startsWith);
    }

    /**
     * 入径及时性：入径时刻 - 入院时刻在 [0, 24h] 内
     */
    private static Boolean isTimely(LocalDateTime admitTime, LocalDateTime enrollTime) {
        if (admitTime == null || enrollTime == null) {
            return null;
        }
        long minutes = Duration.between(admitTime, enrollTime).toMinutes();
        return minutes >= 0 && minutes <= TIMELY_MINUTES;
    }

    private static void fillTimely(PathwayEnrollVO vo) {
        if (vo != null) {
            vo.setTimely(isTimely(vo.getAdmitTime(), vo.getEnrollTime()));
        }
    }

    private static void validateEnrollDate(LocalDate enrollDate, LocalDate admitDate) {
        if (enrollDate.isAfter(LocalDate.now())) {
            throw new BusinessException("入径日期不能是未来日期");
        }
        if (admitDate != null && enrollDate.isBefore(admitDate)) {
            throw new BusinessException("入径日期不能早于入院日期（" + admitDate + "）");
        }
    }

    // 入径 / 变异 / 终态

    @Override
    public PageResult<PathwayVO> listPage(PathwayPageQueryDTO dto) {
        Page<PathwayVO> page = new Page<>(dto.getPageNum(), dto.getPageSize());
        // mapper 返回 List 时结果只在返回值里，page.getRecords() 不会被 MP 回填
        List<PathwayVO> records = bizPathwayMapper.selectPathwayPage(page, TextUtil.trimToNull(dto.getKeyword()),
                dto.getStatus(), dto.getDeptId());
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public PathwayVO getDetailById(Long id) {
        PathwayVO vo = bizPathwayMapper.selectPathwayById(id);
        if (vo == null) {
            throw new BusinessException("路径模板不存在或已删除");
        }
        vo.setSteps(bizPathwayStepMapper.selectStepsByPathwayId(id));
        // 出院标准可核对项按路径 ICD 前缀从住院域取（与出院评估同一份标准，不复制）
        vo.setDischargeCriteria(dischargeCriteriaFacadeService.listByIcd(vo.getIcd10Prefix()));
        return vo;
    }

    @Override
    public List<DischargeCriteriaBriefVO> dischargeCriteriaStatus(Long admissionId) {
        return dischargeCriteriaFacadeService.listByAdmission(admissionId);
    }

    @Override
    public List<PathwayVO> activeSelectList(Long deptId) {
        return bizPathwayMapper.selectActiveList(deptId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PathwayVO pathwayUpsert(PathwayUpsertDTO dto) {
        String code = TextUtil.trimToNull(dto.getPathwayCode());
        BizPathway entity;
        if (dto.getId() == null) {
            entity = new BizPathway();
            entity.setPathwayCode(code);
            entity.setStatus(PathwayStatusEnum.DRAFT.getCode());
            entity.setTotalDays(0);
        } else {
            entity = requirePathway(dto.getId());
            if (!Objects.equals(entity.getStatus(), PathwayStatusEnum.DRAFT.getCode())) {
                throw new BusinessException("仅草稿模板允许编辑（使用中/已停用已锁定）");
            }
        }
        entity.setPathwayName(dto.getPathwayName().trim());
        entity.setPathwayCode(code);
        entity.setDiagnosis(TextUtil.trimToNull(dto.getDiagnosis()));
        entity.setIcd10Prefix(TextUtil.trimToNull(dto.getIcd10Prefix()));
        entity.setEnrollCriteria(TextUtil.trimToNull(dto.getEnrollCriteria()));
        entity.setExcludeCriteria(TextUtil.trimToNull(dto.getExcludeCriteria()));
        entity.setDischargeCriteriaText(TextUtil.trimToNull(dto.getDischargeCriteriaText()));
        entity.setVersion(TextUtil.hasText(dto.getVersion()) ? dto.getVersion().trim() : "V1");
        entity.setRemark(dto.getRemark());
        // updateById 跳过 null 字段：科室只支持改值，不支持清空
        if (dto.getDeptId() != null) {
            entity.setDeptId(dto.getDeptId());
            entity.setDeptName(bizPathwayMapper.selectDeptName(dto.getDeptId()));
        }
        if (entity.getId() == null) {
            bizPathwayMapper.insert(entity);
        } else {
            bizPathwayMapper.updateById(entity);
        }

        // 步骤整组替换（逻辑删旧行再插新行），草稿同步回算总日数供预览
        // 出院标准挂在末节点 criteria_code 上（598/599 数据），编辑页不提交该字段：
        // 先按「路径日|节点名」记住旧值，重建时回填，否则保存一次就把挂接抹掉
        Map<String, String> carriedCriteria = new HashMap<>();
        for (BizPathwayStep old : bizPathwayStepMapper.selectList(new LambdaQueryWrapper<BizPathwayStep>()
                .eq(BizPathwayStep::getPathwayId, entity.getId()))) {
            if (TextUtil.hasText(old.getCriteriaCode())) {
                carriedCriteria.putIfAbsent(old.getDayNo() + "|" + old.getItemName(), old.getCriteriaCode());
            }
        }
        bizPathwayStepMapper.delete(new LambdaQueryWrapper<BizPathwayStep>()
                .eq(BizPathwayStep::getPathwayId, entity.getId()));
        if (dto.getSteps() != null) {
            int sort = 0;
            for (PathwayUpsertDTO.StepItem s : dto.getSteps()) {
                BizPathwayStep step = new BizPathwayStep();
                step.setPathwayId(entity.getId());
                step.setDayNo(s.getDayNo());
                step.setItemType(s.getItemType());
                step.setItemName(s.getItemName().trim());
                step.setItemCode(TextUtil.trimToNull(s.getItemCode()));
                step.setContent(TextUtil.trimToNull(s.getContent()));
                step.setSortNo(s.getSortNo() != null ? s.getSortNo() : ++sort);
                step.setCriteriaCode(carriedCriteria.get(s.getDayNo() + "|" + s.getItemName().trim()));
                bizPathwayStepMapper.insert(step);
            }
        }
        applyTotalDays(entity);
        return getDetailById(entity.getId());
    }

    // 变异分析

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PathwayVO publishPathway(PathwayActionDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizPathway pathway = requirePathway(dto.getId());
        if (!Objects.equals(pathway.getStatus(), PathwayStatusEnum.DRAFT.getCode())) {
            throw new BusinessException("仅草稿模板允许发布");
        }
        Integer maxDay = bizPathwayStepMapper.selectMaxDayNo(pathway.getId());
        if (maxDay == null || maxDay <= 0) {
            throw new BusinessException("模板还没有路径步骤，请先维护步骤再发布");
        }
        if (bizPathwayMapper.countOtherActiveByCode(pathway.getPathwayCode(), pathway.getId()) > 0) {
            throw new BusinessException("编码 " + pathway.getPathwayCode() + " 已有使用中版本，请先停用或升版本号");
        }
        pathway.setTotalDays(maxDay);
        pathway.setStatus(PathwayStatusEnum.ACTIVE.getCode());
        pathway.setPublishBy(operatorUser.getRealName());
        pathway.setPublishTime(TimeUtil.nowSeconds());
        if (bizPathwayMapper.updateById(pathway) <= 0) {
            throw new BusinessException("发布失败");
        }
        return getDetailById(pathway.getId());
    }

    // 医生站软约束（只读，不拦截）

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PathwayVO deprecatePathway(PathwayActionDTO dto) {
        BizPathway pathway = requirePathway(dto.getId());
        if (!Objects.equals(pathway.getStatus(), PathwayStatusEnum.ACTIVE.getCode())) {
            throw new BusinessException("仅使用中模板允许停用");
        }
        pathway.setStatus(PathwayStatusEnum.DEPRECATED.getCode());
        if (bizPathwayMapper.updateById(pathway) <= 0) {
            throw new BusinessException("停用失败");
        }
        return getDetailById(pathway.getId());
    }

    @Override
    public PageResult<PathwayEnrollVO> enrollListPage(EnrollPageQueryDTO dto) {
        Page<PathwayEnrollVO> page = new Page<>(dto.getPageNum(), dto.getPageSize());
        List<PathwayEnrollVO> records = bizPathwayEnrollMapper.selectEnrollPage(page, dto.getPathwayId(),
                dto.getDeptId(), dto.getStatus(), dto.getEnrollDate(), TextUtil.trimToNull(dto.getPatientName()));
        records.forEach(v -> {
            v.setCurrentDay(deriveCurrentDay(v.getStatus(), v.getEnrollDate(), v.getFinishDate(), v.getTotalDays()));
            fillTimely(v);
        });
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    // 内部

    @Override
    public PathwayEnrollVO enrollGetDetailById(Long id) {
        PathwayEnrollVO vo = bizPathwayEnrollMapper.selectEnrollById(id);
        if (vo == null) {
            throw new BusinessException("入径记录不存在或已删除");
        }
        vo.setCurrentDay(deriveCurrentDay(vo.getStatus(), vo.getEnrollDate(), vo.getFinishDate(), vo.getTotalDays()));
        fillTimely(vo);
        vo.setSteps(bizPathwayStepMapper.selectStepsByPathwayId(vo.getPathwayId()));
        vo.setVariances(bizPathwayVarianceMapper.selectVariancesByEnrollId(id));
        return vo;
    }

    @Override
    public List<PathwayAdmissionVO> admissionsForEnroll(String keyword, Integer limit) {
        int n = limit != null && limit > 0 && limit <= 200 ? limit : 20;
        return bizPathwayEnrollMapper.selectAdmissionCandidates(TextUtil.trimToNull(keyword), n);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PathwayEnrollVO enrollUpsert(EnrollUpsertDTO dto) {
        BizPathwayEnroll enroll;
        if (dto.getId() == null) {
            BizPathway pathway = bizPathwayMapper.selectById(dto.getPathwayId());
            if (pathway == null) {
                throw new BusinessException("路径模板不存在或已删除");
            }
            if (!Objects.equals(pathway.getStatus(), PathwayStatusEnum.ACTIVE.getCode())) {
                throw new BusinessException("仅「使用中」模板允许入径");
            }
            PathwayAdmissionVO snap = bizPathwayEnrollMapper.selectAdmissionSnapshot(dto.getAdmissionId());
            if (snap == null) {
                throw new BusinessException("入院记录不存在");
            }
            if (!Objects.equals(snap.getAdmitStatus(), 1)) {
                throw new BusinessException("患者不在院，不能入径");
            }
            if (bizPathwayEnrollMapper.countActiveByAdmission(dto.getAdmissionId()) > 0) {
                throw new BusinessException("该次住院已有在径记录（一次住院同时仅一条）");
            }
            LocalDate admitDate = parseDate(snap.getAdmitTime());
            validateEnrollDate(dto.getEnrollDate(), admitDate);
            // 入径前置：知情同意（A 类必填已由 DTO @NotNull 兜底，此处为 B 类业务规则：必须已签）
            if (!Objects.equals(dto.getConsentSigned(), YesOrNoEnum.YES.getCode())) {
                throw new BusinessException("入径前须告知患者并签署临床路径知情同意书");
            }
            // 准入病种校验：模板配置了准入编码前缀时，入院诊断编码须命中其一
            if (TextUtil.hasText(pathway.getIcd10Prefix())) {
                String diagCode = TextUtil.trimToNull(snap.getAdmitDiagnosisCode());
                if (diagCode == null) {
                    throw new BusinessException("患者入院诊断未填写 ICD-10 编码，无法校验准入病种，请先补全入院诊断");
                }
                if (!matchIcdPrefix(pathway.getIcd10Prefix(), diagCode)) {
                    throw new BusinessException("患者入院诊断编码 " + diagCode + " 不符合该路径准入病种（准入编码前缀："
                            + pathway.getIcd10Prefix() + "）");
                }
            }
            // 已登记不入径的住院改入径：撤掉不入径登记，保证不入径与在径不并存
            bizPathwayNoEnrollMapper.delete(new LambdaQueryWrapper<BizPathwayNoEnroll>()
                    .eq(BizPathwayNoEnroll::getAdmissionId, dto.getAdmissionId()));

            enroll = new BizPathwayEnroll();
            enroll.setEnrollNo(redisSequenceService.generatePathwayNo());
            enroll.setPathwayId(pathway.getId());
            enroll.setPathwayCode(pathway.getPathwayCode());
            enroll.setPathwayName(pathway.getPathwayName());
            enroll.setVersion(pathway.getVersion());
            enroll.setTotalDays(pathway.getTotalDays());
            enroll.setAdmissionId(snap.getAdmissionId());
            enroll.setPatientId(snap.getPatientId());
            enroll.setPatientNo(snap.getPatientNo());
            enroll.setPatientName(snap.getPatientName());
            enroll.setDeptId(snap.getDeptId());
            enroll.setDeptName(snap.getDeptName());
            enroll.setDiagnosis(snap.getDiagnosis());
            enroll.setAdmitTime(parseDateTime(snap.getAdmitTime()));
            enroll.setEnrollDate(dto.getEnrollDate());
            enroll.setConsentSigned(dto.getConsentSigned());
            enroll.setEnrollSource(dto.getEnrollSource() != null
                    ? dto.getEnrollSource() : PathwayEnrollSourceEnum.DOCTOR_STATION.getCode());
            CurrentUser operatorUser = UserUtils.getCurrentUser();
            if (operatorUser == null) {
                throw new BusinessException("当前用户信息不存在");
            }
            enroll.setEnrollBy(operatorUser.getRealName());
            enroll.setEnrollTime(TimeUtil.nowSeconds());
            enroll.setStatus(PathwayEnrollStatusEnum.ENROLLED.getCode());
            enroll.setVarianceCount(0);
            enroll.setRemark(dto.getRemark());
            bizPathwayEnrollMapper.insert(enroll);
        } else {
            enroll = requireEnroll(dto.getId());
            if (!Objects.equals(enroll.getStatus(), PathwayEnrollStatusEnum.ENROLLED.getCode())) {
                throw new BusinessException("仅在径记录允许修改");
            }
            PathwayAdmissionVO snap = bizPathwayEnrollMapper.selectAdmissionSnapshot(enroll.getAdmissionId());
            validateEnrollDate(dto.getEnrollDate(), snap != null ? parseDate(snap.getAdmitTime()) : null);
            enroll.setEnrollDate(dto.getEnrollDate());
            if (TextUtil.hasText(dto.getRemark())) {
                enroll.setRemark(dto.getRemark());
            }
            if (bizPathwayEnrollMapper.updateById(enroll) <= 0) {
                throw new BusinessException("入径更新失败");
            }
        }
        return enrollGetDetailById(enroll.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PathwayEnrollVO varianceUpsert(VarianceUpsertDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizPathwayEnroll enroll = requireEnroll(dto.getEnrollId());
        // 医生站开单入口也调本接口（ipd:order:add），科室越权在此收口
        checkDeptAccess(enroll.getDeptId());
        if (!Objects.equals(enroll.getStatus(), PathwayEnrollStatusEnum.ENROLLED.getCode())) {
            throw new BusinessException("入径已结束（已完成/已退径），不能再登记变异");
        }
        if (dto.getDayNo() <= 0 || dto.getDayNo() > enroll.getTotalDays()) {
            throw new BusinessException("路径日须在 1~" + enroll.getTotalDays() + " 之间");
        }
        if (dto.getOccurredDate().isAfter(LocalDate.now())) {
            throw new BusinessException("变异发生日期不能是未来日期");
        }
        BizPathwayVariance variance = new BizPathwayVariance();
        variance.setEnrollId(enroll.getId());
        variance.setDayNo(dto.getDayNo());
        variance.setVarianceType(dto.getVarianceType());
        // 原因截到列宽内：超长会把"登记失败"升级成 Data too long 的 500
        variance.setVarianceReason(TextUtil.cut(dto.getVarianceReason().trim(), REASON_MAX));
        variance.setHandling(TextUtil.cutToNull(dto.getHandling(), REASON_MAX));
        variance.setOccurredDate(dto.getOccurredDate());
        variance.setRecorderId(operatorUser.getEmployeeId());
        variance.setRecorderName(operatorUser.getRealName());
        variance.setRecordTime(TimeUtil.nowSeconds());
        bizPathwayVarianceMapper.insert(variance);

        recountVariance(enroll);
        return enrollGetDetailById(enroll.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PathwayEnrollVO finishEnroll(EnrollActionDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizPathwayEnroll enroll = requireEnroll(dto.getId());
        if (!Objects.equals(enroll.getStatus(), PathwayEnrollStatusEnum.ENROLLED.getCode())) {
            throw new BusinessException("仅在径记录允许完成");
        }
        // 提前完成（路径日未走满总日数）属临床提前结束路径，必须填写说明
        Integer currentDay = deriveCurrentDay(enroll.getStatus(), enroll.getEnrollDate(), null, enroll.getTotalDays());
        boolean earlyFinish = currentDay != null && enroll.getTotalDays() != null && currentDay < enroll.getTotalDays();
        if (earlyFinish && !TextUtil.hasText(dto.getReason())) {
            throw new BusinessException("当前为第 " + currentDay + " 路径日（共 " + enroll.getTotalDays()
                    + " 天），提前完成须填写说明");
        }
        // 有变异不挡完成：完成=按计划走完或临床认可的结局
        enroll.setStatus(PathwayEnrollStatusEnum.FINISHED.getCode());
        enroll.setFinishDate(LocalDate.now());
        enroll.setFinishBy(operatorUser.getRealName());
        if (TextUtil.hasText(dto.getReason())) {
            enroll.setRemark(TextUtil.cut(dto.getReason().trim(), 500));
        }
        if (bizPathwayEnrollMapper.updateById(enroll) <= 0) {
            throw new BusinessException("完成更新失败");
        }
        return enrollGetDetailById(enroll.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PathwayEnrollVO abortEnroll(EnrollActionDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizPathwayEnroll enroll = requireEnroll(dto.getId());
        if (!Objects.equals(enroll.getStatus(), PathwayEnrollStatusEnum.ENROLLED.getCode())) {
            throw new BusinessException("仅在径记录允许退径");
        }
        // B 类保留：条件必填——动作 DTO 为在径多个动作共用，仅退径要求原因
        if (!TextUtil.hasText(dto.getReason())) {
            throw new BusinessException("退径必须填写原因");
        }
        enroll.setStatus(PathwayEnrollStatusEnum.ABORTED.getCode());
        enroll.setFinishDate(LocalDate.now());
        enroll.setFinishBy(operatorUser.getRealName());
        enroll.setAbortReason(TextUtil.cut(dto.getReason().trim(), REASON_MAX));
        if (bizPathwayEnrollMapper.updateById(enroll) <= 0) {
            throw new BusinessException("退径更新失败");
        }
        return enrollGetDetailById(enroll.getId());
    }

    @Override
    public PathwayAnalysisVO analysis(Long pathwayId) {
        PathwayAnalysisVO vo = new PathwayAnalysisVO();
        List<PathwayAnalysisVO.Row> rows = bizPathwayVarianceMapper.selectEnrollStats(pathwayId);
        rows.forEach(r -> {
            r.setFinishRate(rate(r.getFinishCount(), r.getEnrollCount()));
            r.setTimelyRate(rate(r.getTimelyCount(), r.getEnrollCount()));
        });
        vo.setRows(rows);
        vo.setEnrollCount(sum(rows.stream().map(PathwayAnalysisVO.Row::getEnrollCount).toList()));
        vo.setFinishCount(sum(rows.stream().map(PathwayAnalysisVO.Row::getFinishCount).toList()));
        vo.setAbortCount(sum(rows.stream().map(PathwayAnalysisVO.Row::getAbortCount).toList()));
        vo.setVarianceCount(sum(rows.stream().map(PathwayAnalysisVO.Row::getVarianceCount).toList()));
        vo.setFinishRate(rate(vo.getFinishCount(), vo.getEnrollCount()));
        vo.setTimelyCount(sum(rows.stream().map(PathwayAnalysisVO.Row::getTimelyCount).toList()));
        vo.setTimelyRate(rate(vo.getTimelyCount(), vo.getEnrollCount()));
        vo.setNoEnrollCount(bizPathwayNoEnrollMapper.countAll());
        vo.setTypeStats(bizPathwayVarianceMapper.selectVarianceTypeStats(pathwayId));
        vo.setTopReasons(bizPathwayVarianceMapper.selectTopReasons(pathwayId, 10));
        return vo;
    }

    @Override
    public PathwayEnrollVO activeEnrollByAdmission(Long admissionId) {
        BizPathwayEnroll enroll = bizPathwayEnrollMapper.selectActiveByAdmission(admissionId);
        if (enroll == null) {
            return null;
        }
        // 权限跟「患者现在在哪个科室」走：enroll.dept_id 是入径当时的科室快照，
        // 转科（以及历史迁移数据）后与入院记录当前科室不一致时，只按旧科室判会把本科室患者挡在门外。
        PathwayAdmissionVO snap = bizPathwayEnrollMapper.selectAdmissionSnapshot(admissionId);
        checkDeptAccess(snap != null ? snap.getDeptId() : null, enroll.getDeptId());
        PathwayEnrollVO vo = bizPathwayEnrollMapper.selectEnrollById(enroll.getId());
        vo.setCurrentDay(deriveCurrentDay(vo.getStatus(), vo.getEnrollDate(), vo.getFinishDate(), vo.getTotalDays()));
        fillTimely(vo);
        vo.setSteps(bizPathwayStepMapper.selectStepsByPathwayId(vo.getPathwayId()));
        return vo;
    }

    // 不入径登记

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PathwayNoEnrollVO noEnrollUpsert(NoEnrollUpsertDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        PathwayAdmissionVO snap = bizPathwayEnrollMapper.selectAdmissionSnapshot(dto.getAdmissionId());
        if (snap == null) {
            throw new BusinessException("入院记录不存在");
        }
        checkDeptAccess(snap.getDeptId());
        if (!Objects.equals(snap.getAdmitStatus(), 1)) {
            throw new BusinessException("患者已出院，不能登记不入径原因");
        }
        if (bizPathwayEnrollMapper.countActiveByAdmission(dto.getAdmissionId()) > 0) {
            throw new BusinessException("该次住院已在径，无需登记不入径");
        }
        String reason = TextUtil.trimToNull(dto.getReason());
        // 条件必填：原因类型选「其他」时须写说明，否则说明文字为空没有可追溯信息
        if (Objects.equals(dto.getReasonType(), PathwayNoEnrollReasonEnum.OTHER.getCode())
                && reason == null) {
            throw new BusinessException("不入径原因选择「其他」时须填写说明");
        }
        String reasonCut = reason == null ? null : TextUtil.cut(reason, REASON_MAX);
        BizPathwayNoEnroll existing = bizPathwayNoEnrollMapper.selectByAdmission(dto.getAdmissionId());
        if (existing == null) {
            BizPathwayNoEnroll entity = new BizPathwayNoEnroll();
            entity.setAdmissionId(snap.getAdmissionId());
            entity.setPatientId(snap.getPatientId());
            entity.setPatientNo(snap.getPatientNo());
            entity.setPatientName(snap.getPatientName());
            entity.setDeptId(snap.getDeptId());
            entity.setDeptName(snap.getDeptName());
            entity.setDiagnosis(snap.getDiagnosis());
            entity.setReasonType(dto.getReasonType());
            entity.setReason(reasonCut);
            entity.setRecorderId(operatorUser.getEmployeeId());
            entity.setRecorderName(operatorUser.getRealName());
            entity.setRecordTime(TimeUtil.nowSeconds());
            bizPathwayNoEnrollMapper.insert(entity);
        } else {
            existing.setReasonType(dto.getReasonType());
            existing.setReason(reasonCut);
            existing.setRecorderId(operatorUser.getEmployeeId());
            existing.setRecorderName(operatorUser.getRealName());
            existing.setRecordTime(TimeUtil.nowSeconds());
            if (bizPathwayNoEnrollMapper.updateById(existing) <= 0) {
                throw new BusinessException("不入径登记更新失败");
            }
        }
        return noEnrollByAdmission(dto.getAdmissionId());
    }

    @Override
    public PathwayNoEnrollVO noEnrollByAdmission(Long admissionId) {
        BizPathwayNoEnroll entity = bizPathwayNoEnrollMapper.selectByAdmission(admissionId);
        if (entity == null) {
            return null;
        }
        checkDeptAccess(entity.getDeptId());
        PathwayNoEnrollVO vo = new PathwayNoEnrollVO();
        vo.setId(entity.getId());
        vo.setAdmissionId(entity.getAdmissionId());
        vo.setPatientId(entity.getPatientId());
        vo.setPatientNo(entity.getPatientNo());
        vo.setPatientName(entity.getPatientName());
        vo.setDeptId(entity.getDeptId());
        vo.setDeptName(entity.getDeptName());
        vo.setDiagnosis(entity.getDiagnosis());
        vo.setReasonType(entity.getReasonType());
        vo.setReason(entity.getReason());
        vo.setRecorderName(entity.getRecorderName());
        vo.setRecordTime(entity.getRecordTime());
        PathwayAdmissionVO snap = bizPathwayEnrollMapper.selectAdmissionSnapshot(admissionId);
        if (snap != null) {
            vo.setAdmissionNo(snap.getAdmissionNo());
        }
        return vo;
    }

    @Override
    public PageResult<PathwayNoEnrollVO> noEnrollListPage(NoEnrollPageQueryDTO dto) {
        if (dto.getDeptId() != null) {
            checkDeptAccess(dto.getDeptId());
        }
        Page<PathwayNoEnrollVO> page = new Page<>(dto.getPageNum(), dto.getPageSize());
        List<PathwayNoEnrollVO> records = bizPathwayNoEnrollMapper.selectNoEnrollPage(page, dto.getDeptId(),
                dto.getReasonType(), TextUtil.trimToNull(dto.getKeyword()));
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), records);
    }

    @Override
    public OrderCheckVO orderCheck(OrderCheckDTO dto) {
        OrderCheckVO vo = new OrderCheckVO();
        BizPathwayEnroll enroll = bizPathwayEnrollMapper.selectActiveByAdmission(dto.getAdmissionId());
        if (enroll == null) {
            vo.setEnrolled(false);
            return vo;
        }
        checkDeptAccess(enroll.getDeptId());
        vo.setEnrolled(true);
        vo.setEnrollId(enroll.getId());
        vo.setPathwayName(enroll.getPathwayName());
        vo.setVersion(enroll.getVersion());
        vo.setTotalDays(enroll.getTotalDays());
        Integer day = deriveCurrentDay(enroll.getStatus(), enroll.getEnrollDate(), enroll.getFinishDate(),
                enroll.getTotalDays());
        vo.setDayNo(day);

        List<PathwayStepVO> steps = bizPathwayStepMapper.selectStepsByPathwayId(enroll.getPathwayId());
        vo.setPlanSteps(steps.stream().filter(s -> Objects.equals(s.getDayNo(), day)).toList());
        // 纯文书模板（没有任何带编码步骤）不做偏离比对，避免自由文本模糊匹配误报刷屏
        List<PathwayStepVO> coded = steps.stream().filter(s -> TextUtil.hasText(s.getItemCode())).toList();
        vo.setComparable(!coded.isEmpty());
        if (vo.getComparable() && dto.getItems() != null) {
            Set<String> seen = new HashSet<>();
            for (OrderCheckDTO.CheckItem item : dto.getItems()) {
                String code = TextUtil.trimToNull(item.getItemCode());
                String name = TextUtil.trimToNull(item.getItemName());
                if (code == null && name == null) {
                    continue;
                }
                boolean onPath = coded.stream().anyMatch(s ->
                        (code != null && code.equals(s.getItemCode()))
                                || (name != null && name.equals(s.getItemName())));
                if (!onPath && seen.add(name != null ? name : code)) {
                    vo.getDeviations().add(new OrderCheckVO.Deviation(code, name));
                }
            }
        }
        return vo;
    }

    /**
     * 受限账号（如病区医生）只能碰授权科室患者的路径数据
     */
    private void checkDeptAccess(Long deptId) {
        Set<Long> allowed = deptScopeService.allowedDeptIds();
        if (allowed != null && (deptId == null || !allowed.contains(deptId))) {
            throw new BusinessException("无权访问该科室患者的路径数据");
        }
    }

    /**
     * 患者当前科室与入径快照科室任一在授权范围内即放行：转科后入径记录仍挂着旧科室。
     */
    private void checkDeptAccess(Long currentDeptId, Long enrollDeptId) {
        Set<Long> allowed = deptScopeService.allowedDeptIds();
        if (allowed == null) {
            return;
        }
        boolean currentOk = currentDeptId != null && allowed.contains(currentDeptId);
        boolean enrollOk = enrollDeptId != null && allowed.contains(enrollDeptId);
        if (!currentOk && !enrollOk) {
            throw new BusinessException("无权访问该科室患者的路径数据");
        }
    }

    /**
     * 草稿步骤变化后回算总日数（发布时再固化一次）
     */
    private void applyTotalDays(BizPathway pathway) {
        Integer maxDay = bizPathwayStepMapper.selectMaxDayNo(pathway.getId());
        int total = maxDay != null && maxDay > 0 ? maxDay : 0;
        if (!Objects.equals(pathway.getTotalDays(), total)) {
            pathway.setTotalDays(total);
            bizPathwayMapper.updateById(pathway);
        }
    }

    private void recountVariance(BizPathwayEnroll enroll) {
        long cnt = bizPathwayVarianceMapper.selectCount(new LambdaQueryWrapper<BizPathwayVariance>()
                .eq(BizPathwayVariance::getEnrollId, enroll.getId()));
        if (!Objects.equals(enroll.getVarianceCount(), (int) cnt)) {
            enroll.setVarianceCount((int) cnt);
            bizPathwayEnrollMapper.updateById(enroll);
        }
    }

    private BizPathway requirePathway(Long id) {
        BizPathway pathway = bizPathwayMapper.selectById(id);
        if (pathway == null) {
            throw new BusinessException("路径模板不存在或已删除");
        }
        return pathway;
    }

    private BizPathwayEnroll requireEnroll(Long id) {
        BizPathwayEnroll enroll = bizPathwayEnrollMapper.selectById(id);
        if (enroll == null) {
            throw new BusinessException("入径记录不存在或已删除");
        }
        return enroll;
    }
}
