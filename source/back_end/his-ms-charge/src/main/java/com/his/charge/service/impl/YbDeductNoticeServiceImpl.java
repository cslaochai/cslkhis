package com.his.charge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.charge.dto.*;
import com.his.charge.entity.BizInsuranceSettlement;
import com.his.charge.entity.BizYbDeductLog;
import com.his.charge.entity.BizYbDeductNotice;
import com.his.charge.entity.BizYbInspection;
import com.his.charge.entity.BizYbPrecheckResult;
import com.his.common.enums.YbDeductActionEnum;
import com.his.common.enums.YbDeductStatusEnum;
import com.his.common.enums.YbLossBearTypeEnum;
import com.his.charge.mapper.BizYbDeductLogMapper;
import com.his.charge.mapper.BizYbDeductNoticeMapper;
import com.his.charge.mapper.BizYbInspectionMapper;
import com.his.charge.mapper.BizYbPrecheckResultMapper;
import com.his.charge.service.InsuranceSettlementService;
import com.his.charge.service.YbDeductNoticeService;
import com.his.charge.vo.DeductLogVO;
import com.his.charge.vo.DeductNoticeDetailVO;
import com.his.charge.vo.DeductNoticeListVO;
import com.his.charge.vo.DeductReconcileVO;
import com.his.charge.vo.DeductSummaryVO;
import com.his.common.base.PageResult;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.spi.service.PatientFacadeService;
import com.his.spi.vo.PatientBriefVO;
import com.his.spi.service.RedisSequenceService;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 扣款通知服务实现（状态机见 YbDeductStatusEnum；每个动作都写一条留痕）。
 */
@Service
@RequiredArgsConstructor
public class YbDeductNoticeServiceImpl extends ServiceImpl<BizYbDeductNoticeMapper, BizYbDeductNotice> implements YbDeductNoticeService {

    private final BizYbDeductNoticeMapper bizYbDeductNoticeMapper;
    private final BizYbDeductLogMapper bizYbDeductLogMapper;
    private final BizYbInspectionMapper bizYbInspectionMapper;
    private final BizYbPrecheckResultMapper bizYbPrecheckResultMapper;
    private final InsuranceSettlementService insuranceSettlementService;
    private final PatientFacadeService patientFacadeService;
    private final RedisSequenceService redisSequenceService;

    @Override
    public PageResult<DeductNoticeListVO> listPage(DeductNoticePageQueryDTO queryDTO) {
        LocalDate today = LocalDate.now();
        LambdaQueryWrapper<BizYbDeductNotice> wrapper = new LambdaQueryWrapper<BizYbDeductNotice>()
                .eq(queryDTO.getDeductStatus() != null, BizYbDeductNotice::getDeductStatus, queryDTO.getDeductStatus())
                .eq(queryDTO.getSourceType() != null, BizYbDeductNotice::getSourceType, queryDTO.getSourceType())
                .eq(queryDTO.getViolationType() != null, BizYbDeductNotice::getViolationType, queryDTO.getViolationType())
                .eq(queryDTO.getInspectionId() != null, BizYbDeductNotice::getInspectionId, queryDTO.getInspectionId())
                .and(TextUtil.hasText(queryDTO.getKeyword()), w -> w
                        .like(BizYbDeductNotice::getDeductNo, queryDTO.getKeyword())
                        .or().like(BizYbDeductNotice::getPatientName, queryDTO.getKeyword())
                        .or().like(BizYbDeductNotice::getDeptName, queryDTO.getKeyword())
                        .or().like(BizYbDeductNotice::getInspectionNo, queryDTO.getKeyword())
                        .or().like(BizYbDeductNotice::getViolationDesc, queryDTO.getKeyword()))
                .orderByAsc(BizYbDeductNotice::getDeductStatus)
                .orderByAsc(BizYbDeductNotice::getHandleDeadline)
                .orderByDesc(BizYbDeductNotice::getId);
        if (Boolean.TRUE.equals(queryDTO.getOnlyOverdue())) {
            wrapper.in(BizYbDeductNotice::getDeductStatus, YbDeductStatusEnum.PENDING_CONFIRM.getCode(), YbDeductStatusEnum.APPEALING.getCode())
                    .lt(BizYbDeductNotice::getHandleDeadline, today);
        }
        IPage<BizYbDeductNotice> page = bizYbDeductNoticeMapper.selectPage(
                new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize()), wrapper);
        List<DeductNoticeListVO> voList = page.getRecords().stream()
                .map(entity -> toVO(entity, today)).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), voList);
    }

    @Override
    public DeductNoticeDetailVO getDetailById(Long id) {
        BizYbDeductNotice entity = require(id);
        DeductNoticeDetailVO vo = new DeductNoticeDetailVO();
        BeanUtils.copyProperties(entity, vo);
        LocalDate today = LocalDate.now();
        vo.setOverdue(isOverdue(entity, today));
        vo.setDeadlineDays(deadlineDays(entity, today));
        vo.setLogs(bizYbDeductLogMapper.selectList(new LambdaQueryWrapper<BizYbDeductLog>()
                        .eq(BizYbDeductLog::getNoticeId, entity.getId())
                        .orderByAsc(BizYbDeductLog::getOperateTime, BizYbDeductLog::getId))
                .stream().map(this::toLogVO).toList());
        return vo;
    }

    @Override
    public DeductSummaryVO summary() {
        DeductSummaryVO vo = bizYbDeductNoticeMapper.summary();
        return vo == null ? new DeductSummaryVO() : vo;
    }

    /**
     * 事后追规则：把局端扣款单按「规则编码 + 患者」对到院内 3101 事前提示上，算漏检率。
     *
     * <p>三个桶：①提示过仍被扣（预警有效但没人整改，管理问题）；②从未提示过（规则缺口，要补院端规则）；
     * ③扣款单没带规则编码（不可归因，不计入分母——否则历史单子把漏检率稀释成好看的数字）。
     * 对账窗口按通知日期（notice_date），不是扣款发生日期，与台账检索口径一致。
     */
    @Override
    public DeductReconcileVO reconcile(DeductReconcileQueryDTO queryDTO) {
        LocalDate start = queryDTO.getStartDate();
        LocalDate end = queryDTO.getEndDate();
        List<BizYbDeductNotice> deducts = bizYbDeductNoticeMapper.selectList(
                new LambdaQueryWrapper<BizYbDeductNotice>()
                        .ne(BizYbDeductNotice::getDeductStatus, YbDeductStatusEnum.CANCELLED.getCode())
                        .ge(start != null, BizYbDeductNotice::getNoticeDate, start)
                        .le(end != null, BizYbDeductNotice::getNoticeDate, end));
        List<BizYbPrecheckResult> prechecks = bizYbPrecheckResultMapper.selectList(
                new LambdaQueryWrapper<BizYbPrecheckResult>()
                        .ge(start != null, BizYbPrecheckResult::getHitTime, start == null ? null : start.atStartOfDay())
                        .le(end != null, BizYbPrecheckResult::getHitTime, end == null ? null : end.atTime(23, 59, 59)));

        // 事前提示过的事实：同一患者 + 同一规则即为提示过（患者维度配对，跨台账单号口径不一致，不用单号配）
        java.util.Set<String> warned = new java.util.HashSet<>();
        java.util.Map<String, String> ruleNames = new java.util.HashMap<>();
        java.util.Map<String, Integer> precheckHitsByRule = new java.util.HashMap<>();
        for (BizYbPrecheckResult p : prechecks) {
            String code = p.getRuleCode() == null ? "" : p.getRuleCode();
            warned.add(p.getPatientId() + "|" + code);
            if (TextUtil.hasText(p.getRuleName())) {
                ruleNames.putIfAbsent(code, p.getRuleName());
            }
            precheckHitsByRule.merge(code, 1, Integer::sum);
        }

        DeductReconcileVO vo = new DeductReconcileVO();
        vo.setPrecheckHitCount(prechecks.size());
        vo.setPrecheckHitAmount(prechecks.stream().map(p -> nz(p.getInvolveAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        vo.setRules(new java.util.ArrayList<>());

        java.util.Map<String, DeductReconcileVO.RuleRow> byRule = new java.util.LinkedHashMap<>();
        int attributed = 0;
        int total = 0;
        BigDecimal totalAmount = BigDecimal.ZERO;
        int warnedCount = 0;
        BigDecimal warnedAmount = BigDecimal.ZERO;
        int missedCount = 0;
        BigDecimal missedAmount = BigDecimal.ZERO;
        BigDecimal attributedAmount = BigDecimal.ZERO;

        for (BizYbDeductNotice d : deducts) {
            total++;
            BigDecimal amount = nz(d.getDeductAmount());
            totalAmount = totalAmount.add(amount);
            boolean hasRule = TextUtil.hasText(d.getAuditRuleCode());
            String code = hasRule ? d.getAuditRuleCode() : "";
            DeductReconcileVO.RuleRow row = byRule.computeIfAbsent(code, k -> {
                DeductReconcileVO.RuleRow r = new DeductReconcileVO.RuleRow();
                r.setRuleCode(k);
                r.setRuleName(k.isEmpty() ? "未标注规则" : ruleNames.getOrDefault(k, ""));
                r.setDeductCount(0);
                r.setDeductAmount(BigDecimal.ZERO);
                r.setWarnedCount(0);
                r.setWarnedAmount(BigDecimal.ZERO);
                r.setMissedCount(0);
                r.setMissedAmount(BigDecimal.ZERO);
                r.setPrecheckHitCount(precheckHitsByRule.getOrDefault(k, 0));
                return r;
            });
            row.setDeductCount(row.getDeductCount() + 1);
            row.setDeductAmount(row.getDeductAmount().add(amount));

            if (!hasRule) {
                row.setVerdict(3);
                continue;
            }
            attributed++;
            attributedAmount = attributedAmount.add(amount);
            if (warned.contains(d.getPatientId() + "|" + code)) {
                warnedCount++;
                warnedAmount = warnedAmount.add(amount);
                row.setWarnedCount(row.getWarnedCount() + 1);
                row.setWarnedAmount(row.getWarnedAmount().add(amount));
                row.setVerdict(1);
            } else {
                missedCount++;
                missedAmount = missedAmount.add(amount);
                row.setMissedCount(row.getMissedCount() + 1);
                row.setMissedAmount(row.getMissedAmount().add(amount));
                row.setVerdict(2);
            }
        }

        vo.setDeductCount(total);
        vo.setDeductAmount(totalAmount);
        vo.setAttributedCount(attributed);
        vo.setWarnedCount(warnedCount);
        vo.setWarnedAmount(warnedAmount);
        vo.setMissedCount(missedCount);
        vo.setMissedAmount(missedAmount);
        // 漏检率只在可归因金额上算：分母含不可归因部分等于自欺
        vo.setMissRate(attributedAmount.signum() == 0 ? BigDecimal.ZERO
                : missedAmount.multiply(BigDecimal.valueOf(100)).divide(attributedAmount, 2, java.math.RoundingMode.HALF_UP));
        vo.setRules(byRule.values().stream()
                .sorted((a, b) -> b.getDeductAmount().compareTo(a.getDeductAmount()))
                .toList());
        vo.setNote("按「局端规则编码 + 患者」与院内 3101 事前提示配对。扣款单未填规则编码的不计入漏检率分母。"
                + "漏检率高 = 院端规则库要补；提示过仍被扣 = 临床没按提示整改。");
        return vo;
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DeductNoticeListVO upsert(DeductNoticeUpsertDTO dto) {
        if (dto.getDeductAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("扣款金额必须大于 0");
        }
        if (dto.getHandleDeadline().isBefore(dto.getNoticeDate())) {
            throw new BusinessException("处理期限不能早于通知日期");
        }
        BizYbDeductNotice entity;
        boolean creating = dto.getId() == null;
        if (creating) {
            entity = new BizYbDeductNotice();
            entity.setDeductNo(redisSequenceService.generateYbDeductNo());
            entity.setDeductStatus(YbDeductStatusEnum.PENDING_CONFIRM.getCode());
        } else {
            entity = require(dto.getId());
            if (!YbDeductStatusEnum.PENDING_CONFIRM.matches(entity.getDeductStatus())) {
                throw new BusinessException("仅「待确认」的扣款通知可修改，已进入申诉/确认/缴回流程的单据请走对应动作");
            }
        }
        entity.setSourceType(dto.getSourceType());
        entity.setInspectionId(dto.getInspectionId());
        entity.setInspectionNo(resolveInspectionNo(dto.getInspectionId(), dto.getSourceType()));
        entity.setSettlementId(dto.getSettlementId());
        entity.setSettlementNo(resolveSettlementNo(dto.getSettlementId()));
        entity.setEncounterType(dto.getEncounterType());
        entity.setEncounterId(dto.getEncounterId());
        entity.setPatientId(dto.getPatientId());
        // 患者姓名/编号以库里的事实为准：前端传的是选择器快照，一旦漏传或传错，扣款单上就是空白
        PatientBriefVO patient = dto.getPatientId() == null ? null : patientFacadeService.findPatient(dto.getPatientId());
        if (dto.getPatientId() != null && patient == null) {
            throw new BusinessException("患者不存在或已删除");
        }
        entity.setPatientName(TextUtil.cut(patient == null ? dto.getPatientName() : patient.getPatientName(), 50));
        entity.setPatientNo(TextUtil.cut(patient == null ? dto.getPatientNo() : patient.getPatientNo(), 32));
        entity.setDeptId(dto.getDeptId());
        entity.setDeptName(TextUtil.cut(dto.getDeptName(), 100));
        entity.setDoctorName(TextUtil.cut(dto.getDoctorName(), 50));
        entity.setViolationType(dto.getViolationType());
        entity.setViolationDesc(TextUtil.cut(dto.getViolationDesc(), 500));
        entity.setAuditRuleCode(TextUtil.cut(dto.getAuditRuleCode(), 64));
        entity.setExternalAuditNo(TextUtil.cut(dto.getExternalAuditNo(), 64));
        entity.setDeductAmount(dto.getDeductAmount());
        entity.setNoticeDate(dto.getNoticeDate());
        entity.setHandleDeadline(dto.getHandleDeadline());
        entity.setRemark(TextUtil.cut(dto.getRemark(), 500));
        entity.setUpdateBy(UserUtils.getCurrentUser().getRealName());
        if (creating) {
            bizYbDeductNoticeMapper.insert(entity);
            writeLog(entity.getId(), YbDeductActionEnum.DRAFT_CREATE.getCode(), "扣款通知录入：" + entity.getDeductNo()
                    + "，金额 " + entity.getDeductAmount() + " 元", null);
        } else {
            bizYbDeductNoticeMapper.updateById(entity);
        }
        return toVO(entity, LocalDate.now());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void appeal(DeductAppealDTO dto) {
        BizYbDeductNotice entity = require(dto.getId());
        if (!YbDeductStatusEnum.PENDING_CONFIRM.matches(entity.getDeductStatus())) {
            throw new BusinessException("仅「待确认」的扣款通知可发起申诉");
        }
        String operator = UserUtils.getCurrentUser().getRealName();
        entity.setAppealReason(TextUtil.cut(dto.getAppealReason(), 500));
        entity.setAppealMaterial(TextUtil.cut(dto.getAppealMaterial(), 500));
        entity.setAppealBy(operator);
        entity.setAppealTime(LocalDateTime.now());
        entity.setDeductStatus(YbDeductStatusEnum.APPEALING.getCode());
        entity.setUpdateBy(operator);
        // 守卫下沉到 WHERE：读-判-写之间并发状态变更会使 Java 侧判断失效
        int rows = bizYbDeductNoticeMapper.update(entity, new LambdaUpdateWrapper<BizYbDeductNotice>()
                .eq(BizYbDeductNotice::getId, entity.getId())
                .eq(BizYbDeductNotice::getDeductStatus, YbDeductStatusEnum.PENDING_CONFIRM.getCode()));
        if (rows == 0) {
            throw new BusinessException("仅「待确认」的扣款通知可发起申诉（状态已被并发变更，请刷新后重试）");
        }
        writeLog(entity.getId(), YbDeductActionEnum.APPEAL_SUBMIT.getCode(), "提交申诉：" + entity.getAppealReason(), null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void appealResult(DeductAppealResultDTO dto) {
        BizYbDeductNotice entity = require(dto.getId());
        if (!YbDeductStatusEnum.APPEALING.matches(entity.getDeductStatus())) {
            throw new BusinessException("仅「申诉中」的扣款通知可录入申诉结果");
        }
        Integer result = dto.getAppealResult();
        if (result == null || (result != 1 && result != 2)) {
            throw new BusinessException("申诉结果取值不合法");
        }
        String operator = UserUtils.getCurrentUser().getRealName();
        entity.setAppealResult(result);
        entity.setAppealResultRemark(TextUtil.cut(dto.getAppealResultRemark(), 500));
        entity.setAppealResultBy(operator);
        entity.setAppealResultTime(LocalDateTime.now());
        entity.setDeductStatus(result == 1 ? YbDeductStatusEnum.APPEAL_SUCCESS.getCode() : YbDeductStatusEnum.WAIT_PAY.getCode());
        entity.setUpdateBy(operator);
        // 守卫下沉到 WHERE：读-判-写之间并发状态变更会使 Java 侧判断失效
        int rows = bizYbDeductNoticeMapper.update(entity, new LambdaUpdateWrapper<BizYbDeductNotice>()
                .eq(BizYbDeductNotice::getId, entity.getId())
                .eq(BizYbDeductNotice::getDeductStatus, YbDeductStatusEnum.APPEALING.getCode()));
        if (rows == 0) {
            throw new BusinessException("仅「申诉中」的扣款通知可录入申诉结果（状态已被并发变更，请刷新后重试）");
        }
        writeLog(entity.getId(), YbDeductActionEnum.APPEAL_RESULT.getCode(),
                (result == 1 ? "医保局回复：申诉成功，扣款撤销" : "医保局回复：申诉驳回，维持扣款待缴")
                        + (TextUtil.hasText(entity.getAppealResultRemark()) ? "（" + entity.getAppealResultRemark() + "）" : ""),
                null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(DeductConfirmDTO dto) {
        BizYbDeductNotice entity = require(dto.getId());
        int status = entity.getDeductStatus();
        if (status != YbDeductStatusEnum.PENDING_CONFIRM.getCode() && status != YbDeductStatusEnum.WAIT_PAY.getCode()) {
            throw new BusinessException("仅「待确认」或「维持扣款待缴」的扣款通知可确认追责");
        }
        BigDecimal deduct = entity.getDeductAmount();
        BigDecimal deptAmount = money(dto.getBearDeptAmount());
        BigDecimal empAmount = money(dto.getBearEmpAmount());
        // 入参已由 DTO 卡住 1-4，这里兜一层只为把「取不到枚举」仍报原来那句业务错误，而不是抛空指针
        YbLossBearTypeEnum bearType = dto.getLossBearType() == null
                ? null : YbLossBearTypeEnum.fromCode(dto.getLossBearType());
        if (bearType == null) {
            throw new BusinessException("损失承担方式不合法");
        }
        switch (bearType) {
            case HOSPITAL -> {
                deptAmount = BigDecimal.ZERO;
                empAmount = BigDecimal.ZERO;
            }
            case DEPT -> deptAmount = deptAmount.compareTo(BigDecimal.ZERO) > 0 ? deptAmount : deduct;
            case EMPLOYEE -> empAmount = empAmount.compareTo(BigDecimal.ZERO) > 0 ? empAmount : deduct;
            case DEPT_EMPLOYEE -> {
                if (deptAmount.compareTo(BigDecimal.ZERO) <= 0 && empAmount.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new BusinessException("科室+个人共担时必须至少填一侧的分摊金额");
                }
                if (deptAmount.add(empAmount).compareTo(deduct) > 0) {
                    throw new BusinessException("科室分摊 " + deptAmount + " + 个人分摊 " + empAmount
                            + " 已超过扣款金额 " + deduct + "，分摊不能超出实扣");
                }
            }
        }
        String operator = UserUtils.getCurrentUser().getRealName();
        entity.setLiableDeptId(dto.getLiableDeptId());
        entity.setLiableDeptName(TextUtil.cut(dto.getLiableDeptName(), 100));
        entity.setLiableEmpName(TextUtil.cut(dto.getLiableEmpName(), 64));
        entity.setLossBearType(dto.getLossBearType());
        entity.setBearDeptAmount(deptAmount);
        entity.setBearEmpAmount(empAmount);
        entity.setConfirmBy(operator);
        entity.setConfirmTime(LocalDateTime.now());
        entity.setDeductStatus(YbDeductStatusEnum.WAIT_PAY.getCode());
        entity.setUpdateBy(operator);
        // 守卫下沉到 WHERE：读-判-写之间并发状态变更会使 Java 侧判断失效
        int rows = bizYbDeductNoticeMapper.update(entity, new LambdaUpdateWrapper<BizYbDeductNotice>()
                .eq(BizYbDeductNotice::getId, entity.getId())
                .in(BizYbDeductNotice::getDeductStatus,
                        YbDeductStatusEnum.PENDING_CONFIRM.getCode(), YbDeductStatusEnum.WAIT_PAY.getCode()));
        if (rows == 0) {
            throw new BusinessException("仅「待确认」或「维持扣款待缴」的扣款通知可确认追责（状态已被并发变更，请刷新后重试）");
        }
        writeLog(entity.getId(), YbDeductActionEnum.CONFIRM_DEDUCT.getCode(), "确认扣款并追责：承担方式 " + entity.getLossBearType()
                + "，科室 " + deptAmount + " 元 / 个人 " + empAmount + " 元", deduct);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void payback(DeductPaybackDTO dto) {
        BizYbDeductNotice entity = require(dto.getId());
        if (!YbDeductStatusEnum.WAIT_PAY.matches(entity.getDeductStatus())) {
            throw new BusinessException("仅「维持扣款待缴」的扣款通知可录入缴回");
        }
        if (!TextUtil.hasText(entity.getConfirmBy())) {
            throw new BusinessException("请先完成「确认扣款并追责」再录入缴回，否则钱退了但没人对这笔扣款负责");
        }
        if (dto.getPaidAmount().compareTo(entity.getDeductAmount()) != 0) {
            throw new BusinessException("缴回金额必须等于扣款金额 " + entity.getDeductAmount()
                    + " 元；差额请由院内承担流程另行处理，不要在这里抹平");
        }
        String operator = UserUtils.getCurrentUser().getRealName();
        entity.setPaidAmount(dto.getPaidAmount());
        entity.setPaybackDate(dto.getPaybackDate());
        entity.setPaybackVoucher(TextUtil.cut(dto.getPaybackVoucher(), 100));
        entity.setPaybackBy(operator);
        entity.setPaybackTime(LocalDateTime.now());
        entity.setDeductStatus(YbDeductStatusEnum.PAID_BACK.getCode());
        entity.setUpdateBy(operator);
        // 守卫下沉到 WHERE：读-判-写之间并发状态变更会使 Java 侧判断失效
        int rows = bizYbDeductNoticeMapper.update(entity, new LambdaUpdateWrapper<BizYbDeductNotice>()
                .eq(BizYbDeductNotice::getId, entity.getId())
                .eq(BizYbDeductNotice::getDeductStatus, YbDeductStatusEnum.WAIT_PAY.getCode()));
        if (rows == 0) {
            throw new BusinessException("仅「维持扣款待缴」的扣款通知可录入缴回（状态已被并发变更，请刷新后重试）");
        }
        writeLog(entity.getId(), YbDeductActionEnum.PAYBACK_INPUT.getCode(), "财务缴回医保基金：" + entity.getPaidAmount()
                + " 元，凭证 " + entity.getPaybackVoucher(), entity.getPaidAmount());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(YbCancelDTO dto) {
        BizYbDeductNotice entity = require(dto.getId());
        if (!YbDeductStatusEnum.PENDING_CONFIRM.matches(entity.getDeductStatus())) {
            throw new BusinessException("仅「待确认」的扣款通知可作废；已进入申诉或缴回流程的请走对应动作");
        }
        String operator = UserUtils.getCurrentUser().getRealName();
        entity.setCancelReason(TextUtil.cut(dto.getReason(), 500));
        entity.setCancelBy(operator);
        entity.setCancelTime(LocalDateTime.now());
        entity.setDeductStatus(YbDeductStatusEnum.CANCELLED.getCode());
        entity.setUpdateBy(operator);
        // 守卫下沉到 WHERE：读-判-写之间并发状态变更会使 Java 侧判断失效
        int rows = bizYbDeductNoticeMapper.update(entity, new LambdaUpdateWrapper<BizYbDeductNotice>()
                .eq(BizYbDeductNotice::getId, entity.getId())
                .eq(BizYbDeductNotice::getDeductStatus, YbDeductStatusEnum.PENDING_CONFIRM.getCode()));
        if (rows == 0) {
            throw new BusinessException("仅「待确认」的扣款通知可作废；已进入申诉或缴回流程的请走对应动作（状态已被并发变更，请刷新后重试）");
        }
        writeLog(entity.getId(), YbDeductActionEnum.CANCEL.getCode(), "作废：" + entity.getCancelReason(), null);
    }

    private BizYbDeductNotice require(Long id) {
        BizYbDeductNotice entity = id == null ? null : bizYbDeductNoticeMapper.selectById(id);
        if (entity == null) {
            throw new BusinessException("扣款通知不存在或已删除");
        }
        return entity;
    }

    /**
     * sourceType=1 表示飞检现场发现，必须挂得上批次，否则「问题从哪来」这条线就断了
     */
    private String resolveInspectionNo(Long inspectionId, Integer sourceType) {
        if (inspectionId == null) {
            if (Integer.valueOf(1).equals(sourceType)) {
                throw new BusinessException("来源为「飞检现场发现」时必须关联飞检批次");
            }
            return null;
        }
        BizYbInspection inspection = bizYbInspectionMapper.selectById(inspectionId);
        if (inspection == null) {
            throw new BusinessException("关联的飞检批次不存在或已删除");
        }
        return inspection.getInspectNo();
    }

    private String resolveSettlementNo(Long settlementId) {
        if (settlementId == null) {
            return null;
        }
        BizInsuranceSettlement settlement = insuranceSettlementService.getSettlementDetail(settlementId);
        if (settlement == null) {
            throw new BusinessException("关联的医保结算清单不存在");
        }
        return settlement.getSettlementNo();
    }

    private void writeLog(Long noticeId, int action, String detail, BigDecimal amount) {
        BizYbDeductLog log = new BizYbDeductLog();
        log.setNoticeId(noticeId);
        log.setAction(action);
        log.setDetail(TextUtil.cut(detail, 1000));
        log.setAmount(amount);
        log.setOperator(UserUtils.getCurrentUser().getRealName());
        log.setOperateTime(LocalDateTime.now());
        bizYbDeductLogMapper.insert(log);
    }

    private DeductNoticeListVO toVO(BizYbDeductNotice entity, LocalDate today) {
        DeductNoticeListVO vo = new DeductNoticeListVO();
        BeanUtils.copyProperties(entity, vo);
        vo.setOverdue(isOverdue(entity, today));
        vo.setDeadlineDays(deadlineDays(entity, today));
        return vo;
    }

    private boolean isOverdue(BizYbDeductNotice entity, LocalDate today) {
        boolean open = entity.getDeductStatus() == YbDeductStatusEnum.PENDING_CONFIRM.getCode()
                || entity.getDeductStatus() == YbDeductStatusEnum.APPEALING.getCode();
        return open && entity.getHandleDeadline() != null && entity.getHandleDeadline().isBefore(today);
    }

    private Integer deadlineDays(BizYbDeductNotice entity, LocalDate today) {
        if (entity.getHandleDeadline() == null) {
            return null;
        }
        return (int) ChronoUnit.DAYS.between(today, entity.getHandleDeadline());
    }

    private DeductLogVO toLogVO(BizYbDeductLog entity) {
        DeductLogVO vo = new DeductLogVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }

    private BigDecimal money(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
