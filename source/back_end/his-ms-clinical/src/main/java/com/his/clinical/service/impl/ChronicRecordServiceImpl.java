package com.his.clinical.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.base.PageResult;
import com.his.common.exception.BusinessException;
import com.his.spi.service.RedisSequenceService;
import com.his.common.util.TextUtil;
import com.his.clinical.dto.ChronicCancelDTO;
import com.his.clinical.dto.ChronicPageQueryDTO;
import com.his.clinical.dto.ChronicReviewDTO;
import com.his.clinical.dto.ChronicTerminateDTO;
import com.his.clinical.dto.ChronicUpsertDTO;
import com.his.clinical.entity.BizChronicRecord;
import com.his.clinical.entity.BizChronicReview;
import com.his.clinical.entity.BizFollowupTask;
import com.his.clinical.entity.BizPrescription;
import com.his.clinical.entity.SysLongRxDisease;
import com.his.common.enums.ChronicComplianceEnum;
import com.his.common.enums.ChronicConfirmStatusEnum;
import com.his.common.enums.ChronicControlStatusEnum;
import com.his.common.enums.ChronicReviewConclusionEnum;
import com.his.common.enums.EnableStatusEnum;
import com.his.common.enums.FollowupTaskStatusEnum;
import com.his.common.enums.PrescriptionStatusEnum;
import com.his.common.enums.YesOrNoEnum;
import com.his.clinical.mapper.BizChronicRecordMapper;
import com.his.clinical.mapper.BizChronicReviewMapper;
import com.his.clinical.mapper.BizPrescriptionMapper;
import com.his.clinical.service.ChronicRecordService;
import com.his.clinical.service.FollowupTaskService;
import com.his.clinical.service.LongRxDiseaseService;
import com.his.clinical.support.ChronicEnrollScope;
import com.his.clinical.support.LongRxIcdMatcher;
import com.his.common.constant.DictTypeConst;
import com.his.clinical.vo.ChronicEnrollQualificationVO;
import com.his.clinical.vo.ChronicReviewVO;
import com.his.clinical.vo.ChronicStatDiseaseVO;
import com.his.clinical.vo.ChronicStatVO;
import com.his.common.enums.YbChronicDisplayStatusEnum;
import com.his.common.enums.YbChronicRegStatusEnum;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.service.YbChronicRegFacadeService;
import com.his.spi.vo.DeptBriefVO;
import com.his.spi.vo.DictItemVO;
import com.his.spi.vo.EmployeeBriefVO;
import com.his.spi.vo.YbChronicRegBriefVO;
import com.his.spi.vo.ChronicMyRecordsVO;
import com.his.spi.vo.ChronicRecordListVO;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.SysMessageService;
import com.his.common.enums.BizTypeEnum;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import cn.hutool.json.JSONUtil;

/**
 * 慢病建档/认定（M1，医生工作站）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChronicRecordServiceImpl extends ServiceImpl<BizChronicRecordMapper, BizChronicRecord> implements ChronicRecordService {

    /**
     * 认定/复审后的默认有效期（月）：按长期处方管理规范「每 3 个月评估、每年复审」的年度口径落地
     */
    private static final int VALID_MONTHS = 12;

    private final BizChronicRecordMapper bizChronicRecordMapper;
    private final BizChronicReviewMapper bizChronicReviewMapper;
    private final BizPrescriptionMapper bizPrescriptionMapper;
    private final RedisSequenceService redisSequenceService;
    private final DeptScopeService deptScopeService;
    private final SysMessageService sysMessageService;
    private final YbChronicRegFacadeService ybChronicRegFacadeService;
    private final FollowupTaskService followupTaskService;
    private final SystemFacadeService systemFacadeService;
    private final LongRxDiseaseService longRxDiseaseService;
    private final PlatformTransactionManager transactionManager;

    @Override
    public ChronicRecordListVO upsert(ChronicUpsertDTO dto) {
        var current = UserUtils.getCurrentUser();
        // 同患者同慢病唯一有效档案：过期档案不再允许「另建一条」顶替，只能走复审续期——
        // 建档是「首次评估」的凭据，续期是「再次评估」，两者分开留痕，才追得清谁在什么时候做的评估
        //
        // ⚠ 这道检查必须排在资质闸之前：他已经有上级医师认定过了，下级医师来点建档，
        // 该听到的是「某某已认定、有效期到哪天、你不用再建」，而不是「你没资格」——
        // 后者是答非所问，还会让人误以为认定白做了。
        List<BizChronicRecord> exist = bizChronicRecordMapper.selectList(new LambdaQueryWrapper<BizChronicRecord>()
                .eq(BizChronicRecord::getPatientId, dto.getPatientId())
                .eq(BizChronicRecord::getDiseaseCode, dto.getDiseaseCode())
                .eq(BizChronicRecord::getConfirmStatus, ChronicConfirmStatusEnum.CONFIRMED.getCode()));
        if (!exist.isEmpty()) {
            BizChronicRecord exist0 = exist.get(0);
            String who = (exist0.getDoctorName() == null ? "" : exist0.getDoctorName())
                    + (exist0.getValidFrom() == null ? "" : "（" + exist0.getValidFrom() + " 认定）");
            LocalDate today0 = LocalDate.now();
            boolean expired = exist.stream().anyMatch(r -> r.getValidTo() != null && r.getValidTo().isBefore(today0));
            if (expired) {
                throw new BusinessException("该患者「" + dto.getDiseaseName() + "」档案由" + who
                        + "，已于 " + exist0.getValidTo() + " 过期，请到「慢病档案与长处方台账」复审续期");
            }
            throw new BusinessException("该患者「" + dto.getDiseaseName() + "」已由" + who
                    + "，有效期至 " + exist0.getValidTo() + "，无需重复建档");
        }
        // 建档不设职称门槛：《长期处方管理规范（试行）》管的是「长期处方由谁开」，
        // 没有「慢病建档由谁建」这回事。建档是随访管理动作（慢病专员、公卫医师、护士都在做），
        // 卡主治会让随访档案建不起来；真正要卡资质的是首次开长处方，见 assertLongPrescriptionEligible。
        BizChronicRecord record = new BizChronicRecord();
        record.setRecordNo(redisSequenceService.generateChronicRecordNo());
        record.setPatientId(dto.getPatientId());
        record.setPatientNo(dto.getPatientNo());
        record.setPatientName(dto.getPatientName());
        record.setDiseaseCode(dto.getDiseaseCode());
        record.setDiseaseName(dto.getDiseaseName());
        record.setDoctorId(current.getEmployeeId());
        record.setDoctorName(current.getRealName());
        record.setDeptId(current.getDeptId());
        record.setDeptName(current.getDeptName());
        record.setConfirmStatus(ChronicConfirmStatusEnum.CONFIRMED.getCode());
        record.setConfirmTime(LocalDateTime.now());
        // 有效期：认定日 +12 个月。过期未复审即失去长处方资格，不再「认定一次终身有效」
        LocalDate today = LocalDate.now();
        record.setValidFrom(today);
        record.setValidTo(today.plusMonths(VALID_MONTHS));
        record.setReviewCount(0);
        record.setRemark(dto.getRemark());
        bizChronicRecordMapper.insert(record);
        // 建档即纳入慢病随访计划（30 天后）；与结诊生成同一幂等入口，已有待随访/随访中则不重复建。
        // 随访是建档后的配套义务，生成失败只 warn，不回滚已建好的档案
        try {
            followupTaskService.createChronicFollowupIfAbsent(record.getPatientId(), record.getPatientNo(),
                    record.getPatientName(), record.getDiseaseName(), record.getDeptId(), record.getDeptName(),
                    30, current.getRealName());
        } catch (Exception e) {
            log.warn("[慢病] 建档后生成慢病随访任务失败 patientId={}：{}", record.getPatientId(), e.getMessage());
        }
        return toVO(record);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(ChronicCancelDTO dto) {
        BizChronicRecord record = bizChronicRecordMapper.selectById(dto.getRecordId());
        if (record == null) {
            throw new BusinessException("慢病档案不存在");
        }
        deptScopeService.assertDeptAccessible(record.getDeptId());
        if (!Objects.equals(record.getConfirmStatus(), ChronicConfirmStatusEnum.CONFIRMED.getCode())) {
            throw new BusinessException("仅「已认定」的慢病档案可作废");
        }
        doCancel(record, dto.getReason());
    }

    @Override
    public PageResult<ChronicRecordListVO> listPage(ChronicPageQueryDTO dto) {
        List<Long> scope = deptScopeService.scopedDeptIds(null);
        LambdaQueryWrapper<BizChronicRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(scope != null, BizChronicRecord::getDeptId, scope);
        if (dto.getPatientId() != null) {
            wrapper.eq(BizChronicRecord::getPatientId, dto.getPatientId());
        }
        if (TextUtil.hasText(dto.getPatientName())) {
            wrapper.like(BizChronicRecord::getPatientName, dto.getPatientName().trim());
        }
        if (TextUtil.hasText(dto.getDiseaseKeyword())) {
            String kw = dto.getDiseaseKeyword().trim();
            wrapper.and(w -> w.like(BizChronicRecord::getDiseaseName, kw)
                    .or().like(BizChronicRecord::getDiseaseCode, kw));
        }
        if (TextUtil.hasText(dto.getRecordNo())) {
            wrapper.like(BizChronicRecord::getRecordNo, dto.getRecordNo().trim());
        }
        if (dto.getConfirmStatus() != null) {
            wrapper.eq(BizChronicRecord::getConfirmStatus, dto.getConfirmStatus());
        }
        wrapper.orderByDesc(BizChronicRecord::getId);
        Page<BizChronicRecord> page = bizChronicRecordMapper.selectPage(
                Page.of(dto.getPageNum(), dto.getPageSize()), wrapper);
        List<ChronicRecordListVO> vos = toVOList(page.getRecords());
        fillYbReg(vos);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), vos);
    }

    /**
     * 给档案行标出医保慢特病备案状态：临床认定 ≠ 医保待遇，两状态并排才看得出「谁来补哪一步」。
     * 同一患者多病种备案时，按病种编码匹配（相同或一方是另一方的细分码），匹配不到即「未备案」。
     */
    private void fillYbReg(List<ChronicRecordListVO> vos) {
        List<Long> patientIds = vos.stream()
                .map(ChronicRecordListVO::getPatientId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (patientIds.isEmpty()) {
            return;
        }
        List<YbChronicRegBriefVO> regs;
        try {
            regs = ybChronicRegFacadeService.listByPatients(patientIds);
        } catch (Exception e) {
            // 备案是旁路标注：医保模块取数失败不该让慢病页整页 500，宁可这一列空白
            log.warn("[慢病] 医保备案状态回填失败：{}", e.getMessage());
            return;
        }
        for (ChronicRecordListVO vo : vos) {
            YbChronicRegBriefVO hit = pickYbReg(regs, vo);
            if (hit == null) {
                continue;
            }
            vo.setYbRegNo(hit.getRegNo());
            vo.setYbValidEnd(hit.getValidEnd());
            vo.setYbRegStatus(ybDisplayStatus(hit));
        }
    }

    /**
     * 同一患者同一病种可能有多条备案（注销后重备）：有效优先，其次过期，再其次驳回，最后注销。
     */
    private YbChronicRegBriefVO pickYbReg(List<YbChronicRegBriefVO> regs, ChronicRecordListVO vo) {
        YbChronicRegBriefVO best = null;
        int bestRank = Integer.MAX_VALUE;
        for (YbChronicRegBriefVO reg : regs) {
            if (!Objects.equals(reg.getPatientId(), vo.getPatientId())) {
                continue;
            }
            if (!ybMatches(reg, vo)) {
                continue;
            }
            int rank = ybPriority(ybDisplayStatus(reg));
            if (rank < bestRank) {
                bestRank = rank;
                best = reg;
            }
        }
        return best;
    }

    private int ybPriority(int displayStatus) {
        if (displayStatus == YbChronicDisplayStatusEnum.VALID.getCode()) {
            return 1;
        }
        if (displayStatus == YbChronicDisplayStatusEnum.EXPIRED.getCode()) {
            return 2;
        }
        if (displayStatus == YbChronicDisplayStatusEnum.REJECTED.getCode()) {
            return 3;
        }
        return 4;
    }

    /**
     * 备案病种与档案病种是否同一疾病。
     * 医保病种走自己的编码（MZ001…），只能靠目录上的 icd_code 搭桥：单码（B18.1）或区间（I10-I15、C00-C97）。
     * 名称兜底给区间缺失的病种：目录名带限定语（「高血压病（高危及以上）」），用包含关系判定。
     */
    private boolean ybMatches(YbChronicRegBriefVO reg, ChronicRecordListVO vo) {
        String chronicCode = TextUtil.trimToEmpty(vo.getDiseaseCode()).toUpperCase(Locale.ROOT);
        if (!chronicCode.isEmpty()
                && (icdHit(reg.getIcdCode(), chronicCode) || icdHit(reg.getDiseaseCode(), chronicCode))) {
            return true;
        }
        String regName = TextUtil.trimToEmpty(reg.getDiseaseName());
        String chronicName = TextUtil.trimToEmpty(vo.getDiseaseName());
        if (regName.length() < 2 || chronicName.length() < 2) {
            return false;
        }
        return regName.contains(chronicName) || chronicName.contains(regName);
    }

    /**
     * ICD 口径命中：单码按细分码互含，区间按字母系统 + 整数序号区间（I25.1 命中 I20-I25）。
     */
    private boolean icdHit(String icdExpr, String code) {
        String expr = TextUtil.trimToEmpty(icdExpr).toUpperCase(Locale.ROOT);
        if (expr.isEmpty() || code.isEmpty()) {
            return false;
        }
        if (expr.contains("-")) {
            String[] parts = expr.split("-", 2);
            String lo = parts[0].trim();
            String hi = parts[1].trim();
            // 区间两端必须同一字母系统，否则不猜（C00-C97 不该命中 I10）
            if (lo.isEmpty() || hi.isEmpty() || lo.charAt(0) != code.charAt(0) || hi.charAt(0) != code.charAt(0)) {
                return false;
            }
            int n = icdNumber(code);
            int loN = icdNumber(lo);
            int hiN = icdNumber(hi);
            return n >= 0 && loN >= 0 && hiN >= 0 && n >= loN && n <= hiN;
        }
        return code.equals(expr) || code.startsWith(expr + ".") || expr.startsWith(code + ".");
    }

    /**
     * 取 ICD 码的整数序号（I25.1 → 25、N18 → 18）；字母后非数字返回 -1。
     */
    private int icdNumber(String icd) {
        int i = 0;
        while (i < icd.length() && !Character.isDigit(icd.charAt(i))) {
            i++;
        }
        int j = i;
        while (j < icd.length() && Character.isDigit(icd.charAt(j))) {
            j++;
        }
        return j == i ? -1 : Integer.parseInt(icd.substring(i, j));
    }

    /**
     * 备案展示态：库里只有 1-3，4-已过期按 valid_end 与今天现算。
     */
    private int ybDisplayStatus(YbChronicRegBriefVO reg) {
        Integer status = reg.getRegStatus();
        if (Objects.equals(status, YbChronicRegStatusEnum.VALID.getCode()) && reg.getValidEnd() != null
                && reg.getValidEnd().isBefore(LocalDate.now())) {
            return YbChronicDisplayStatusEnum.EXPIRED.getCode();
        }
        return status == null ? YbChronicDisplayStatusEnum.CANCELLED.getCode() : status;
    }

    @Override
    public ChronicStatVO statistics() {
        ChronicStatVO vo = bizChronicRecordMapper.archiveStat();
        if (vo == null) {
            vo = new ChronicStatVO();
        }
        ChronicStatVO rx = bizPrescriptionMapper.longRxStat();
        int rxTotal = rx == null || rx.getRxTotal90d() == null ? 0 : rx.getRxTotal90d();
        int longRx = rx == null || rx.getLongRx90d() == null ? 0 : rx.getLongRx90d();
        vo.setRxTotal90d(rxTotal);
        vo.setLongRx90d(longRx);
        vo.setLongRxOver30d(rx == null || rx.getLongRxOver30d() == null ? 0 : rx.getLongRxOver30d());
        // 占比只在有分母时给，0 分母给 0.0 而不是 null：前端不必再判空一次
        vo.setLongRxRatio90d(rxTotal == 0 ? 0.0 : Math.round(longRx * 1000.0 / rxTotal) / 10.0);
        List<ChronicStatDiseaseVO> top = bizPrescriptionMapper.topLongRxDiseases();
        vo.setTopDiseases(top == null ? List.of() : top);
        return vo;
    }

    @Override
    public List<ChronicRecordListVO> activeList(Long patientId) {
        // 有效档案 = 已认定 + 未作废 + 未过有效期（valid_to 为空的历史档案视为不限期）
        return toVOList(bizChronicRecordMapper.selectList(new LambdaQueryWrapper<BizChronicRecord>()
                .eq(BizChronicRecord::getPatientId, patientId)
                .eq(BizChronicRecord::getConfirmStatus, 1)
                .and(w -> w.isNull(BizChronicRecord::getValidTo)
                        .or().ge(BizChronicRecord::getValidTo, LocalDate.now()))
                .orderByDesc(BizChronicRecord::getId)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ChronicRecordListVO review(ChronicReviewDTO dto) {
        BizChronicRecord record = bizChronicRecordMapper.selectById(dto.getRecordId());
        if (record == null) {
            throw new BusinessException("慢病档案不存在");
        }
        deptScopeService.assertDeptAccessible(record.getDeptId());
        if (!Objects.equals(record.getConfirmStatus(), ChronicConfirmStatusEnum.CONFIRMED.getCode())) {
            throw new BusinessException("仅「已认定」的慢病档案可复审");
        }
        assertReviewSubject(record);
        ChronicReviewConclusionEnum conclusion = ChronicReviewConclusionEnum.fromCode(dto.getConclusion());
        if (conclusion == null) {
            throw new BusinessException("复审结论取值不合法");
        }
        // 复审 = 一次评估 + 一个结论。结论要联动档案状态（停长处方/作废），就必须和有效期写在同一事务里，
        // 否则会出现「明细已落、结论没执行」的半截状态，只能人工去补
        LocalDate today = LocalDate.now();
        LocalDate validBefore = record.getValidTo();
        LocalDate validAfter = null;
        if (conclusion == ChronicReviewConclusionEnum.RENEW) {
            validAfter = dto.getValidTo() != null ? dto.getValidTo() : today.plusMonths(VALID_MONTHS);
            if (!validAfter.isAfter(today)) {
                throw new BusinessException("复审后有效期必须晚于今天");
            }
            record.setValidTo(validAfter);
        }
        record.setLastReviewTime(LocalDateTime.now());
        record.setReviewCount(record.getReviewCount() == null ? 1 : record.getReviewCount() + 1);
        bizChronicRecordMapper.updateById(record);

        saveReviewDetail(record, dto, conclusion, validBefore, validAfter);

        switch (conclusion) {
            case RENEW -> {
                // 到期提醒待办随复审闭环；联动失败不回滚复审（提醒是催办手段，不是业务单据）
                runInNewTx("复审后关闭到期待办", () ->
                        sysMessageService.closeTodoByBiz(BizTypeEnum.CHRONIC_REVIEW.getType(), record.getId(), 1));
                // 复审 = 新一轮年度评估，重新纳入慢病随访计划（已有待随访/随访中则被幂等闸拦下，不重复建）
                runInNewTx("复审后生成慢病随访任务", () -> {
                    var cur = UserUtils.getCurrentUser();
                    followupTaskService.createChronicFollowupIfAbsent(record.getPatientId(), record.getPatientNo(),
                            record.getPatientName(), record.getDiseaseName(), record.getDeptId(), record.getDeptName(),
                            30, cur == null ? null : cur.getRealName());
                });
            }
            case STOP_LONG_RX -> doTerminateLongRx(record, reviewReason(dto, "复审结论：终止长处方"));
            case CANCEL_RECORD -> doCancel(record, reviewReason(dto, "复审结论：作废档案"));
        }
        return toVO(record);
    }

    @Override
    public List<ChronicReviewVO> listReviews(Long recordId) {
        if (recordId == null) {
            return List.of();
        }
        BizChronicRecord record = bizChronicRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException("慢病档案不存在");
        }
        deptScopeService.assertDeptAccessible(record.getDeptId());
        List<BizChronicReview> rows = bizChronicReviewMapper.selectList(new LambdaQueryWrapper<BizChronicReview>()
                .eq(BizChronicReview::getRecordId, recordId)
                .orderByDesc(BizChronicReview::getReviewTime)
                .orderByDesc(BizChronicReview::getId));
        return rows.stream().map(this::toReviewVO).toList();
    }

    @Override
    public ChronicRecordListVO terminateLongRx(ChronicTerminateDTO dto) {
        BizChronicRecord record = bizChronicRecordMapper.selectById(dto.getRecordId());
        if (record == null) {
            throw new BusinessException("慢病档案不存在");
        }
        deptScopeService.assertDeptAccessible(record.getDeptId());
        if (!Objects.equals(record.getConfirmStatus(), ChronicConfirmStatusEnum.CONFIRMED.getCode())) {
            throw new BusinessException("仅「已认定」的慢病档案可终止长处方");
        }
        return doTerminateLongRx(record, dto.getReason());
    }

    /**
     * 终止长处方（内部）：复审结论=终止也走这里，档案与资质校验只在入口做一次。
     */
    private ChronicRecordListVO doTerminateLongRx(BizChronicRecord record, String reason) {
        if (Objects.equals(YesOrNoEnum.YES.getCode(), record.getLongRxStopFlag())) {
            throw new BusinessException("该档案的长处方已于 " + record.getLongRxStopTime() + " 终止，无需重复终止");
        }
        var current = UserUtils.getCurrentUser();
        // 终止是「停长处方资格」，不是作废档案：随访、复审、到期提醒照旧，只是这张档案下次开方按首次管理
        record.setLongRxStopFlag(YesOrNoEnum.YES.getCode());
        record.setLongRxStopTime(LocalDateTime.now());
        record.setLongRxStopReason(TextUtil.cut(reason, 500));
        record.setLongRxStopBy(current == null ? null : current.getRealName());
        record.setLongRxStopById(current == null ? null : current.getEmployeeId());
        bizChronicRecordMapper.updateById(record);
        log.info("[慢病] 终止长处方 recordNo={} patient={} disease={} by={} reason={}",
                record.getRecordNo(), record.getPatientName(), record.getDiseaseName(),
                record.getLongRxStopBy(), record.getLongRxStopReason());
        return toVO(record);
    }

    /**
     * 作废档案（内部）：单向 1→2，同时收口两个下游 —— 到期复审待办与在跑的慢病随访任务，
     * 否则系统会追着患者复审一条已经不存在的档案。
     */
    private void doCancel(BizChronicRecord record, String reason) {
        var current = UserUtils.getCurrentUser();
        record.setConfirmStatus(ChronicConfirmStatusEnum.CANCELLED.getCode());
        record.setConfirmTime(LocalDateTime.now());
        record.setCancelReason(TextUtil.cut(reason, 500));
        record.setCancelBy(current == null ? null : current.getRealName());
        record.setCancelById(current == null ? null : current.getEmployeeId());
        record.setCancelTime(LocalDateTime.now());
        bizChronicRecordMapper.updateById(record);
        runInNewTx("作废后关闭到期待办", () ->
                sysMessageService.closeTodoByBiz(BizTypeEnum.CHRONIC_REVIEW.getType(), record.getId(), 1));
        runInNewTx("作废后关闭慢病随访", () -> closeChronicFollowup(record, "慢病档案已作废"));
        log.info("[慢病] 作废档案 recordNo={} patient={} disease={} by={} reason={}",
                record.getRecordNo(), record.getPatientName(), record.getDiseaseName(),
                record.getCancelBy(), record.getCancelReason());
    }

    /**
     * 关掉该患者该病种在跑的慢病随访任务（待随访/随访中）。随访表没有档案ID，按患者 + 病种名对齐。
     */
    private void closeChronicFollowup(BizChronicRecord record, String reason) {
        try {
            List<BizFollowupTask> tasks = followupTaskService.lambdaQuery()
                    .eq(BizFollowupTask::getPatientId, record.getPatientId())
                    .eq(BizFollowupTask::getDiagnosis, record.getDiseaseName())
                    .in(BizFollowupTask::getFollowupStatus,
                            FollowupTaskStatusEnum.PENDING.getCode(), FollowupTaskStatusEnum.DOING.getCode())
                    .list();
            for (BizFollowupTask task : tasks) {
                followupTaskService.cancelFollowup(task.getId(), reason);
            }
        } catch (Exception e) {
            log.warn("[慢病] 关闭慢病随访任务失败 patientId={} disease={}：{}",
                    record.getPatientId(), record.getDiseaseName(), e.getMessage());
        }
    }

    /**
     * 跑「收口」联动（关待办、建/关随访），放进独立新事务，失败只记日志。
     *
     * <p>不能用 try/catch 直接吞：被调的 service 方法本身带事务，一旦在里面抛业务异常，
     * 事务已被标记 rollback-only，外层再提交就炸 UnexpectedRollbackException，
     * 现象是「档案明明作废成功却报系统内部错误」。REQUIRES_NEW 让失败只回滚自己那一小段，
     * 已经落库的档案状态不受影响。
     */
    private void runInNewTx(String label, Runnable action) {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        try {
            template.executeWithoutResult(status -> action.run());
        } catch (Exception e) {
            log.warn("[慢病] {}失败：{}", label, e.getMessage());
        }
    }

    /**
     * 复审资质：认定科室本人复审始终放行；跨科室代审要求该病种属于本科室诊疗科目。
     *
     * <p>刻意不卡职称 —— 复审是管理动作，卡职称只会把档案卡过期、患者断药；
     * 开方时的职称门槛在 assertLongPrescriptionEligible 里按首次/再次分别判。
     */
    private void assertReviewSubject(BizChronicRecord record) {
        var current = UserUtils.getCurrentUser();
        if (current == null) {
            return;
        }
        if (Objects.equals(current.getDeptId(), record.getDeptId())) {
            return;
        }
        DeptBriefVO dept = current.getDeptId() == null
                ? null : systemFacadeService.findDepartment(current.getDeptId());
        String subject = dept == null ? "" : dept.getSubjectCode();
        if (!ChronicEnrollScope.subjectAllows(record.getDiseaseCode(), subject)) {
            String deptName = dept == null ? "未维护科室" : TextUtil.trimToEmpty(dept.getDeptName());
            throw new BusinessException("「" + record.getDiseaseName() + "」不属于本科室（" + deptName
                    + "）诊疗科目，需由认定科室或疾病相关专业复审");
        }
    }

    /**
     * 落一条复审明细：评估四项 + 复审前后有效期 + 结论。档案上的 review_count 只回答「审过几次」，
     * 检查要看的是「这一次凭什么」。
     */
    private void saveReviewDetail(BizChronicRecord record, ChronicReviewDTO dto,
                                  ChronicReviewConclusionEnum conclusion,
                                  LocalDate validBefore, LocalDate validAfter) {
        var current = UserUtils.getCurrentUser();
        BizChronicReview detail = new BizChronicReview();
        detail.setRecordId(record.getId());
        detail.setRecordNo(record.getRecordNo());
        detail.setPatientId(record.getPatientId());
        detail.setPatientName(record.getPatientName());
        detail.setDiseaseCode(record.getDiseaseCode());
        detail.setDiseaseName(record.getDiseaseName());
        detail.setReviewTime(LocalDateTime.now());
        // review_by 列 NOT NULL：非登录上下文（内部调用）兜「系统」，不塞 null 让整条 insert 失败
        String operator = current == null ? "" : TextUtil.trimToEmpty(current.getRealName());
        detail.setReviewBy(operator.isEmpty() ? "系统" : operator);
        detail.setReviewById(current == null ? null : current.getEmployeeId());
        detail.setReviewDeptId(current == null ? null : current.getDeptId());
        detail.setReviewDeptName(current == null ? null : current.getDeptName());
        detail.setValidBefore(validBefore);
        detail.setValidAfter(validAfter);
        detail.setCompliance(dto.getCompliance());
        detail.setControlStatus(dto.getControlStatus());
        detail.setAdverseFlag(dto.getAdverseFlag());
        detail.setPlanAdjusted(dto.getPlanAdjusted());
        detail.setConclusion(conclusion.getCode());
        detail.setRemark(TextUtil.cut(dto.getRemark(), 500));
        bizChronicReviewMapper.insert(detail);
    }

    /**
     * 结论为终止/作废时，复审意见即原因；没写意见时用默认文案兜底，保证留痕不为空。
     */
    private String reviewReason(ChronicReviewDTO dto, String defaultReason) {
        return TextUtil.hasText(dto.getRemark()) ? dto.getRemark().trim() : defaultReason;
    }

    private ChronicReviewVO toReviewVO(BizChronicReview row) {
        ChronicReviewVO vo = new ChronicReviewVO();
        vo.setId(row.getId());
        vo.setRecordNo(row.getRecordNo());
        vo.setPatientName(row.getPatientName());
        vo.setDiseaseName(row.getDiseaseName());
        vo.setReviewTime(row.getReviewTime());
        vo.setReviewBy(row.getReviewBy());
        vo.setReviewDeptName(row.getReviewDeptName());
        vo.setValidBefore(row.getValidBefore());
        vo.setValidAfter(row.getValidAfter());
        vo.setCompliance(row.getCompliance());
        vo.setComplianceLabel(ChronicComplianceEnum.getLabel(row.getCompliance()));
        vo.setControlStatus(row.getControlStatus());
        vo.setControlStatusLabel(ChronicControlStatusEnum.getLabel(row.getControlStatus()));
        vo.setAdverseFlag(row.getAdverseFlag());
        vo.setAdverseLabel(row.getAdverseFlag() == null ? StringUtils.EMPTY
                : YesOrNoEnum.getLabel(row.getAdverseFlag(), "有"));
        vo.setPlanAdjusted(row.getPlanAdjusted());
        vo.setPlanAdjustedLabel(row.getPlanAdjusted() == null ? StringUtils.EMPTY
                : YesOrNoEnum.getLabel(row.getPlanAdjusted(), "已调整"));
        vo.setConclusion(row.getConclusion());
        vo.setConclusionLabel(ChronicReviewConclusionEnum.getLabel(row.getConclusion()));
        vo.setRemark(row.getRemark());
        return vo;
    }

    @Override
    public void clearLongRxStop(Long patientId, String diseaseCode) {
        if (patientId == null || !TextUtil.hasText(diseaseCode)) {
            return;
        }
        // 终止后再开出长处方 = 规范说的「再次使用」，资格恢复，下次续开不再按首次卡职称。
        // 终止时间/原因/操作人保留不删：那是「曾经停过」的留痕，事后要能追。
        List<BizChronicRecord> rows = bizChronicRecordMapper.selectList(new LambdaQueryWrapper<BizChronicRecord>()
                .eq(BizChronicRecord::getPatientId, patientId)
                .eq(BizChronicRecord::getDiseaseCode, diseaseCode)
                .eq(BizChronicRecord::getLongRxStopFlag, YesOrNoEnum.YES.getCode()));
        for (BizChronicRecord row : rows) {
            row.setLongRxStopFlag(YesOrNoEnum.NO.getCode());
            bizChronicRecordMapper.updateById(row);
            log.info("[慢病] 终止后再次开出长处方，资格恢复 recordNo={} patient={} disease={}",
                    row.getRecordNo(), row.getPatientName(), row.getDiseaseName());
        }
    }

    @Override
    public ChronicEnrollQualificationVO enrollQualification() {
        var current = UserUtils.getCurrentUser();
        EmployeeBriefVO emp = current.getEmployeeId() == null
                ? null : systemFacadeService.findEmployee(current.getEmployeeId());
        String titleCode = emp == null ? "" : TextUtil.trimToEmpty(emp.getTitle());
        DeptBriefVO dept = current.getDeptId() == null
                ? null : systemFacadeService.findDepartment(current.getDeptId());
        String subject = dept == null ? "" : ChronicEnrollScope.normSubject(dept.getSubjectCode());

        ChronicEnrollQualificationVO vo = new ChronicEnrollQualificationVO();
        vo.setTitleCode(titleCode);
        vo.setTitleLabel(titleLabelOf(titleCode));
        vo.setSubjectCode(subject);
        vo.setDeptName(current.getDeptName());
        vo.setRegularDiseaseCodes(ChronicEnrollScope.diseasesOfSubject(subject));
        boolean qualified = ChronicEnrollScope.titleAllows(titleCode);
        vo.setQualified(qualified);
        if (!qualified) {
            vo.setReason("首次开具长期处方须由与疾病相关专业、中级以上职称医师完成，当前职称「"
                    + (TextUtil.hasText(vo.getTitleLabel()) ? vo.getTitleLabel() : "未维护")
                    + "」；该患者已有过长处方的，可由本科室医师续开");
        }
        return vo;
    }

    /**
     * 首次开具长期处方的资质闸（业务规则，非入参校验）。
     *
     * <p>《长期处方管理规范（试行）》政策解读：「原则上，首次长期处方应由二级以上医疗机构具有与疾病相关专业的
     * 中级以上专业技术职务任职资格的医师开具……再次开具长期处方时，应由二级以上医疗机构疾病相关专业医师，
     * 或基层医疗卫生机构医师开具。」——门槛只在「首次」，再次不卡职称。
     */
    private void assertFirstLongRxQualified(boolean restartAfterStop) {
        ChronicEnrollQualificationVO q = enrollQualification();
        if (!Boolean.TRUE.equals(q.getQualified())) {
            // 停用后再用的场景要把「为什么这次又按首次卡」说清楚，否则医师会以为系统记错了他的职称
            String prefix = restartAfterStop ? "该患者该病种的长处方上次已终止，再次开具按首次管理：" : "";
            throw new BusinessException(prefix + q.getReason());
        }
    }

    /**
     * 职称码 → 文案（字典 sys_hospital_title）。取不到返回空串，与枚举 getLabel 同口径。
     */
    private String titleLabelOf(String titleCode) {
        if (!TextUtil.hasText(titleCode)) {
            return "";
        }
        return systemFacadeService.listDictItems(DictTypeConst.HOSPITAL_TITLE).stream()
                .filter(d -> titleCode.equals(d.getDictValue()))
                .map(DictItemVO::getDictLabel)
                .findFirst()
                .orElse("");
    }

    @Override
    public int notifyExpiringArchives(int daysAhead) {
        LocalDate today = LocalDate.now();
        List<BizChronicRecord> rows = bizChronicRecordMapper.selectList(new LambdaQueryWrapper<BizChronicRecord>()
                .eq(BizChronicRecord::getConfirmStatus, ChronicConfirmStatusEnum.CONFIRMED.getCode())
                .isNotNull(BizChronicRecord::getValidTo)
                .ge(BizChronicRecord::getValidTo, today)
                .le(BizChronicRecord::getValidTo, today.plusDays(daysAhead)));
        int sent = 0;
        for (BizChronicRecord row : rows) {
            if (row.getDoctorId() == null || row.getDoctorId() == 0L) {
                continue;
            }
            try {
                // 同一档案同一医生 7 天内只催一次：到期是「续期或作废」的动作，不是每天一条的噪音
                if (sysMessageService.sentWithinHours(BizTypeEnum.CHRONIC_REVIEW.getType(), row.getId(),
                        row.getDoctorId(), "warning", 24 * 7)) {
                    continue;
                }
                String content = String.format(
                        "患者「%s」的慢病档案「%s」将于 %s 到期，请复审续期；逾期未复审将失去长处方开方资格。",
                        row.getPatientName(), row.getDiseaseName(), row.getValidTo());
                boolean ok = sysMessageService.sendSystemMessage(row.getDoctorId(), row.getDoctorName(),
                        "慢病档案到期复审", content, BizTypeEnum.CHRONIC_REVIEW.getType(), row.getId(), "warning",
                        JSONUtil.toJsonStr(Map.of(
                                "patientName", row.getPatientName(),
                                "diseaseName", row.getDiseaseName(),
                                "validTo", String.valueOf(row.getValidTo()),
                                // 档案编号进 payload，待办深链才能把台账定位到这一行；不带就落到一张全院列表
                                "chronicRecordNo", row.getRecordNo())), 0);
                if (ok) {
                    sent++;
                }
            } catch (Exception e) {
                log.warn("[慢病] 到期提醒发送失败 recordNo={}：{}", row.getRecordNo(), e.getMessage());
            }
        }
        return sent;
    }

    @Override
    public ChronicRecordListVO assertLongPrescriptionEligible(Long patientId, String diagnosisCode,
                                                             String diagnosisName, String diagnosisText) {
        if (patientId == null) {
            throw new BusinessException("患者信息不完整，不能开慢病长处方");
        }
        List<ChronicRecordListVO> actives = activeList(patientId);
        if (actives.isEmpty()) {
            // 「没建档」和「建档过期」是两种处置：前者去认定，后者去复审，文案不能合并
            Long expired = bizChronicRecordMapper.selectCount(new LambdaQueryWrapper<BizChronicRecord>()
                    .eq(BizChronicRecord::getPatientId, patientId)
                    .eq(BizChronicRecord::getConfirmStatus, ChronicConfirmStatusEnum.CONFIRMED.getCode())
                    .isNotNull(BizChronicRecord::getValidTo)
                    .lt(BizChronicRecord::getValidTo, LocalDate.now()));
            if (expired != null && expired > 0) {
                throw new BusinessException("该患者的慢病档案已过有效期，长处方资格自动失效；请到「慢病档案与长处方台账」复审续期");
            }
            throw new BusinessException("该患者无已认定的慢病档案，不能开慢病长处方；请先在「慢病档案与长处方台账」完成认定");
        }
        String code = TextUtil.trimToEmpty(diagnosisCode).toUpperCase(Locale.ROOT);
        String name = TextUtil.trimToEmpty(diagnosisName);
        String text = TextUtil.trimToEmpty(diagnosisText);
        // 诊断是病种匹配的唯一入口：没诊断就无从判断「按哪个病种开」，不能默认放行
        if (code.isEmpty() && name.isEmpty() && text.isEmpty()) {
            throw new BusinessException("开慢病长处方必须先填写诊断，且诊断需对应已认定的慢病病种");
        }
        String nameAndText = name + " " + text;
        // ① 政策范围先于患者资格：诊断本身必须落在省目录（湘卫医发〔2024〕1 号附件 98 种）内。
        //    这一层与「患者有没有建档」无关——没在目录里的病种，建了档也不能开。
        SysLongRxDisease diagCat = longRxDiseaseService.matchDiagnosis(code, nameAndText);
        if (diagCat == null) {
            throw new BusinessException("本次诊断「" + (name.isEmpty() ? text : name)
                    + "」不在我省长期处方适用病种目录（98 种）内，不能开长期处方");
        }
        if (!Objects.equals(EnableStatusEnum.ENABLED.getCode(), diagCat.getEnabled())) {
            throw new BusinessException("病种「" + diagCat.getDiseaseName() + "」已停用长期处方，不能再开");
        }
        for (ChronicRecordListVO record : actives) {
            if (matchesDisease(record, code, nameAndText) || sameCatalogDisease(diagCat, record)) {
                // ② 档案病种也要在目录内且未停用：目录按省份版本整体替换后，历史档案可能落在已删病种上
                SysLongRxDisease recordCat = longRxDiseaseService.matchRecord(
                        record.getDiseaseCode(), record.getDiseaseName());
                if (recordCat == null) {
                    throw new BusinessException("该患者认定的病种「" + record.getDiseaseName()
                            + "」不在我省长期处方适用病种目录（98 种）内，不能开长期处方");
                }
                if (!Objects.equals(EnableStatusEnum.ENABLED.getCode(), recordCat.getEnabled())) {
                    throw new BusinessException("该患者认定的病种「" + recordCat.getDiseaseName()
                            + "」已停用长期处方，不能再开");
                }
                // 首张 vs 续开：《长期处方管理规范（试行）》只对「首次」要求与疾病相关专业的中级以上职称，
                // 再次开具由疾病相关专业医师即可。判据取「该患者该病种是否已有未作废的长处方」，
                // 不另立一张「是否首次」的标记——处方本身就是证据，标记只会跟处方脱节。
                long opened = bizPrescriptionMapper.selectCount(new LambdaQueryWrapper<BizPrescription>()
                        .eq(BizPrescription::getPatientId, patientId)
                        .eq(BizPrescription::getIsLongPrescription, YesOrNoEnum.YES.getCode())
                        .eq(BizPrescription::getLongPrescriptionDiseaseCode, record.getDiseaseCode())
                        .ne(BizPrescription::getPrescriptionStatus, PrescriptionStatusEnum.CANCELLED.getCode()));
                // ③ 湖南细则第二十二条：不符合条件的终止使用长期处方，停用后再次使用按首次管理。
                //    终止标志在再次开出长处方时由 clearLongRxStop 置回 0，与「续开不卡职称」不冲突。
                boolean restartAfterStop = Objects.equals(YesOrNoEnum.YES.getCode(), record.getLongRxStopFlag());
                if (opened == 0 || restartAfterStop) {
                    assertFirstLongRxQualified(restartAfterStop);
                }
                return record;
            }
        }
        String recognized = actives.stream()
                .map(r -> TextUtil.trimToEmpty(r.getDiseaseName())
                        + (TextUtil.hasText(r.getDiseaseCode()) ? "（" + r.getDiseaseCode() + "）" : ""))
                .collect(Collectors.joining("、"));
        throw new BusinessException("本次诊断「" + (name.isEmpty() ? text : name)
                + "」不属于该患者已认定的慢病病种（已认定：" + recognized + "），不能开长处方");
    }

    /**
     * 诊断与认定病种是否同一疾病。
     * 编码优先：ICD-10 主码相同或一方是另一方的细分码（I10 与 I10.1 同一病种）。
     * 名称兜底：诊断常写成「高血压2级」「2型糖尿病」，与档案病种名做子串互含判定（阈长 2 字）。
     */
    private boolean matchesDisease(ChronicRecordListVO record, String diagnosisCode, String diagnosisText) {
        String recordCode = TextUtil.trimToEmpty(record.getDiseaseCode()).toUpperCase(Locale.ROOT);
        if (!diagnosisCode.isEmpty() && !recordCode.isEmpty()
                && (diagnosisCode.equals(recordCode)
                || diagnosisCode.startsWith(recordCode + ".")
                || recordCode.startsWith(diagnosisCode + "."))) {
            return true;
        }
        String recordName = TextUtil.trimToEmpty(record.getDiseaseName());
        if (recordName.length() < 2 || diagnosisText.isEmpty()) {
            return false;
        }
        for (String token : diagnosisText.split("[\\s,，、;；/]+")) {
            String name = token.trim();
            if (name.length() >= 2 && (name.contains(recordName) || recordName.contains(name))) {
                return true;
            }
        }
        return false;
    }

    /**
     * 本次诊断与档案病种是否同一条省目录病种。
     *
     * <p>补的是 code 对不上的场景：档案存的是目录主码（如 I20），诊断写 I24.9，
     * 主码比较不过，但两者落在同一条目录（I20-I25 冠心病）里，就是同一病种。
     */
    private boolean sameCatalogDisease(SysLongRxDisease diagCat, ChronicRecordListVO record) {
        if (diagCat == null) {
            return false;
        }
        SysLongRxDisease recordCat = longRxDiseaseService.matchRecord(record.getDiseaseCode(), record.getDiseaseName());
        return recordCat != null && Objects.equals(recordCat.getSeqNo(), diagCat.getSeqNo());
    }

    @Override
    public List<ChronicRecordListVO> listByPatient(Long patientId) {
        // 收口：拿不到 patientId 就返回空，绝不退化成「不过滤=查全院」
        if (patientId == null) {
            return List.of();
        }
        List<BizChronicRecord> rows = bizChronicRecordMapper.selectList(new LambdaQueryWrapper<BizChronicRecord>()
                .eq(BizChronicRecord::getPatientId, patientId)
                .orderByDesc(BizChronicRecord::getId));
        return toVOList(rows);
    }

    private List<ChronicRecordListVO> toVOList(List<BizChronicRecord> rows) {
        List<ChronicRecordListVO> vos = new ArrayList<>(rows.size());
        for (BizChronicRecord row : rows) {
            vos.add(toVO(row));
        }
        return vos;
    }

    private ChronicRecordListVO toVO(BizChronicRecord row) {
        ChronicRecordListVO vo = new ChronicRecordListVO();
        BeanUtils.copyProperties(row, vo);
        return vo;
    }

    @Override
    public ChronicMyRecordsVO myRecords() {
        Long patientId = UserUtils.getCurrentUser().getPatientId();
        List<ChronicRecordListVO> records = listByPatient(patientId);
        ChronicMyRecordsVO vo = new ChronicMyRecordsVO();
        // 档案列表给全量（含已过期，患者要看到自己的历史），但资格必须与医生站同一口径：
        // 走 activeList（已认定 + 未作废 + 未过有效期），否则过期档案会让小程序继续喊「你有长处方资格」
        vo.setRecords(records);
        vo.setLongRxEligible(patientId != null && !activeList(patientId).isEmpty());
        return vo;
    }
}
