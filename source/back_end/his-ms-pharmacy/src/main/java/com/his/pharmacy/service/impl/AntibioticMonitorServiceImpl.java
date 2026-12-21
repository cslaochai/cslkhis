package com.his.pharmacy.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.his.common.base.PageResult;
import com.his.common.constant.DictTypeConst;
import com.his.common.enums.IncisionReviewResultEnum;
import com.his.common.enums.StatsScopeEnum;
import com.his.common.exception.BusinessException;
import com.his.spi.service.RedisSequenceService;
import com.his.common.util.DateFormats;
import com.his.common.util.TextUtil;
import com.his.pharmacy.dto.AntibioticStatsGenerateDTO;
import com.his.pharmacy.dto.AntibioticStatsPageQueryDTO;
import com.his.pharmacy.dto.IncisionReviewPageQueryDTO;
import com.his.pharmacy.dto.IncisionReviewUpsertDTO;
import com.his.pharmacy.entity.BizAntibioticIncisionReview;
import com.his.pharmacy.entity.BizAntibioticStats;
import com.his.common.enums.AntibioticProblemTypeEnum;
import com.his.pharmacy.mapper.AntibioticCatalogMapper;
import com.his.pharmacy.mapper.AntibioticStatMapper;
import com.his.pharmacy.mapper.BizAntibioticIncisionReviewMapper;
import com.his.pharmacy.mapper.BizAntibioticStatsMapper;
import com.his.pharmacy.service.AntibioticMonitorService;
import com.his.pharmacy.vo.*;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.DictCacheService;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 抗菌药物使用监测与 I 类切口预防用药点评。
 */
@Service
@RequiredArgsConstructor
public class AntibioticMonitorServiceImpl implements AntibioticMonitorService {
    private static final int EXPORT_MAX = 5000;
    /**
     * 围手术期用药证据窗口：手术开始前后各 24 小时（与原逐台次查询的 SQL 窗口一致）
     */
    private static final long PERIOP_WINDOW_MINUTES = 24L * 60L;
    /**
     * 评审/专项整治常用阈值，只作提示不判定（写在 VO 里给前端对照）
     */
    private static final BigDecimal TARGET_AUD = new BigDecimal("40.00");
    private static final BigDecimal TARGET_OP_USAGE_RATE = new BigDecimal("20.00");
    private static final BigDecimal TARGET_IP_USAGE_RATE = new BigDecimal("60.00");
    private static final BigDecimal TARGET_MICRO_RATE = new BigDecimal("50.00");

    private final AntibioticStatMapper antibioticStatMapper;

    private final BizAntibioticStatsMapper bizAntibioticStatsMapper;

    private final BizAntibioticIncisionReviewMapper bizAntibioticIncisionReviewMapper;

    private final AntibioticCatalogMapper antibioticCatalogMapper;

    private final DictCacheService dictCacheService;

    private final RedisSequenceService redisSequenceService;

    private final DeptScopeService deptScopeService;

    @Override
    public PageResult<AntibioticStatsVO> listPage(AntibioticStatsPageQueryDTO query) {
        List<Long> deptIds = deptScopeService.scopedDeptIds(null);
        LambdaQueryWrapper<BizAntibioticStats> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TextUtil.hasText(query.getStatMonth()), BizAntibioticStats::getStatMonth, query.getStatMonth())
                .eq(query.getScopeType() != null, BizAntibioticStats::getScopeType, query.getScopeType())
                // 科室快照归属科室（dept_id 引用 sys_dept）：按岗位科室数据权限收敛，全院汇总行（dept_id 为空）对受限岗位不可见（A 类）
                .in(deptIds != null, BizAntibioticStats::getDeptId, deptIds)
                .orderByDesc(BizAntibioticStats::getStatMonth)
                .orderByAsc(BizAntibioticStats::getScopeType)
                .orderByAsc(BizAntibioticStats::getId);
        Page<BizAntibioticStats> page = bizAntibioticStatsMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        if (CollectionUtils.isEmpty(page.getRecords())) {
            return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), Collections.emptyList());
        }
        List<AntibioticStatsVO> vos = page.getRecords().stream().map(this::toStatsVO).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), vos);
    }

    @Override
    public AntibioticStatsVO previewStats(String statMonth) {
        // 全院试算聚合了所有科室的数据：受限岗位直接拒绝（全院口径不走科室收口）
        if (deptScopeService.scopedDeptIds(null) != null) {
            throw new BusinessException("当前岗位数据范围不含全院，无法试算全院统计");
        }
        YearMonth ym = requireMonth(statMonth);
        BizAntibioticStats row = compute(statMonth, ym.atDay(1), ym.atEndOfMonth(),
                StatsScopeEnum.HOSPITAL.getCode(), null, null);
        AntibioticStatsVO vo = toStatsVO(row);
        vo.setRemark("实时试算（未落库）：与已生成快照可能存在差异，报数请以快照为准");
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<AntibioticStatsVO> generateStats(AntibioticStatsGenerateDTO dto) {
        YearMonth ym = requireMonth(dto.getStatMonth());
        LocalDate from = ym.atDay(1);
        LocalDate to = ym.atEndOfMonth();
        String operator = UserUtils.getCurrentUser().getRealName();

        List<AntibioticStatsVO> result = new ArrayList<>();
        if (dto.getScopeType() == StatsScopeEnum.DEPT.getCode()) {
            List<MonitorDeptRowVO> depts = antibioticStatMapper.selectDischargeDepts(from, to);
            if (CollectionUtils.isEmpty(depts)) {
                throw new BusinessException(ym + " 没有出院患者，无法按科室生成监测指标");
            }
            // 按科室生成只落在授权科室范围内（A 类）：范围外的科室直接跳过
            List<Long> deptIds = deptScopeService.scopedDeptIds(null);
            if (deptIds != null) {
                depts = depts.stream().filter(d -> deptIds.contains(d.getDeptId())).toList();
                if (depts.isEmpty()) {
                    throw new BusinessException("当前岗位数据范围内没有可统计的科室");
                }
            }
            for (MonitorDeptRowVO dept : depts) {
                BizAntibioticStats row = compute(dto.getStatMonth(), from, to,
                        StatsScopeEnum.DEPT.getCode(), dept.getDeptId(), dept.getDeptName());
                result.add(toStatsVO(upsertRow(row, operator, dto.getRemark())));
            }
        } else {
            // 全院统计聚合了所有科室的数据：受限岗位直接拒绝（全院口径不走科室收口）
            if (deptScopeService.scopedDeptIds(null) != null) {
                throw new BusinessException("当前岗位数据范围不含全院，无法生成全院统计");
            }
            BizAntibioticStats row = compute(dto.getStatMonth(), from, to,
                    StatsScopeEnum.HOSPITAL.getCode(), null, "全院");
            result.add(toStatsVO(upsertRow(row, operator, dto.getRemark())));
        }
        return result;
    }

    @Override
    public String statsExportCsv(AntibioticStatsPageQueryDTO query) {
        List<Long> deptIds = deptScopeService.scopedDeptIds(null);
        LambdaQueryWrapper<BizAntibioticStats> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(TextUtil.hasText(query.getStatMonth()), BizAntibioticStats::getStatMonth, query.getStatMonth())
                .eq(query.getScopeType() != null, BizAntibioticStats::getScopeType, query.getScopeType())
                // 与列表同口径：按岗位科室数据权限收敛，全院汇总行对受限岗位不可见（A 类）
                .in(deptIds != null, BizAntibioticStats::getDeptId, deptIds)
                .orderByDesc(BizAntibioticStats::getStatMonth)
                .orderByAsc(BizAntibioticStats::getId);
        long total = bizAntibioticStatsMapper.selectCount(wrapper);
        if (total > EXPORT_MAX) {
            throw new BusinessException("导出上限 " + EXPORT_MAX + " 行，当前 " + total + " 行，请先按月筛选");
        }
        List<BizAntibioticStats> rows = bizAntibioticStatsMapper.selectList(wrapper);

        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF'); // BOM：Excel 打开中文不乱码
        sb.append("统计月份,范围,科室,门急诊处方数,抗菌药处方数,门诊使用率(%),出院患者数,使用抗菌药人数,住院使用率(%),"
                + "人天数,累计DDD数,使用强度AUD,使用抗菌药住院人数,微生物送检人数,送检率(%),未匹配医嘱数,生成人,生成时间\n");
        for (BizAntibioticStats r : rows) {
            sb.append(csv(r.getStatMonth())).append(',')
                    .append(r.getScopeType() != null && r.getScopeType() == StatsScopeEnum.DEPT.getCode() ? "科室" : "全院").append(',')
                    .append(csv(r.getDeptName())).append(',')
                    .append(r.getOpRxCount()).append(',')
                    .append(r.getOpAbxRxCount()).append(',')
                    .append(r.getOpUsageRate()).append(',')
                    .append(r.getIpDischargeCount()).append(',')
                    .append(r.getIpAbxPatientCount()).append(',')
                    .append(r.getIpUsageRate()).append(',')
                    .append(r.getPatientDays()).append(',')
                    .append(r.getDdds()).append(',')
                    .append(r.getAud()).append(',')
                    .append(r.getAbxTreatCount()).append(',')
                    .append(r.getMicroSubmitCount()).append(',')
                    .append(r.getMicroSubmitRate()).append(',')
                    .append(r.getUnmatchedOrderCount()).append(',')
                    .append(csv(r.getGenerateBy())).append(',')
                    .append(r.getGenerateTime() == null ? "" : DateFormats.DATETIME.format(r.getGenerateTime()))
                    .append('\n');
        }
        return sb.toString();
    }

    /**
     * 指标复算（试算与落库共用，保证两处口径一致）。
     *
     * <p>deptId 为 null = 全院；非 null 时所有查询按科室过滤。
     */
    private BizAntibioticStats compute(String statMonth, LocalDate from, LocalDate to,
                                       int scopeType, Long deptId, String deptName) {
        BizAntibioticStats row = new BizAntibioticStats();
        row.setStatMonth(statMonth);
        row.setScopeType(scopeType);
        row.setDeptId(deptId);
        row.setDeptName(deptName);

        long opRx = antibioticStatMapper.countOpRx(from, to, deptId);
        long opAbxRx = antibioticStatMapper.countOpAbxRx(from, to, deptId);
        long ipDischarge = antibioticStatMapper.countIpDischarge(from, to, deptId);
        long ipAbx = antibioticStatMapper.countIpAbxPatient(from, to, deptId);
        long patientDays = antibioticStatMapper.sumPatientDays(from, to, deptId);
        BigDecimal ddds = antibioticStatMapper.sumIpDdds(from, to, deptId);
        long micro = antibioticStatMapper.countMicroSubmit(from, to, deptId);
        long unmatched = antibioticStatMapper.countUnmatchedOrders(from, to, deptId);

        row.setOpRxCount((int) opRx);
        row.setOpAbxRxCount((int) opAbxRx);
        row.setOpUsageRate(rate(opAbxRx, opRx));
        row.setIpDischargeCount((int) ipDischarge);
        row.setIpAbxPatientCount((int) ipAbx);
        row.setIpUsageRate(rate(ipAbx, ipDischarge));
        row.setPatientDays((int) patientDays);
        row.setDdds(ddds == null ? BigDecimal.ZERO : ddds.setScale(2, RoundingMode.HALF_UP));
        row.setAud(aud(row.getDdds(), patientDays));
        row.setAbxTreatCount((int) ipAbx);
        row.setMicroSubmitCount((int) micro);
        row.setMicroSubmitRate(rate(micro, ipAbx));
        row.setUnmatchedOrderCount((int) unmatched);
        return row;
    }

    /**
     * 同月同范围覆盖（唯一键 uk_antibiotic_stats，不含 del_flag，不走软删）
     */
    private BizAntibioticStats upsertRow(BizAntibioticStats row, String operator, String remark) {
        BizAntibioticStats exist = bizAntibioticStatsMapper.selectOne(new LambdaQueryWrapper<BizAntibioticStats>()
                .eq(BizAntibioticStats::getStatMonth, row.getStatMonth())
                .eq(BizAntibioticStats::getScopeType, row.getScopeType())
                .eq(row.getDeptId() != null, BizAntibioticStats::getDeptId, row.getDeptId())
                .isNull(row.getDeptId() == null, BizAntibioticStats::getDeptId)
                .last("LIMIT 1"));
        row.setGenerateBy(operator);
        row.setGenerateTime(LocalDateTime.now());
        row.setRemark(TextUtil.hasText(remark) ? remark.trim() : null);
        if (exist == null) {
            bizAntibioticStatsMapper.insert(row);
            return row;
        }
        row.setId(exist.getId());
        bizAntibioticStatsMapper.updateById(row);
        return row;
    }

    // I 类切口预防用药点评

    @Override
    public List<IncisionCandidateVO> incisionCandidates() {
        List<IncisionCandidateVO> list = antibioticStatMapper.selectIncisionCandidates(200);
        // 逐台次查围手术期医嘱是 200 次多表 JOIN（实测 1.4 秒）：改成一次批量取，再按窗口裁剪
        List<Long> admissionIds = list.stream().map(IncisionCandidateVO::getAdmissionId)
                .filter(Objects::nonNull).distinct().toList();
        Map<Long, List<IncisionDrugCandidateVO>> drugMap = new HashMap<>();
        if (!admissionIds.isEmpty()) {
            for (IncisionDrugCandidateVO drug : antibioticStatMapper.selectPeriopAntibioticOrdersBatch(admissionIds)) {
                drugMap.computeIfAbsent(drug.getAdmissionId(), k -> new ArrayList<>()).add(drug);
            }
        }
        for (IncisionCandidateVO vo : list) {
            List<IncisionDrugCandidateVO> drugs = new ArrayList<>();
            if (vo.getAdmissionId() != null && vo.getOperationTime() != null) {
                // 窗口口径与原逐条查询一致：手术开始前后各 24 小时
                for (IncisionDrugCandidateVO d : drugMap.getOrDefault(vo.getAdmissionId(), List.of())) {
                    if (d.getStartTime() == null) {
                        continue;
                    }
                    long minutes = java.time.Duration.between(vo.getOperationTime(), d.getStartTime()).toMinutes();
                    if (Math.abs(minutes) > PERIOP_WINDOW_MINUTES) {
                        continue;
                    }
                    IncisionDrugCandidateVO copy = copyDrug(d);
                    copy.setMinutesFromIncision(minutes);
                    drugs.add(copy);
                }
                drugs.sort(Comparator.comparing(IncisionDrugCandidateVO::getStartTime));
            }
            vo.setDrugCandidates(drugs);
        }
        return list;
    }

    private IncisionDrugCandidateVO copyDrug(IncisionDrugCandidateVO src) {
        IncisionDrugCandidateVO vo = new IncisionDrugCandidateVO();
        vo.setOrderId(src.getOrderId());
        vo.setDrugId(src.getDrugId());
        vo.setDrugName(src.getDrugName());
        vo.setItemName(src.getItemName());
        vo.setAntibioticLevel(src.getAntibioticLevel());
        vo.setAntibioticLevelText(dictCacheService.getDicDataLabel(DictTypeConst.ANTIBIOTIC_LEVEL, src.getAntibioticLevel()));
        vo.setQuantity(src.getQuantity());
        vo.setUnit(src.getUnit());
        vo.setStartTime(src.getStartTime());
        vo.setOrderStatus(src.getOrderStatus());
        return vo;
    }

    @Override
    public PageResult<IncisionReviewVO> incisionReviewListPage(IncisionReviewPageQueryDTO query) {
        String keyword = query.getKeyword() == null ? null : query.getKeyword().trim();
        LambdaQueryWrapper<BizAntibioticIncisionReview> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(TextUtil.hasText(keyword), w -> w
                        .like(BizAntibioticIncisionReview::getPatientName, keyword)
                        .or().like(BizAntibioticIncisionReview::getOperationName, keyword))
                .eq(query.getReviewResult() != null, BizAntibioticIncisionReview::getReviewResult, query.getReviewResult())
                .orderByDesc(BizAntibioticIncisionReview::getId);
        Page<BizAntibioticIncisionReview> page = bizAntibioticIncisionReviewMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        if (CollectionUtils.isEmpty(page.getRecords())) {
            return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), Collections.emptyList());
        }
        List<IncisionReviewVO> vos = page.getRecords().stream().map(this::toIncisionVO).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), vos);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IncisionReviewVO incisionReviewUpsert(IncisionReviewUpsertDTO dto) {
        boolean unreasonable = dto.getReviewResult() == IncisionReviewResultEnum.UNREASONABLE.getCode();
        List<String> codes = dto.getProblemTypes() == null ? List.of()
                : dto.getProblemTypes().stream().map(String::trim).filter(TextUtil::hasText).toList();
        if (unreasonable) {
            if (codes.isEmpty()) {
                throw new BusinessException("结论为不合理时必须选择问题码");
            }
            // 每个问题码合法性由 IncisionReviewUpsertDTO.problemTypes 的 @AllowedValues 在边界校验
            if (!TextUtil.hasText(dto.getReviewOpinion())) {
                throw new BusinessException("结论为不合理时必须填写点评意见");
            }
        }
        // B 类：只有勾了联合用药才必填理由，条件必填
        if (dto.getComboFlag() != null && dto.getComboFlag() == 1 && !TextUtil.hasText(dto.getComboReason())) {
            throw new BusinessException("联合用药必须填写联合理由");
        }

        BizAntibioticIncisionReview entity;
        if (dto.getId() != null) {
            entity = bizAntibioticIncisionReviewMapper.selectById(dto.getId());
            if (entity == null) {
                throw new BusinessException("点评记录不存在");
            }
        } else {
            BizAntibioticIncisionReview exist = bizAntibioticIncisionReviewMapper.selectOne(
                    new LambdaQueryWrapper<BizAntibioticIncisionReview>()
                            .eq(BizAntibioticIncisionReview::getOperationApplyId, dto.getOperationApplyId())
                            .last("LIMIT 1"));
            if (exist != null) {
                throw new BusinessException("该手术已点评过（" + exist.getReviewNo() + "），请直接修改那条");
            }
            IncisionCandidateVO candidate = antibioticStatMapper.selectIncisionCandidates(200).stream()
                    .filter(c -> c.getOperationApplyId().equals(dto.getOperationApplyId()))
                    .findFirst().orElse(null);
            entity = new BizAntibioticIncisionReview();
            entity.setReviewNo(redisSequenceService.generateAntibioticReviewNo());
            entity.setOperationApplyId(dto.getOperationApplyId());
            if (candidate != null) {
                entity.setApplyNo(candidate.getApplyNo());
                entity.setAdmissionId(candidate.getAdmissionId());
                entity.setPatientId(candidate.getPatientId());
                entity.setPatientName(candidate.getPatientName());
                entity.setDeptName(candidate.getDeptName());
                entity.setOperationName(candidate.getOperationName());
                entity.setOperationCode(candidate.getOperationCode());
                entity.setOperationTime(candidate.getOperationTime());
                entity.setSurgeonName(candidate.getSurgeonName());
            } else {
                throw new BusinessException("该手术不在待点评范围内（仅已完成且切口等级为 I 类的手术）");
            }
            entity.setIncisionLevel(1);
            entity.setCreateBy(UserUtils.getCurrentUser().getRealName());
        }

        entity.setDrugId(dto.getDrugId());
        if (dto.getDrugId() != null) {
            var drug = antibioticCatalogMapper.selectAntibioticDrugs().stream()
                    .filter(d -> d.getId().equals(dto.getDrugId())).findFirst().orElse(null);
            entity.setDrugName(drug == null ? null : drug.getDrugName());
            entity.setAntibioticLevel(drug == null ? null : drug.getAntibioticLevel());
        } else {
            entity.setDrugName(null);
            entity.setAntibioticLevel(null);
        }
        entity.setIndicationFlag(dto.getIndicationFlag() == null ? 0 : dto.getIndicationFlag());
        entity.setTimingType(dto.getTimingType());
        entity.setCourseHours(dto.getCourseHours());
        entity.setComboFlag(dto.getComboFlag() == null ? 0 : dto.getComboFlag());
        entity.setComboReason(TextUtil.hasText(dto.getComboReason()) ? dto.getComboReason().trim() : null);
        entity.setConsultFlag(dto.getConsultFlag() == null ? 0 : dto.getConsultFlag());
        entity.setReviewResult(dto.getReviewResult());
        entity.setProblemTypes(unreasonable ? (codes.isEmpty() ? null : String.join(",", codes)) : null);
        entity.setReviewOpinion(TextUtil.hasText(dto.getReviewOpinion()) ? dto.getReviewOpinion().trim() : null);
        entity.setReviewerId(UserUtils.getCurrentUser().getEmployeeId());
        entity.setReviewerName(UserUtils.getCurrentUser().getRealName());
        entity.setReviewTime(LocalDateTime.now());
        entity.setRemark(TextUtil.hasText(dto.getRemark()) ? dto.getRemark().trim() : null);

        // 一致性兜底：用了特殊使用级却没会诊同意 → 问题码必须挂 47
        if (unreasonable && entity.getAntibioticLevel() != null && entity.getAntibioticLevel() == 3
                && entity.getConsultFlag() != null && entity.getConsultFlag() == 0
                && (entity.getProblemTypes() == null
                || !entity.getProblemTypes().contains(AntibioticProblemTypeEnum.SPECIAL_USE_NO_CONSULT.getCode()))) {
            throw new BusinessException("使用特殊使用级抗菌药物且未经会诊同意时，问题码必须包含「47 特殊使用级无会诊」");
        }

        if (entity.getId() == null) {
            bizAntibioticIncisionReviewMapper.insert(entity);
        } else {
            bizAntibioticIncisionReviewMapper.updateById(entity);
        }
        return toIncisionVO(entity);
    }

    // 内部

    private YearMonth requireMonth(String month) {
        // C 类：实时试算入口只有 @RequestParam 的裸字符串，没有 DTO 可挂注解；生成入口的必填已由 DTO 兜住
        if (!TextUtil.hasText(month)) {
            throw new BusinessException("统计月份不能为空");
        }
        try {
            return YearMonth.parse(month.trim());
        } catch (Exception e) {
            throw new BusinessException("统计月份格式应为 yyyy-MM");
        }
    }

    /**
     * 百分比（分母为 0 记 0，不除）
     */
    private BigDecimal rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(numerator)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    /**
     * AUD = DDDs × 100 / 人天数（人天数为 0 记 0，不除）
     */
    private BigDecimal aud(BigDecimal ddds, long patientDays) {
        if (patientDays <= 0 || ddds == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return ddds.multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(patientDays), 2, RoundingMode.HALF_UP);
    }

    private AntibioticStatsVO toStatsVO(BizAntibioticStats e) {
        AntibioticStatsVO vo = new AntibioticStatsVO();
        vo.setId(e.getId());
        vo.setStatMonth(e.getStatMonth());
        vo.setScopeType(e.getScopeType());
        vo.setScopeTypeText(e.getScopeType() != null && e.getScopeType() == StatsScopeEnum.DEPT.getCode() ? "科室" : "全院");
        vo.setDeptId(e.getDeptId());
        vo.setDeptName(e.getDeptName());
        vo.setOpRxCount(e.getOpRxCount());
        vo.setOpAbxRxCount(e.getOpAbxRxCount());
        vo.setOpUsageRate(e.getOpUsageRate());
        vo.setIpDischargeCount(e.getIpDischargeCount());
        vo.setIpAbxPatientCount(e.getIpAbxPatientCount());
        vo.setIpUsageRate(e.getIpUsageRate());
        vo.setPatientDays(e.getPatientDays());
        vo.setDdds(e.getDdds());
        vo.setAud(e.getAud());
        vo.setAbxTreatCount(e.getAbxTreatCount());
        vo.setMicroSubmitCount(e.getMicroSubmitCount());
        vo.setMicroSubmitRate(e.getMicroSubmitRate());
        vo.setUnmatchedOrderCount(e.getUnmatchedOrderCount());
        vo.setAudTarget(TARGET_AUD);
        vo.setOpUsageRateTarget(TARGET_OP_USAGE_RATE);
        vo.setIpUsageRateTarget(TARGET_IP_USAGE_RATE);
        vo.setMicroSubmitRateTarget(TARGET_MICRO_RATE);
        vo.setGenerateBy(e.getGenerateBy());
        vo.setGenerateTime(e.getGenerateTime());
        vo.setRemark(e.getRemark());
        return vo;
    }

    private IncisionReviewVO toIncisionVO(BizAntibioticIncisionReview e) {
        IncisionReviewVO vo = new IncisionReviewVO();
        vo.setId(e.getId());
        vo.setReviewNo(e.getReviewNo());
        vo.setOperationApplyId(e.getOperationApplyId());
        vo.setApplyNo(e.getApplyNo());
        vo.setAdmissionId(e.getAdmissionId());
        vo.setPatientId(e.getPatientId());
        vo.setPatientName(e.getPatientName());
        vo.setDeptName(e.getDeptName());
        vo.setOperationName(e.getOperationName());
        vo.setOperationCode(e.getOperationCode());
        vo.setOperationTime(e.getOperationTime());
        vo.setSurgeonName(e.getSurgeonName());
        vo.setIncisionLevel(e.getIncisionLevel());
        vo.setDrugId(e.getDrugId());
        vo.setDrugName(e.getDrugName());
        vo.setAntibioticLevel(e.getAntibioticLevel());
        vo.setAntibioticLevelText(dictCacheService.getDicDataLabel(DictTypeConst.ANTIBIOTIC_LEVEL, e.getAntibioticLevel()));
        vo.setIndicationFlag(e.getIndicationFlag());
        vo.setTimingType(e.getTimingType());
        vo.setTimingTypeText(dictCacheService.getDicDataLabel(DictTypeConst.ANTIBIOTIC_TIMING, e.getTimingType()));
        vo.setCourseHours(e.getCourseHours());
        vo.setComboFlag(e.getComboFlag());
        vo.setComboReason(e.getComboReason());
        vo.setConsultFlag(e.getConsultFlag());
        vo.setReviewResult(e.getReviewResult());
        vo.setReviewResultText(e.getReviewResult() == null ? null
                : e.getReviewResult() == IncisionReviewResultEnum.REASONABLE.getCode() ? "合理" : "不合理");
        vo.setProblemTypes(e.getProblemTypes());
        vo.setProblemTypesText(problemText(e.getProblemTypes()));
        vo.setReviewOpinion(e.getReviewOpinion());
        vo.setReviewerId(e.getReviewerId());
        vo.setReviewerName(e.getReviewerName());
        vo.setReviewTime(e.getReviewTime());
        vo.setCreateBy(e.getCreateBy());
        vo.setCreateTime(e.getCreateTime());
        vo.setRemark(e.getRemark());
        return vo;
    }

    private String problemText(String codes) {
        if (!TextUtil.hasText(codes)) {
            return null;
        }
        return Arrays.stream(codes.split(","))
                .map(String::trim)
                .filter(TextUtil::hasText)
                .map(AntibioticProblemTypeEnum::getLabel)
                .filter(TextUtil::hasText)
                .reduce((a, b) -> a + "、" + b).orElse(null);
    }

    private String csv(String v) {
        if (v == null) {
            return "";
        }
        String s = v.replace("\"", "\"\"");
        return s.contains(",") || s.contains("\"") || s.contains("\n") ? "\"" + s + "\"" : s;
    }
}