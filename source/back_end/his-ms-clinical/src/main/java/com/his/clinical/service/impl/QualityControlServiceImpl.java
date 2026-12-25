package com.his.clinical.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.clinical.dto.QcCandidatePageQueryDTO;
import com.his.clinical.dto.QcExecuteDTO;
import com.his.clinical.dto.QcOverdueDraftPageQueryDTO;
import com.his.clinical.dto.QcPageQueryDTO;
import com.his.clinical.dto.QcSystemExecuteDTO;
import com.his.clinical.entity.BizMedicalRecord;
import com.his.clinical.entity.BizQualityControl;
import com.his.clinical.mapper.BizMedicalRecordMapper;
import com.his.clinical.mapper.BizQualityControlMapper;
import com.his.clinical.service.QcStoreService;
import com.his.clinical.service.QualityControlService;
import com.his.clinical.support.QcOperator;
import com.his.clinical.support.QcRuleEngine;
import com.his.clinical.support.QcSnapshot;
import com.his.clinical.vo.*;
import com.his.common.base.PageResult;
import com.his.common.constant.DictTypeConst;
import com.his.common.constant.SystemConfigKeyConst;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.*;
import com.his.common.exception.BusinessException;
import com.his.common.support.EmpTitleCode;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.spi.service.DeptScopeService;
import com.his.spi.service.DictCacheService;
import com.his.spi.service.InpatientFacadeService;
import com.his.spi.service.SysMessageService;
import com.his.spi.service.SystemFacadeService;
import com.his.spi.vo.EmployeeBriefVO;
import com.his.spi.vo.EmployeePostBriefVO;
import com.his.spi.vo.InpatientRecordBriefVO;
import com.his.spi.vo.RoleBriefVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * 病案质控服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QualityControlServiceImpl extends ServiceImpl<BizQualityControlMapper, BizQualityControl> implements QualityControlService {
    /**
     * 单号冲突重试次数
     */
    private static final int MAX_NO_RETRY = 3;
    /**
     * 批量质控单次上限，防止前端误传全表 ID
     */
    private static final int MAX_BATCH_SIZE = 200;
    /**
     * 补扫回看窗口（天）：只捞这几天内结诊的病历，避免每次全表反查
     */
    private static final int RESCAN_WINDOW_DAYS = 3;
    /**
     * 补扫的操作人（定时任务豁免，见 AGENTS §12）：没有登录态，落带任务名的系统身份，
     * 让人一眼看出这张单不是人点的、是哪个任务跑的。
     */
    private static final String SYSTEM_RESCAN_OPERATOR = "system:qcAutoRescan";
    private static final Long SYSTEM_RESCAN_EMPLOYEE_ID = 0L;
    /**
     * 系统操作人前缀：{@code qc_by} 里以它开头的都是无登录态的自动链路（定时补扫等），
     * 库里留的是「谁跑的」这种可排查的原始标识，展示时才翻成人话。
     */
    private static final String SYSTEM_OPERATOR_PREFIX = "system:";
    private static final String SYSTEM_OPERATOR_LABEL = "系统自动";
    /**
     * 系统管理员角色编码：应急处置被授予业务权限码，但不是业务处置岗，
     * 按权限码圈质控/医务接收人时按此编码排除，不把业务待办发给超管（与无签结诊催办同一口径）。
     */
    private static final String SYSTEM_ADMIN_ROLE_CODE = "10012";
    /**
     * 质控/医务岗权限码：持病案质控工作台权限的角色接收长期未闭环的门诊病历催办。
     */
    private static final String QC_HOLDER_PERMISSION = "qc:recordQc:list";
    /**
     * 科主任角色编码：L3 院级质控跟进必须把它排除（见 {@link #resolveQcHolders()}）。
     */
    private static final String DEPT_LEADER_ROLE_CODE = "10037";
    /**
     * 缺省：超期 N 天升级科室上级/科室医生；配置覆盖（天）。
     */
    private static final int DEFAULT_LEADER_ESCALATE_DAYS = 3;
    /**
     * 缺省：超期 N 天升级质控/医务岗；配置覆盖（天）。
     */
    private static final int DEFAULT_QC_ESCALATE_DAYS = 7;

    private final BizMedicalRecordMapper bizMedicalRecordMapper;

    private final InpatientFacadeService patientFacadeService;

    private final QcRuleEngine qcRuleEngine;

    private final QcStoreService qcStoreService;

    private final SysMessageService sysMessageService;

    private final DictCacheService dictCacheService;

    private final DeptScopeService deptScopeService;

    private final SystemFacadeService systemFacadeService;

    /**
     * 质控类型归一。
     *
     * <p>明确拒绝 4：AI 内涵质控有自己的接口与自己的落库路径，
     * 从形式质控的入口传 4 进来只会产生一张"规则跑不了、AI 又没跑"的空单。
     * 宁可报错，也不接受一个语义不明的参数。
     */
    private static Integer normalizeQcType(Integer qcType) {
        if (qcType == null || qcType == 0) {
            return 0;
        }
        if (QcDimensionEnum.fromCode(qcType) == null) {
            throw new BusinessException("不支持的质控类型：" + qcType
                    + "（可选 0-综合 1-完整性 2-规范性 3-逻辑性；AI 内涵质控请调用 /ai/emrQc 接口）");
        }
        return qcType;
    }

    /**
     * 病历质量等级：有否决项必为丙级，否则按分数线（甲≥90 乙75~89 丙&lt;75）。
     * score 为空（旧版质控）返回 null —— 不猜等级。
     */
    private static String grade(Integer score, Integer severityMax) {
        if (score == null) {
            return null;
        }
        if (severityMax != null && severityMax >= QcSeverityEnum.FATAL.getCode()) {
            return "丙";
        }
        if (score >= 90) {
            return "甲";
        }
        return score >= 75 ? "乙" : "丙";
    }

    private static long nvl(Long value) {
        return value == null ? 0L : value;
    }

    /**
     * 比率：分母为 0 时返回 null —— 没有数据不等于 0 分，页面必须区分「无数据」与「全不合格」。
     */
    private static BigDecimal rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return null;
        }
        return BigDecimal.valueOf(numerator).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 1, RoundingMode.HALF_UP);
    }

    /**
     * 质控单/问题明细本身无科室列：按 record_source + record_id 反查病历归属科室后校验
     */
    private void assertRecordDeptAccessible(String recordSource, Long recordId) {
        QcRecordSourceEnum source = QcRecordSourceEnum.fromCode(recordSource);
        if (source == QcRecordSourceEnum.OUTPATIENT) {
            BizMedicalRecord record = bizMedicalRecordMapper.selectById(recordId);
            deptScopeService.assertDeptAccessible(record == null ? null : record.getDeptId());
            return;
        }
        // 病案首页质控单是「整份文书缺失」这类病案级缺陷（出院记录一份都没建），
        // 主体是病案首页、不属任何科室文书；病案质控本身就是全院口径，这里不做科室归属校验。
        if (source == QcRecordSourceEnum.INPAT_SUMMARY) {
            return;
        }
        InpatientRecordBriefVO record = patientFacadeService.getInpatientRecord(recordId);
        deptScopeService.assertDeptAccessible(record == null ? null : record.getDeptId());
    }

    @Override
    public PageResult<BizQualityControlVO> selectQcPage(QcPageQueryDTO query) {
        List<Long> scope = deptScopeService.scopedDeptIds(null);
        // 两段式：先只取当前页主键（q 表单表排序，几十毫秒），再按主键回表取病历号/患者姓名等展示列。
        // 一条 SQL 直接 join 两张病历表再分页，会把连接放在 ORDER BY 之前，等于 9 千张单逐行回表两遍，
        // 实测 1.6~2.0s。总数单独走 countQcPage（与第一段共用同一套 WHERE，条件不会漂）。
        Page<Long> idPage = new Page<>(query.getPageNum(), query.getPageSize());
        idPage.setSearchCount(false);
        IPage<Long> idResult = baseMapper.selectQcIdPage(idPage, query, scope);
        long total = baseMapper.countQcPage(query, scope);
        idResult.setTotal(total);
        List<Long> idList = idResult.getRecords();
        if (idList.isEmpty()) {
            return PageResult.of(total, idResult.getCurrent(), idResult.getSize(), idResult.getPages(), new ArrayList<>());
        }
        Map<Long, BizQualityControlVO> byId = new HashMap<>();
        for (BizQualityControlVO vo : baseMapper.selectQcVoByIds(idList)) {
            byId.put(vo.getId(), vo);
        }
        List<BizQualityControlVO> records = new ArrayList<>(idList.size());
        for (Long id : idList) {
            BizQualityControlVO vo = byId.get(id);
            if (vo != null) {
                enrich(vo);
                records.add(vo);
            }
        }
        return PageResult.of(total, idResult.getCurrent(), idResult.getSize(), idResult.getPages(), records);
    }

    @Override
    public BizQualityControlVO getQcDetail(Long qcId) {
        BizQualityControlVO vo = baseMapper.selectQcById(qcId);
        if (vo == null) {
            throw new BusinessException("质控单不存在：" + qcId);
        }
        assertRecordDeptAccessible(vo.getRecordSource(), vo.getRecordId());
        enrich(vo);
        vo.setIssues(enrich(baseMapper.listIssueByQc(qcId)));
        return vo;
    }

    @Override
    public List<QcIssueVO> listIssueByQc(Long qcId) {
        BizQualityControl qc = this.getById(qcId);
        if (qc == null) {
            throw new BusinessException("质控单不存在：" + qcId);
        }
        assertRecordDeptAccessible(qc.getRecordSource(), qc.getRecordId());
        return enrich(baseMapper.listIssueByQc(qcId));
    }

    @Override
    public QcOverviewVO getOverview() {
        // 「全院角色跳过科室过滤」这件事必须在这里收口：scopedDeptIds 对全院角色返回的是全部科室主键，
        // 永不返回 null，所以 mapper 里传 null=全院 的分支从来没走到过，物化子查询白扫一遍（9000 张单 3 条 SQL 2s）。
        List<Long> scope = deptScopeService.isScoped() ? deptScopeService.scopedDeptIds(null) : null;
        QcOverviewVO overview = baseMapper.selectOverview(scope);
        QcOverviewVO issueTotals = baseMapper.selectIssueTotals(scope);
        overview.setIssueCount(issueTotals.getIssueCount());
        overview.setIssueRecordCount(issueTotals.getIssueRecordCount());
        // 分母为 0 时给 null 而不是 0：0 看起来像"甲级率 0%"，而事实是"还没有质控数据"
        long scored = overview.getScoredCount();
        overview.setGradeARate(scored == 0 ? null
                : Math.round(overview.getGradeACount() * 1000.0 / scored) / 10.0);

        Map<Integer, QcRuleMetricVO> statByDimension = new HashMap<>();
        baseMapper.selectDimensionStat(scope).forEach(stat -> statByDimension.put(stat.getDimension(), stat));
        List<QcOverviewVO.DimensionStat> dimensions = new ArrayList<>();
        for (QcDimensionEnum dimension : QcDimensionEnum.values()) {
            QcOverviewVO.DimensionStat stat = new QcOverviewVO.DimensionStat();
            stat.setDimension(dimension.getCode());
            stat.setDimensionText(dimension.getLabel());
            QcRuleMetricVO hit = statByDimension.get(dimension.getCode());
            stat.setIssueCount(hit == null || hit.getHitCount() == null ? 0 : hit.getHitCount());
            stat.setDeductTotal(hit == null || hit.getDeductTotal() == null ? 0 : hit.getDeductTotal());
            dimensions.add(stat);
        }
        overview.setDimensionIssues(dimensions);
        return overview;
    }

    /**
     * 规则清单。**以规则枚举为基准**左连接命中统计 ——
     * 从明细表 GROUP BY 出来的清单会把"从未命中"和"压根没实现"显示成一个样子。
     */
    @Override
    public List<QcRuleMetricVO> listRuleMetric(Integer dimension) {
        QcDimensionEnum only = dimension == null ? null : QcDimensionEnum.fromCode(dimension);
        if (dimension != null && only == null) {
            throw new BusinessException("未知的质控维度：" + dimension + "（可选 1-完整性 2-规范性 3-逻辑性）");
        }
        Map<String, QcRuleMetricVO> statByRule = new HashMap<>();
        baseMapper.selectRuleStat().forEach(stat -> statByRule.put(stat.getRuleCode(), stat));

        List<QcRuleMetricVO> list = new ArrayList<>();
        for (QcRuleEnum rule : QcRuleEnum.values()) {
            if (only != null && rule.getDimension() != only) {
                continue;
            }
            QcRuleMetricVO vo = new QcRuleMetricVO();
            vo.setRuleCode(rule.getCode());
            vo.setRuleName(rule.getName());
            vo.setDimension(rule.getDimension().getCode());
            vo.setDimensionText(rule.getDimension().getLabel());
            vo.setSeverity(rule.getSeverity().getCode());
            vo.setSeverityText(rule.getSeverity().getLabel());
            vo.setDeduct(rule.getSeverity().getDeduct());
            vo.setScopeText(rule.getScope().getLabel());
            vo.setBasis(rule.getBasis());
            QcRuleMetricVO hit = statByRule.get(rule.getCode());
            long hitCount = hit == null || hit.getHitCount() == null ? 0L : hit.getHitCount();
            vo.setHitCount(hitCount);
            vo.setQcCount(hit == null || hit.getQcCount() == null ? 0L : hit.getQcCount());
            vo.setDeductTotal(hit == null || hit.getDeductTotal() == null ? 0L : hit.getDeductTotal());
            vo.setEmpty(hitCount == 0L);
            list.add(vo);
        }
        // 命中多的排前面；同为 0 命中时按规则编码，保证每次刷新顺序一致
        list.sort(Comparator.comparing(QcRuleMetricVO::getHitCount).reversed()
                .thenComparing(QcRuleMetricVO::getRuleCode));
        return list;
    }

    // 执行质控
    @Override
    public PageResult<QcCandidateVO> listCandidatePage(QcCandidatePageQueryDTO query) {
        QcRecordSourceEnum source = QcRecordSourceEnum.fromCode(query.getRecordSource());
        Page<QcCandidateVO> page = new Page<>(query.getPageNum(), query.getPageSize());
        List<Long> scope = deptScopeService.scopedDeptIds(null);
        // 总数单独数：列表 SQL 里的 LEFT JOIN 只为取「最近一次质控」的展示列，交给 MyBatis-Plus
        // 自动 count 会把它一起数（门诊实测 6228ms）。count 与列表共用同一套 WHERE，条件不会漂。
        page.setSearchCount(false);
        var result = source == QcRecordSourceEnum.OUTPATIENT
                ? baseMapper.selectOutpatientCandidatePage(page, query, scope)
                : baseMapper.selectInpatientCandidatePage(page, query, scope);
        long total = source == QcRecordSourceEnum.OUTPATIENT
                ? baseMapper.countOutpatientCandidate(query, scope)
                : baseMapper.countInpatientCandidate(query, scope);
        result.setTotal(total);
        result.getRecords().forEach(this::enrich);
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getPages(),
                result.getRecords());
    }

    @Override
    public List<QcDimensionSelectListVO> dimensionDict() {
        List<QcDimensionSelectListVO> list = new ArrayList<>();
        for (QcDimensionEnum dimension : QcDimensionEnum.values()) {
            QcDimensionSelectListVO item = new QcDimensionSelectListVO();
            item.setCode(dimension.getCode());
            item.setText(dimension.getLabel());
            item.setDescription(dimension.getDescription());
            list.add(item);
        }
        return list;
    }

    @Override
    public List<QcTypeSelectListVO> qcTypeDict() {
        List<QcTypeSelectListVO> list = new ArrayList<>();
        // 0 与 4 不是"维度"，但它们在质控检查记录的质控类型里，筛选框必须都能选
        for (int code : new int[]{0, 1, 2, 3, 4}) {
            QcTypeSelectListVO item = new QcTypeSelectListVO();
            item.setCode(code);
            item.setText(RecordQcTypeEnum.getLabel(code));
            list.add(item);
        }
        return list;
    }

    @Override
    public BizQualityControlVO executeQc(QcExecuteDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        return doExecuteQc(dto.getRecordSource(), dto.getRecordId(), normalizeQcType(dto.getQcType()),
                QcTriggerSourceEnum.MANUAL,
                new QcOperator(operatorUser.getEmployeeId(), operatorUser.getRealName()));
    }

    /**
     * C-非 web 入参：结诊收尾与定时补扫在新线程里直调，Bean Validation 不覆盖内部调用，
     * 病历与触发来源缺值必须由这里拦住（HTTP 入口那侧靠 DTO 注解）。
     */
    @Override
    public BizQualityControlVO executeQcBySystem(QcSystemExecuteDTO dto) {
        if (dto == null || dto.getOperator() == null || dto.getTriggerSource() == null) {
            throw new BusinessException("系统质控缺少操作人或触发来源");
        }
        return doExecuteQc(dto.getRecordSource(), dto.getRecordId(), normalizeQcType(dto.getQcType()),
                dto.getTriggerSource(), dto.getOperator());
    }

    @Override
    public List<QcIssueVO> inspectSubmitVeto(QcSnapshot snapshot) {
        QcResultVO result = qcRuleEngine.inspect(snapshot, RecordQcTypeEnum.COMPREHENSIVE.getCode());
        List<QcIssueVO> vetoIssues = new ArrayList<>();
        for (QcIssueVO issue : result.getIssues()) {
            if (issue.getSeverity() != null && issue.getSeverity() == QcSeverityEnum.FATAL.getCode()) {
                vetoIssues.add(issue);
            }
        }
        enrich(vetoIssues);
        return vetoIssues;
    }

    @Override
    public int autoRescanOutpatientQc(int limit) {
        List<Long> recordIds = baseMapper.selectRecordsWithoutAutoQc(QcRecordSourceEnum.OUTPATIENT.getCode(),
                List.of(QcTriggerSourceEnum.CLINIC_SUBMIT.getCode(), QcTriggerSourceEnum.AUTO_RESCAN.getCode()),
                List.of(RecordStatusEnum.SUBMITTED.getCode(), RecordStatusEnum.ARCHIVED.getCode()),
                LocalDateTime.now().minusDays(RESCAN_WINDOW_DAYS), limit);
        if (recordIds.isEmpty()) {
            return 0;
        }
        QcOperator rescanOperator = new QcOperator(SYSTEM_RESCAN_EMPLOYEE_ID, SYSTEM_RESCAN_OPERATOR);
        int done = 0;
        for (Long recordId : recordIds) {
            try {
                QcSystemExecuteDTO dto = new QcSystemExecuteDTO();
                dto.setRecordSource(QcRecordSourceEnum.OUTPATIENT.getCode());
                dto.setRecordId(recordId);
                dto.setTriggerSource(QcTriggerSourceEnum.AUTO_RESCAN);
                dto.setOperator(rescanOperator);
                executeQcBySystem(dto);
                done++;
            } catch (Exception ex) {
                // 单张失败不拖垮整批：下一轮补扫还会把它捞回来（判据是「没有自动质控单」）
                log.error("[质控补扫] 门诊病历补跑质控失败 recordId={}", recordId, ex);
            }
        }
        log.info("[质控补扫] 近 {} 天漏单 {} 份，补跑成功 {} 份", RESCAN_WINDOW_DAYS, recordIds.size(), done);
        return done;
    }

    @Override
    public int autoRescanInpatientQc(int limit) {
        List<Long> recordIds = baseMapper.selectInpatientRecordsWithoutAutoQc(
                List.of(QcTriggerSourceEnum.AUTO_RESCAN.getCode()),
                List.of(RecordStatusEnum.SUBMITTED.getCode(), RecordStatusEnum.ARCHIVED.getCode()),
                LocalDateTime.now().minusDays(RESCAN_WINDOW_DAYS), limit);
        if (recordIds.isEmpty()) {
            return 0;
        }
        QcOperator rescanOperator = new QcOperator(SYSTEM_RESCAN_EMPLOYEE_ID, SYSTEM_RESCAN_OPERATOR);
        int done = 0;
        for (Long recordId : recordIds) {
            try {
                QcSystemExecuteDTO dto = new QcSystemExecuteDTO();
                dto.setRecordSource(QcRecordSourceEnum.INPATIENT.getCode());
                dto.setRecordId(recordId);
                dto.setTriggerSource(QcTriggerSourceEnum.AUTO_RESCAN);
                dto.setOperator(rescanOperator);
                executeQcBySystem(dto);
                done++;
            } catch (Exception ex) {
                // 单份失败不拖垮整批：下一轮判据仍是「没有自动质控单」，会被重新捞回来
                log.error("[质控补扫] 住院文书补跑质控失败 recordId={}", recordId, ex);
            }
        }
        log.info("[质控补扫] 住院侧近 {} 天漏单 {} 份，补跑成功 {} 份", RESCAN_WINDOW_DAYS, recordIds.size(), done);
        return done;
    }

    @Override
    public int remindOverdueOutpatientDrafts(int limit) {
        LocalDate today = LocalDate.now();
        int batch = Math.min(Math.max(limit, 1), MAX_BATCH_SIZE);
        LambdaQueryWrapper<BizMedicalRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(BizMedicalRecord::getRecordStatus, RecordStatusEnum.DRAFT.getCode())
                .lt(BizMedicalRecord::getVisitDate, today)
                .orderByAsc(BizMedicalRecord::getVisitDate)
                .last("LIMIT " + batch);
        List<BizMedicalRecord> drafts = bizMedicalRecordMapper.selectList(wrapper);

        int leaderDays = configDays(SystemConfigKeyConst.EMR_DRAFT_LEADER_ESCALATE_DAYS, DEFAULT_LEADER_ESCALATE_DAYS);
        int qcDays = configDays(SystemConfigKeyConst.EMR_DRAFT_QC_ESCALATE_DAYS, DEFAULT_QC_ESCALATE_DAYS);

        // 批内缓存：员工是否在职临床；科室级接手人（上级 → 在职医生）。质控岗全院只圈一次。
        Map<Long, Boolean> clinicianCache = new HashMap<>();
        Map<Long, EmployeeBriefVO> deptReceiverCache = new HashMap<>();
        List<EmployeeBriefVO> qcHolders = resolveQcHolders();

        int reminded = 0;
        for (BizMedicalRecord draft : drafts) {
            long overdueDays = ChronoUnit.DAYS.between(draft.getVisitDate(), today);

            // 收件人按层级归组：1-书写医生本人 2-科室上级/科室医生 3-质控/医务岗；同一人多层命中取最低层级
            Map<Long, Integer> receiverLevels = new LinkedHashMap<>();
            if (draft.getDoctorId() != null && isActiveClinician(draft.getDoctorId(), clinicianCache)) {
                receiverLevels.put(draft.getDoctorId(), 1);
            }
            // L2：超期达科室级阈值 → 同科室上级医师（副高及以上）→ 科室在职临床医生
            if (overdueDays >= leaderDays) {
                EmployeeBriefVO deptReceiver = resolveDeptReceiver(draft.getDeptId(), clinicianCache, deptReceiverCache);
                if (deptReceiver != null && deptReceiver.getId() != null) {
                    receiverLevels.putIfAbsent(deptReceiver.getId(), 2);
                }
            }
            // L3：超期达院级阈值 → 质控/医务岗（按权限码圈定，排除超管角色）
            if (overdueDays >= qcDays) {
                for (EmployeeBriefVO holder : qcHolders) {
                    if (holder.getId() != null) {
                        receiverLevels.putIfAbsent(holder.getId(), 3);
                    }
                }
            }

            for (Map.Entry<Long, Integer> entry : receiverLevels.entrySet()) {
                Long receiverId = entry.getKey();
                int level = entry.getValue();
                // 24h 判重：挂住的草稿次日还会再催，不做永久判重
                if (sysMessageService.sentWithinHours(BizTypeEnum.EMR_DRAFT_OVERDUE.getType(),
                        draft.getId(), receiverId, "urgent", 24)) {
                    continue;
                }
                String receiverName = resolveReceiverName(receiverId, draft, level);
                MessagePayloadVO payload = new MessagePayloadVO();
                payload.setPatientName(draft.getPatientName());
                payload.setRecordNo(draft.getRecordNo());
                payload.setVisitDate(draft.getVisitDate() == null ? null : draft.getVisitDate().toString());
                payload.setOverdueDays(overdueDays);
                payload.setEscalateLevel(level);
                payload.setHandlerName(receiverName);
                String[] titleAndContent = composeDraftAlert(draft, overdueDays, level, receiverName);
                boolean sent = sysMessageService.sendSystemMessage(receiverId, receiverName,
                        titleAndContent[0], titleAndContent[1],
                        BizTypeEnum.EMR_DRAFT_OVERDUE.getType(), draft.getId(),
                        "urgent", cn.hutool.json.JSONUtil.toJsonStr(payload), 0);
                if (sent) {
                    reminded++;
                }
            }
        }
        if (!drafts.isEmpty()) {
            log.info("[病历催办] 超时草稿 {} 份，本轮催办 {} 份", drafts.size(), reminded);
        }
        return reminded;
    }

    /**
     * 读取分级阈值配置；非数字/读失败回落缺省值，阈值至少 1 天。
     */
    private int configDays(String key, int defaultValue) {
        try {
            String raw = systemFacadeService.findConfigValue(key);
            if (TextUtil.hasText(raw)) {
                return Math.max(1, Integer.parseInt(raw.trim()));
            }
        } catch (Exception ex) {
            log.warn("[病历草稿催办] 读取配置 {} 失败：{}", key, ex.getMessage());
        }
        return defaultValue;
    }

    /**
     * 该员工此刻是否有生效中的临床医生岗位（口径与住院文书催办一致）：
     * 只看岗位行承载的角色类别，不凭菜单权限或员工档案 emp_type 判断。
     */
    private boolean isActiveClinician(Long employeeId, Map<Long, Boolean> cache) {
        if (employeeId == null) {
            return false;
        }
        Boolean cached = cache.get(employeeId);
        if (cached != null) {
            return cached;
        }
        LocalDate today = LocalDate.now();
        boolean result = false;
        for (EmployeePostBriefVO post : systemFacadeService.listEmployeePosts(employeeId)) {
            boolean expired = post.getExpireDate() != null && post.getExpireDate().isBefore(today);
            boolean notYet = post.getEffectiveDate() != null && post.getEffectiveDate().isAfter(today);
            if (expired || notYet) {
                continue;
            }
            RoleBriefVO role = systemFacadeService.findRole(post.getRoleId());
            if (role != null && StaffTypeEnum.isDoctor(role.getStaffType())) {
                result = true;
                break;
            }
        }
        cache.put(employeeId, result);
        return result;
    }

    /**
     * 科室级接手人：副高及以上在职临床 → 科室在职临床医生；都没有返回 {@code null}。科室结果批内缓存。
     */
    private EmployeeBriefVO resolveDeptReceiver(Long deptId, Map<Long, Boolean> clinicianCache,
                                                Map<Long, EmployeeBriefVO> deptCache) {
        if (deptId == null) {
            return null;
        }
        if (deptCache.containsKey(deptId)) {
            return deptCache.get(deptId);
        }
        EmployeeBriefVO receiver = null;
        for (EmployeeBriefVO senior : systemFacadeService.listActiveEmployeesByTitles(deptId, EmpTitleCode.SENIOR)) {
            if (senior.getId() != null && isActiveClinician(senior.getId(), clinicianCache)) {
                receiver = senior;
                break;
            }
        }
        if (receiver == null) {
            for (EmployeeBriefVO employee : systemFacadeService.listActiveEmployeesByDept(deptId)) {
                if (employee.getId() != null && isActiveClinician(employee.getId(), clinicianCache)) {
                    receiver = employee;
                    break;
                }
            }
        }
        deptCache.put(deptId, receiver);
        return receiver;
    }

    /**
     * 质控/医务岗接收人：持病案质控工作台权限、不是超管、也不是科主任；无人持有或查询失败返回空列表。
     *
     * <p>科主任必须排除：L3 的语义是「科室级督办后仍未闭环 → 交质控/医务纳入考核」，而 L2 已经把
     * 本科室草稿督到科主任本人了。sys_role_menu 里「病历质控」菜单同时授给科主任（他确实要看本科室
     * 质控台），谁有查看权不等于谁该接全院 L3 催办——不排除的话每个科主任都会收到全院长期未提交
     * 病历的每日催办，同一份病历还会当天同时收到 L1/L2/L3 三份措辞不同的提醒。
     */
    private List<EmployeeBriefVO> resolveQcHolders() {
        try {
            List<EmployeeBriefVO> noAdmin = systemFacadeService.listEmployeesByPermissionExcludingRole(QC_HOLDER_PERMISSION, SYSTEM_ADMIN_ROLE_CODE);
            if (noAdmin.isEmpty()) {
                return List.of();
            }
            Set<Long> notLeader = new HashSet<>(systemFacadeService
                    .listEmployeesByPermissionExcludingRole(QC_HOLDER_PERMISSION, DEPT_LEADER_ROLE_CODE)
                    .stream().map(EmployeeBriefVO::getId).toList());
            return noAdmin.stream().filter(emp -> notLeader.contains(emp.getId())).toList();
        } catch (Exception ex) {
            log.warn("[病历草稿催办] 圈定质控/医务岗失败：{}", ex.getMessage());
            return List.of();
        }
    }

    /**
     * 接收人姓名：本人取病历快照姓名；其余回员工档案，查不到用层级兜底名（名字只是显示，ID 才是投递事实）。
     */
    private String resolveReceiverName(Long receiverId, BizMedicalRecord draft, int level) {
        if (level == 1 && TextUtil.hasText(draft.getDoctorName())) {
            return draft.getDoctorName();
        }
        try {
            EmployeeBriefVO emp = systemFacadeService.findEmployee(receiverId);
            if (emp != null && TextUtil.hasText(emp.getEmpName())) {
                return emp.getEmpName();
            }
        } catch (Exception ignored) {
            // 名字查不到不影响投递
        }
        return level == 3 ? "质控/医务岗" : "科室上级医师";
    }

    /**
     * 按层级组装催办标题与正文：本人补写 / 科室督促 / 质控跟进，受众与措辞不同。
     *
     * @return 数组首元素标题，次元素正文
     */
    private String[] composeDraftAlert(BizMedicalRecord draft, long overdueDays, int level, String receiverName) {
        String recordNo = draft.getRecordNo();
        String patientText = draft.getPatientName() == null ? "未知" : draft.getPatientName();
        String deptText = draft.getDeptName() == null ? "本科室" : draft.getDeptName();
        String doctorText = TextUtil.hasText(draft.getDoctorName()) ? draft.getDoctorName() : "原书写人";
        if (level == 2) {
            String title = "门诊病历超时未提交（科室督办）：" + recordNo;
            String content = String.format(
                    "贵科一份门诊病历（病历号 %s，患者 %s）已超期 %d 天仍为草稿，原书写人 %s 在岗，请督促其尽快补写并完成提交；"
                            + "已提交病历如需更正请走病历修改流程。",
                    recordNo, patientText, overdueDays, doctorText);
            return new String[]{title, content};
        }
        if (level == 3) {
            String title = "门诊病历长期未提交（质控跟进）：" + recordNo;
            String content = String.format(
                    "门诊病历（病历号 %s，患者 %s，科室 %s）已超期 %d 天仍未提交，科室级督办后仍未闭环，"
                            + "请质控/医务跟进并纳入考核；已提交病历如需更正请走病历修改流程。",
                    recordNo, patientText, deptText, overdueDays);
            return new String[]{title, content};
        }
        String title = "门诊病历超时未提交：" + recordNo;
        String content = String.format(
                "您于 %s 在 %s 接诊患者 %s 的门诊病历仍为草稿，已超时 %d 天未提交，请尽快补写并完成提交；"
                        + "已提交病历如需更正请走病历修改流程。",
                draft.getVisitDate(), deptText, patientText, overdueDays);
        return new String[]{title, content};
    }

    @Override
    public PageResult<QcOverdueDraftVO> pageOverdueDrafts(QcOverdueDraftPageQueryDTO query) {
        Page<QcOverdueDraftVO> page = new Page<>(query.getPageNum(), query.getPageSize());
        var result = baseMapper.selectOverdueDraftPage(page, query, deptScopeService.scopedDeptIds(null));
        result.getRecords().forEach(vo -> {
            if (vo.getHandoverStatus() == null) {
                vo.setHandoverStatusText("未移交");
            } else {
                vo.setHandoverStatusText(EmrHandoverStatusEnum.getLabel(vo.getHandoverStatus()));
                vo.setReasonText(EmrHandoverReasonEnum.getLabel(vo.getReason()));
            }
        });
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getPages(),
                result.getRecords());
    }

    @Override
    public QcIndicatorVO getIndicators(Integer days) {
        int window = days == null || days <= 0 ? 30 : Math.min(days, 365);
        LocalDateTime since = LocalDateTime.now().minusDays(window).toLocalDate().atStartOfDay();

        QcIndicatorVO vo = baseMapper.selectQcIndicator(since);
        if (vo == null) {
            vo = new QcIndicatorVO();
        }
        long total = nvl(vo.getTotalQc());
        long pass = nvl(vo.getPassQc());
        vo.setDays(window);
        vo.setTotalQc(total);
        vo.setPassQc(pass);
        vo.setVetoQc(nvl(vo.getVetoQc()));
        vo.setPassRate(rate(pass, total));
        vo.setGradeARate(rate(nvl(vo.getGradeAQc()), total));

        // 住院质控量与质控单汇总在同一次聚合里出（见 selectQcIndicator），不再单独扫一遍
        long inpatientQc = nvl(vo.getInpatientQc());
        QcIndicatorVO deadline = baseMapper.countDeadlineViolation(since);
        long violation = deadline == null ? 0L : nvl(deadline.getDeadlineViolation());
        vo.setInpatientQc(inpatientQc);
        vo.setDeadlineViolation(violation);
        vo.setDeadlineRate(rate(inpatientQc - violation, inpatientQc));

        QcIndicatorVO summary = baseMapper.selectSummaryIndicator();
        long summaryTotal = summary == null ? 0L : nvl(summary.getSummaryTotal());
        long summaryComplete = summary == null ? 0L : nvl(summary.getSummaryComplete());
        vo.setSummaryTotal(summaryTotal);
        vo.setSummaryComplete(summaryComplete);
        vo.setSummaryCompleteRate(rate(summaryComplete, summaryTotal));

        QcIndicatorVO archive = baseMapper.selectArchiveIndicator();
        long archiveTotal = archive == null ? 0L : nvl(archive.getArchiveTotal());
        long archiveOnTime = archive == null ? 0L : nvl(archive.getArchiveOnTime());
        vo.setArchiveTotal(archiveTotal);
        vo.setArchiveOnTime(archiveOnTime);
        vo.setArchiveRate(rate(archiveOnTime, archiveTotal));

        QcIndicatorVO sign = baseMapper.selectSignIndicator();
        long signTotal = sign == null ? 0L : nvl(sign.getSignTotal());
        long signDone = sign == null ? 0L : nvl(sign.getSignDone());
        vo.setSignTotal(signTotal);
        vo.setSignDone(signDone);
        vo.setSignRate(rate(signDone, signTotal));

        List<QcDeptIndicatorVO> depts = baseMapper.selectDeptIndicator(since);
        if (depts == null) {
            depts = new ArrayList<>();
        }
        for (QcDeptIndicatorVO d : depts) {
            d.setTotalQc(nvl(d.getTotalQc()));
            d.setPassQc(nvl(d.getPassQc()));
            d.setPassRate(rate(d.getPassQc(), d.getTotalQc()));
        }
        vo.setDeptRanks(depts);
        return vo;
    }

    private BizQualityControlVO doExecuteQc(String recordSource, Long recordId, Integer qcType,
                                            QcTriggerSourceEnum triggerSource, QcOperator operator) {
        if (recordId == null) {
            throw new BusinessException("病历ID不能为空");
        }
        QcSnapshot snapshot = loadSnapshot(QcRecordSourceEnum.fromCode(recordSource), recordId, triggerSource);
        QcResultVO result = qcRuleEngine.inspect(snapshot, qcType);

        BizQualityControl saved = null;
        for (int attempt = 1; attempt <= MAX_NO_RETRY && saved == null; attempt++) {
            try {
                saved = qcStoreService.save(snapshot, result, qcType, triggerSource, operator);
            } catch (DuplicateKeyException ex) {
                // 单号撞唯一索引：事务已回滚，必须在事务外重试（这也是把落库单独拆成 Bean 的原因）
                log.warn("[病案质控] 第 {} 次生成质控单号冲突，重试（recordId={}）", attempt, recordId);
            }
        }
        if (saved == null) {
            throw new BusinessException("质控单号生成失败，请重试");
        }

        BizQualityControlVO vo = baseMapper.selectQcById(saved.getId());
        if (vo == null) {
            throw new BusinessException("质控单落库后回读失败：" + saved.getQcNo());
        }
        enrich(vo);
        // 明细从库里读回来，不用内存对象 —— 落库没写进去的话接口就该是错的
        vo.setIssues(enrich(baseMapper.listIssueByQc(saved.getId())));
        notifyDoctorOfQcIssues(snapshot, result, saved);
        return vo;
    }

    /**
     * emr-qc 发送方：质控发现问题（issueCount &gt; 0）→ 站内信通知病历书写医生。
     */
    private void notifyDoctorOfQcIssues(QcSnapshot snapshot, QcResultVO result, BizQualityControl saved) {
        if (result.getIssueCount() <= 0 || snapshot.getDoctorId() == null) {
            return;
        }
        try {
            String content = String.format(
                    "您书写的%s %s（患者 %s）已完成病案质控（质控单 %s），发现问题 %d 项，得分 %d 分（%s）。请查看问题明细并及时整改，整改后可重新质控。",
                    snapshot.recordTypeText(), snapshot.getRecordNo(),
                    snapshot.getPatientName() == null ? "未知" : snapshot.getPatientName(),
                    saved.getQcNo(), result.getIssueCount(), result.getScore(),
                    result.getGrade() == null ? "未评级" : result.getGrade());
            MessagePayloadVO msg = new MessagePayloadVO();
            msg.setPatientName(snapshot.getPatientName());
            msg.setRecordNo(snapshot.getRecordNo());
            msg.setQcNo(saved.getQcNo());
            msg.setIssueCount(result.getIssueCount());
            msg.setGrade(result.getGrade());
            String payload = cn.hutool.json.JSONUtil.toJsonStr(msg);
            sysMessageService.sendSystemMessage(snapshot.getDoctorId(), snapshot.getDoctorName(),
                    "病历质控问题：" + snapshot.getRecordNo(), content,
                    BizTypeEnum.EMR_QC.getType(), saved.getId(), "warning", payload, null);
        } catch (Exception ex) {
            log.warn("[病案质控] 质控问题通知发送失败 qcNo={} doctorId={}", saved.getQcNo(), snapshot.getDoctorId(), ex);
        }
    }

    @Override
    public List<BizQualityControlVO> executeQcBatch(String recordSource, List<Long> recordIds, Integer qcType) {
        if (recordIds.size() > MAX_BATCH_SIZE) {
            throw new BusinessException("单次批量质控不得超过 " + MAX_BATCH_SIZE + " 份病历");
        }
        List<BizQualityControlVO> list = new ArrayList<>(recordIds.size());
        for (Long recordId : recordIds) {
            QcExecuteDTO dto = new QcExecuteDTO();
            dto.setRecordSource(recordSource);
            dto.setRecordId(recordId);
            dto.setQcType(qcType);
            list.add(executeQc(dto));
        }
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean handleQc(Long qcId, boolean ignore, String remark) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizQualityControl qc = this.getById(qcId);
        if (qc == null) {
            throw new BusinessException("质控单不存在：" + qcId);
        }
        assertRecordDeptAccessible(qc.getRecordSource(), qc.getRecordId());
        if (qc.getQcStatus() == null || qc.getQcStatus() != RuleCheckStatusEnum.PENDING.getCode()) {
            throw new BusinessException("只有「待处理」的质控单可以处理，当前状态："
                    + RuleCheckStatusEnum.getLabelOrUnknown(qc.getQcStatus()));
        }
        qc.setQcStatus(ignore ? RuleCheckStatusEnum.IGNORED.getCode() : RuleCheckStatusEnum.HANDLED.getCode());
        qc.setRemark(remark);
        qc.setUpdateBy(operatorUser.getRealName());
        qc.setUpdateTime(LocalDateTime.now());
        return this.updateById(qc);
    }

    // 码值中文与等级换算
    private QcSnapshot loadSnapshot(QcRecordSourceEnum source, Long recordId, QcTriggerSourceEnum triggerSource) {
        if (source == QcRecordSourceEnum.OUTPATIENT) {
            BizMedicalRecord record = bizMedicalRecordMapper.selectById(recordId);
            if (record == null) {
                throw new BusinessException("门诊病历不存在或已删除：" + recordId);
            }
            assertLoginDeptIfManual(triggerSource, record.getDeptId());
            return QcSnapshot.ofOutpatient(record);
        }
        // 病案首页质控单（整份文书缺失的时限缺陷）由系统登记，没有可重跑规则集的文书字段：
        // 放进来重跑只会得到"文书不存在"，不如直接说清楚这张单不能重跑。
        if (source == QcRecordSourceEnum.INPAT_SUMMARY) {
            throw new BusinessException("病案首页质控单由系统按出院记录缺失自动生成，不支持重新执行质控");
        }
        InpatientRecordBriefVO record = patientFacadeService.getInpatientRecord(recordId);
        if (record == null) {
            throw new BusinessException("住院文书不存在或已删除：" + recordId);
        }
        assertLoginDeptIfManual(triggerSource, record.getDeptId());
        return QcSnapshot.ofInpatient(record);
    }

    /**
     * 科室数据范围只在人工入口拦：质控工作台的点是「这个岗位能不能看这份病历」。
     *
     * <p>结诊自动质控与定时补扫跑在没有登录态的新线程里，而收口判定链
     * （{@code DeptScopeService#canAccessDept}）拿不到登录态就直接报「未登录，无权查看」——
     * 内部链路本来没有「当前岗位」这个概念，拿登录态的门禁去拦它，等于每一条自动质控都必失败。
     */
    private void assertLoginDeptIfManual(QcTriggerSourceEnum triggerSource, Long deptId) {
        if (triggerSource == QcTriggerSourceEnum.MANUAL) {
            deptScopeService.assertDeptAccessible(deptId);
        }
    }

    /**
     * 列表行补中文。未知码值由各枚举 {@code getText} 渲染成空串，不回落合法值。
     */
    private void enrich(BizQualityControlVO vo) {
        vo.setRecordSourceText(QcRecordSourceEnum.getLabel(vo.getRecordSource()));
        vo.setQcTypeText(RecordQcTypeEnum.getLabel(vo.getQcType()));
        vo.setTriggerSourceText(QcTriggerSourceEnum.getLabel(vo.getTriggerSource()));
        vo.setQcStatusText(RuleCheckStatusEnum.getLabel(vo.getQcStatus()));
        vo.setQcResultText(dictCacheService.getDicDataLabel(DictTypeConst.QC_RESULT, vo.getQcResult()));
        vo.setRecordStatusText(RecordStatusEnum.getLabel(vo.getRecordStatus()));
        vo.setRecordTypeText(vo.getRecordType() == null ? null : InpatientRecordTypeEnum.getLabel(vo.getRecordType()));
        vo.setSeverityMaxText(vo.getSeverityMax() == null ? null : QcSeverityEnum.getLabel(vo.getSeverityMax()));
        vo.setGradeText(grade(vo.getScore(), vo.getSeverityMax()));
        // 自动链路的操作人存的是 system:qcAutoRescan 这种任务名，直接展示就是「质控人 system:xxx」
        vo.setQcBy(qcByText(vo.getQcBy()));
    }

    /**
     * 质控人展示：人工质控显示操作人工号/姓名；自动链路（{@code system:} 前缀）显示「系统自动」，
     * 具体是哪个任务跑的不丢——触发来源列已经把「结诊自动 / 定时补扫」说清楚了。
     */
    private String qcByText(String qcBy) {
        if (!TextUtil.hasText(qcBy)) {
            return null;
        }
        return qcBy.startsWith(SYSTEM_OPERATOR_PREFIX) ? SYSTEM_OPERATOR_LABEL : qcBy;
    }

    private void enrich(QcCandidateVO vo) {
        vo.setRecordSourceText(QcRecordSourceEnum.getLabel(vo.getRecordSource()));
        vo.setGenderText(SysGenderEnum.getLabel(vo.getGender()));
        vo.setRecordTypeText(vo.getRecordType() == null ? null : InpatientRecordTypeEnum.getLabel(vo.getRecordType()));
        vo.setRecordStatusText(RecordStatusEnum.getLabel(vo.getRecordStatus()));
        vo.setLastGrade(grade(vo.getLastScore(), vo.getLastSeverityMax()));
        vo.setQced(vo.getLastQcId() != null);
    }

    /**
     * 明细补中文与规则依据。basis 不在明细表里（它属于规则定义，会随规则版本变化），
     * 这里按 rule_code 反查枚举补上；反查不到就留 null，不去猜。
     */
    private List<QcIssueVO> enrich(List<QcIssueVO> issues) {
        if (issues == null) {
            return new ArrayList<>();
        }
        for (QcIssueVO issue : issues) {
            issue.setDimensionText(QcDimensionEnum.getLabel(issue.getDimension()));
            issue.setSeverityText(QcSeverityEnum.getLabel(issue.getSeverity()));
            QcRuleEnum rule = QcRuleEnum.fromCode(issue.getRuleCode());
            issue.setBasis(rule == null ? null : rule.getBasis());
        }
        return issues;
    }
}