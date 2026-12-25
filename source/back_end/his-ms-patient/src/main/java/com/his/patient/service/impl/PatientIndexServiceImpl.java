package com.his.patient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.his.common.base.PageResult;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.PatientMatchLevelEnum;
import com.his.common.enums.PatientMergeStatusEnum;
import com.his.common.enums.SysGenderEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.util.TimeUtil;
import com.his.patient.dto.PatientIndexQueryDTO;
import com.his.patient.dto.PatientMergeDTO;
import com.his.patient.dto.PatientMergeRevertDTO;
import com.his.patient.entity.BizPatient;
import com.his.patient.entity.BizPatientMergeLog;
import com.his.patient.mapper.BizPatientMapper;
import com.his.patient.mapper.BizPatientMergeLogMapper;
import com.his.patient.mapper.PatientIndexMapper;
import com.his.patient.service.PatientIndexService;
import com.his.patient.support.PatientDataTables;
import com.his.patient.support.PatientMatchRules;
import com.his.patient.support.PatientProfileFields;
import com.his.patient.vo.*;
import com.his.spi.service.RedisSequenceService;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import org.apache.commons.lang3.StringUtils;

/**
 * 患者主索引服务实现（P5.1 EMPI）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PatientIndexServiceImpl extends ServiceImpl<BizPatientMapper, BizPatient> implements PatientIndexService {

    private final RedisSequenceService redisSequenceService;

    private final BizPatientMapper bizPatientMapper;
    private final BizPatientMergeLogMapper bizPatientMergeLogMapper;
    private final PatientIndexMapper patientIndexMapper;
    private final ObjectMapper objectMapper;

    /** 概览统计是秒级无所谓的口径指标（全表聚合单次 0.6s、质量问题 1.0s），60 秒内复用上一次结果 */
    private static final long STAT_CACHE_MS = 60_000L;
    private volatile PatientIndexStatVO statCache;
    private volatile long statCacheAt;
    private volatile List<PatientQualityIssueVO> issueCache;
    private volatile long issueCacheAt;

    // 列表 / 详情

    private static double rate(long hit, long total) {
        if (total <= 0) {
            return 0D;
        }
        return Math.round(hit * 1000D / total) / 10D;
    }

    /** 合并/撤销会改变档案数、重复组与治理进度，缓存当场作废，不让页面显示旧数字 */
    private void evictStatCache() {
        statCache = null;
        issueCache = null;
    }

    // 重复检测

    @Override
    public PageResult<PatientIndexVO> selectIndexPage(PatientIndexQueryDTO dto) {
        String kw = TextUtil.hasText(dto.getKeyword()) ? dto.getKeyword().trim() : null;
        // 总数单独查（UNION 各分支走索引）再取当前页主键：两段都各走自己的索引，
        // 不把四列 OR 塞进同一条语句——排序键是主键时优化器会按 PRIMARY 逆序扫全表过滤，命中率越低越慢
        // （「P0001」0 条 6193ms）。口径与 countIndexPage 完全一致，行数与总数才对得上。
        long total = bizPatientMapper.countIndexPage(kw, dto.getMissingIdCard(), dto.getIncludeShadow());
        Page<Long> idPg = new Page<>(dto.getPageNum(), dto.getPageSize());
        idPg.setSearchCount(false);
        idPg.setTotal(total);
        List<Long> ids = bizPatientMapper.selectIndexIdPage(idPg, kw, dto.getMissingIdCard(), dto.getIncludeShadow())
                .getRecords();
        List<BizPatient> rows = ids.isEmpty() ? new ArrayList<>() : bizPatientMapper.selectBatchIds(ids);
        if (rows.size() > 1) {
            // selectBatchIds 不保证顺序，列表必须保持「id 倒序」这一页序
            Map<Long, BizPatient> byId = new HashMap<>(rows.size() * 2);
            rows.forEach(r -> byId.put(r.getId(), r));
            List<BizPatient> ordered = new ArrayList<>(rows.size());
            for (Long id : ids) {
                BizPatient r = byId.get(id);
                if (r != null) {
                    ordered.add(r);
                }
            }
            rows = ordered;
        }
        // 列表不带"业务数据量"：那一列要对 10 张业务表各发一条 IN 统计，
        // 27.8 万份档案规模下每次翻页都白跑一遍；要看分项去详情抽屉。
        return PageResult.of(total, idPg.getCurrent(), idPg.getSize(), idPg.getPages(),
                enrich(rows, false));
    }

    @Override
    public PatientIndexVO getIndexDetail(Long patientId) {
        BizPatient p = bizPatientMapper.selectById(patientId);
        if (p == null) {
            throw new BusinessException("患者不存在");
        }
        PatientIndexVO vo = enrich(List.of(p), true).get(0);
        // 同主档下的其他档案：主档看影子，影子看主档，便于"这一串是一个人"
        Long masterId = p.getMasterId() != null ? p.getMasterId() : p.getId();
        LambdaQueryWrapper<BizPatient> w = new LambdaQueryWrapper<>();
        w.eq(BizPatient::getMasterId, masterId).orderByDesc(BizPatient::getId);
        List<BizPatient> shadows = bizPatientMapper.selectList(w);
        vo.setShadowCount(shadows.size());
        vo.setSiblingPatients(shadows.stream().map(this::briefOf).toList());
        return vo;
    }

    // 合并

    /**
     * 详情页用的轻量条目（只要认得出是哪份档案）
     */
    private PatientSiblingVO briefOf(BizPatient p) {
        PatientSiblingVO vo = new PatientSiblingVO();
        vo.setId(p.getId());
        vo.setPatientNo(p.getPatientNo());
        vo.setPatientName(p.getPatientName());
        vo.setGenderText(SysGenderEnum.getLabel(p.getGender()));
        vo.setIdCard(p.getIdCard());
        vo.setPhone(p.getPhone());
        vo.setMergeStatus(p.getMergeStatus());
        vo.setMergeTime(p.getMergeTime() == null ? null : p.getMergeTime().toString());
        return vo;
    }

    @Override
    public List<PatientDuplicateGroupVO> detectDuplicates(PatientIndexQueryDTO dto) {
        boolean nameOnly = Boolean.TRUE.equals(dto.getNameOnly());
        // 仅同名组在全院有 3 万余组（造数姓名池小），全量展开既慢（实测 3 秒）又没有核对价值；
        // 要看同名噪声必须给出姓名关键字，把候选收到几行
        if (nameOnly && !TextUtil.hasText(dto.getKeyword())) {
            throw new BusinessException("按「仅姓名相同」查重必须输入姓名关键字："
                    + "全院同名组有三万余组，全量展开既慢也无法逐组核对");
        }
        List<BizPatient> suspects = patientIndexMapper.selectSuspectPatients(
                TextUtil.hasText(dto.getKeyword()) ? dto.getKeyword().trim() : null, nameOnly);
        if (suspects.isEmpty()) {
            return List.of();
        }
        // 一次性补齐档案完整度与业务数据量：成组后再按组各算一遍，
        // 有几十个组就是几十轮「10 张业务表 UNION」，接口会从 0.4 秒退到好几秒
        Map<Long, PatientIndexVO> voById = new HashMap<>();
        for (PatientIndexVO vo : enrich(suspects, true)) {
            voById.put(vo.getId(), vo);
        }

        // 级别从强到弱依次成组；一个人只进一个组（优先落进更强的组）
        Set<Long> grouped = new HashSet<>();
        List<PatientDuplicateGroupVO> groups = new ArrayList<>();
        int[] levels = {PatientMatchLevelEnum.ID_CARD.getCode(), PatientMatchLevelEnum.NAME_GENDER_BIRTH.getCode(),
                PatientMatchLevelEnum.NAME_PHONE.getCode(), PatientMatchLevelEnum.MANUAL.getCode()};

        for (int level : levels) {
            if (dto.getMatchLevel() != null && dto.getMatchLevel() != level) {
                continue;
            }
            Map<String, List<BizPatient>> byKey = new LinkedHashMap<>();
            for (BizPatient p : suspects) {
                if (grouped.contains(p.getId())) {
                    continue;
                }
                String key = PatientMatchRules.groupKey(level, p);
                if (key == null) {
                    continue;
                }
                byKey.computeIfAbsent(key, k -> new ArrayList<>()).add(p);
            }
            for (Map.Entry<String, List<BizPatient>> e : byKey.entrySet()) {
                List<BizPatient> members = e.getValue();
                if (members.size() < 2) {
                    continue;
                }
                // 组级别按"组内首员 vs 其余成员"重算一遍再取最强，防止成组键与实际规则漂移
                BizPatient head = members.get(0);
                Integer real = null;
                for (int i = 1; i < members.size(); i++) {
                    real = PatientMatchRules.stronger(real, PatientMatchRules.match(head, members.get(i)));
                }
                PatientDuplicateGroupVO g = new PatientDuplicateGroupVO();
                g.setMatchLevel(real);
                g.setMatchLevelText(PatientMatchLevelEnum.getLabel(real, StringUtils.EMPTY));
                g.setMatchEvidence(PatientMatchRules.matchSnapshot(real, head, members.get(1)));
                g.setGroupKey(e.getKey());
                g.setStrong(PatientMatchRules.isStrong(real));
                g.setMinReasonLength(PatientMatchRules.minReasonLength(real));
                g.setTip(tipOf(real));
                List<PatientIndexVO> memberVos = new ArrayList<>(members.size());
                for (BizPatient m : members) {
                    PatientIndexVO vo = voById.get(m.getId());
                    if (vo != null) {
                        memberVos.add(vo);
                    }
                }
                g.setMembers(memberVos);
                // 数据多的排前面：合并时应以"有业务数据的那份"为主档
                g.getMembers().sort((x, y) -> Integer.compare(
                        y.getTotalDataCount() == null ? 0 : y.getTotalDataCount(),
                        x.getTotalDataCount() == null ? 0 : x.getTotalDataCount()));
                groups.add(g);
                members.forEach(m -> grouped.add(m.getId()));
            }
        }

        // 强依据组排前面（更值得处理），同级按组内人数倒序
        groups.sort((x, y) -> {
            int c = Integer.compare(x.getMatchLevel() == null ? 9 : x.getMatchLevel(),
                    y.getMatchLevel() == null ? 9 : y.getMatchLevel());
            if (c != 0) {
                return c;
            }
            return Integer.compare(y.getMembers().size(), x.getMembers().size());
        });
        return groups;
    }

    // 归并（CDR 等按患者聚合的地方必须走这里）

    /**
     * 每个级别的操作提示。措辞直接反映实测结论，不给"应该可以合并"的错觉
     */
    private String tipOf(Integer level) {
        if (level == null) {
            return "";
        }
        PatientMatchLevelEnum item = PatientMatchLevelEnum.fromCode(level);
        // 脏码值按最可疑的人工判定档处理，不允许被升成可信档
        return switch (item == null ? PatientMatchLevelEnum.MANUAL : item) {
            case ID_CARD -> "身份证号完全一致，基本可确认是同一人。合并前请确认两条记录都不是他人证件误录。";
            case NAME_GENDER_BIRTH -> "姓名、性别、出生日期一致，但**没有身份证号佐证**。同名同生日在真实人群里并不罕见，"
                    + "请核对证件原件后再决定是否合并。";
            case NAME_PHONE -> "仅凭姓名 + 手机号不足以认定同一人：实测本院存在多人共用同一手机号建档的情况"
                    + "（一个号码下挂 10 个患者）。默认不应合并。";
            case MANUAL -> "仅姓名相同，其余关键字段均不一致。默认**不应合并** —— 除非已核对证件确认"
                    + "是同一人的重复建档，否则这很可能是两个同名的人。";
        };
    }

    // 合并历史 / 概览

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PatientMergeLogVO merge(PatientMergeDTO dto) {
        if (dto.getMasterId().equals(dto.getMergedId())) {
            throw new BusinessException("不能把一份档案合并到它自己");
        }
        BizPatient master = bizPatientMapper.selectById(dto.getMasterId());
        BizPatient merged = bizPatientMapper.selectById(dto.getMergedId());
        if (master == null || merged == null) {
            throw new BusinessException("主档或被并档案不存在（可能已被删除）");
        }
        if (isShadow(merged)) {
            throw new BusinessException("档案 " + merged.getPatientNo() + " 已并入其它主档，不能重复合并");
        }
        if (isShadow(master)) {
            throw new BusinessException("主档 " + master.getPatientNo() + " 本身已是影子档案，"
                    + "不能作为合并目标 —— 请直接把档案合并到它所属的主档");
        }

        // 服务端自己定级，不采信前端传的值
        Integer level = PatientMatchRules.match(master, merged);
        if (dto.getMatchType() != null && !Objects.equals(dto.getMatchType(), level)) {
            log.warn("合并时前端传来的匹配级别与服务端判定不一致，以服务端为准。前端={} 服务端={} master={} merged={}",
                    dto.getMatchType(), level, master.getPatientNo(), merged.getPatientNo());
        }
        int minLen = PatientMatchRules.minReasonLength(level);
        if (!TextUtil.hasText(dto.getReason()) || dto.getReason().trim().length() < minLen) {
            throw new BusinessException("合并理由至少 " + minLen + " 个字（当前级别："
                    + PatientMatchLevelEnum.getLabel(level) + "）。级别越弱，越要写清是谁、依据什么核实的");
        }

        CurrentUser user = UserUtils.getCurrentUser();
        if (user == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        LocalDateTime now = TimeUtil.nowSeconds();

        // 数据量快照：合并前后"这个档案名下有多少业务数据"必须有纸面记录
        Map<Long, Map<String, Integer>> counts = loadDataCounts(List.of(master.getId(), merged.getId()));
        String dataCountJson = toJson(Map.of(
                "master", counts.getOrDefault(master.getId(), Map.of()),
                "merged", counts.getOrDefault(merged.getId(), Map.of())));

        String masterSnapshot = toJson(snapshot(master));
        String mergedSnapshot = toJson(snapshot(merged));

        // 可选：把被并档"有值而主档为空"的关键字段补全到主档（默认不做）
        List<String> filledFields = new ArrayList<>();
        if (Boolean.TRUE.equals(dto.getFillBlank())) {
            filledFields = fillBlankFields(master, merged);
        }

        // 唯一的写动作：影子指向主档 + 在册状态失效
        merged.setMasterId(master.getId());
        merged.setMergeStatus(PatientMergeStatusEnum.MERGED.getCode());
        merged.setMergeTime(now);
        // 停用：否则它还能被挂号/开单选中，等于合并没生效
        merged.setStatus(0);
        bizPatientMapper.updateById(merged);
        if (!filledFields.isEmpty()) {
            bizPatientMapper.updateById(master);
        }

        BizPatientMergeLog logEntity = new BizPatientMergeLog();
        logEntity.setMergeNo(nextMergeNo());
        logEntity.setMasterId(master.getId());
        logEntity.setMasterNo(master.getPatientNo());
        logEntity.setMasterName(master.getPatientName());
        logEntity.setMergedId(merged.getId());
        logEntity.setMergedNo(merged.getPatientNo());
        logEntity.setMergedName(merged.getPatientName());
        logEntity.setMatchType(level);
        logEntity.setMatchSnapshot(PatientMatchRules.matchSnapshot(level, master, merged));
        logEntity.setMasterSnapshot(masterSnapshot);
        logEntity.setMergedSnapshot(mergedSnapshot);
        logEntity.setDataCount(dataCountJson);
        logEntity.setReason(dto.getReason().trim());
        logEntity.setOperatorId(user.getEmployeeId());
        logEntity.setOperatorName(user.getEmployeeName());
        logEntity.setMergeTime(now);
        logEntity.setLogStatus(1);
        bizPatientMergeLogMapper.insert(logEntity);

        log.info("患者档案合并 master={}({}) 合并 merged={}({}) 级别={} 补全字段={} 操作人={}",
                master.getPatientNo(), master.getId(), merged.getPatientNo(), merged.getId(),
                PatientMatchLevelEnum.getLabel(level), filledFields, logEntity.getOperatorName());
        evictStatCache();
        return toLogVO(logEntity, true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PatientMergeLogVO revert(PatientMergeRevertDTO dto) {
        CurrentUser operatorUser = UserUtils.getCurrentUser();
        if (operatorUser == null) {
            throw new BusinessException("当前用户信息不存在");
        }
        BizPatientMergeLog logEntity = bizPatientMergeLogMapper.selectById(dto.getLogId());
        if (logEntity == null) {
            throw new BusinessException("合并记录不存在");
        }
        if (!Objects.equals(logEntity.getLogStatus(), 1)) {
            throw new BusinessException("该合并记录已撤销，不能重复撤销");
        }
        BizPatient merged = bizPatientMapper.selectById(logEntity.getMergedId());
        if (merged == null) {
            throw new BusinessException("被并档案不存在，无法撤销");
        }
        if (!Objects.equals(merged.getMasterId(), logEntity.getMasterId())
                || !Objects.equals(merged.getMergeStatus(), PatientMergeStatusEnum.MERGED.getCode())) {
            throw new BusinessException("档案当前的主索引状态已被改动，不能按这条记录撤销");
        }

        // 用快照还原在册状态：原来停用的档案不能因为撤销合并就被启用
        Integer originalStatus = readIntFromJson(logEntity.getMergedSnapshot(), "status");
        // 【必须用 UpdateWrapper 显式 set null】MyBatis-Plus 的 updateById 默认策略是
        // NOT_NULL —— 只 set 非空字段。写成 merged.setMasterId(null) + updateById，
        // master_id 根本不会被写进 SQL，于是"撤销"看起来成功（返回 200、log 也标了已撤销），
        // 但库里 master_id 仍然指着主档，患者还是影子。这类静默不生效只有回读数据库才能发现。
        bizPatientMapper.update(new BizPatient(), new LambdaUpdateWrapper<BizPatient>()
                .set(BizPatient::getMasterId, null)
                .set(BizPatient::getMergeStatus, PatientMergeStatusEnum.NORMAL.getCode())
                .set(BizPatient::getMergeTime, null)
                .set(BizPatient::getStatus, originalStatus != null ? originalStatus : 1)
                .eq(BizPatient::getId, merged.getId()));

        logEntity.setLogStatus(2);
        logEntity.setRevertBy(operatorUser.getRealName());
        logEntity.setRevertTime(TimeUtil.nowSeconds());
        logEntity.setRevertReason(dto.getRevertReason().trim());
        bizPatientMergeLogMapper.updateById(logEntity);

        log.info("撤销患者档案合并 mergeNo={} merged={} 理由={}",
                logEntity.getMergeNo(), merged.getPatientNo(), dto.getRevertReason());
        evictStatCache();
        return toLogVO(logEntity, false);
    }

    // 内部工具

    @Override
    public List<Long> resolvePatientIds(Long patientId) {
        if (patientId == null) {
            return List.of();
        }
        BizPatient p = bizPatientMapper.selectById(patientId);
        if (p == null) {
            return List.of(patientId);
        }
        Long masterId = p.getMasterId() != null ? p.getMasterId() : p.getId();
        LambdaQueryWrapper<BizPatient> w = new LambdaQueryWrapper<>();
        w.and(q -> q.eq(BizPatient::getId, masterId).or().eq(BizPatient::getMasterId, masterId));
        List<BizPatient> all = bizPatientMapper.selectList(w);
        Set<Long> ids = new LinkedHashSet<>();
        ids.add(masterId);
        all.forEach(x -> ids.add(x.getId()));
        return new ArrayList<>(ids);
    }

    @Override
    public PageResult<PatientMergeLogVO> selectMergeLogPage(PatientIndexQueryDTO dto) {
        LambdaQueryWrapper<BizPatientMergeLog> w = new LambdaQueryWrapper<>();
        if (TextUtil.hasText(dto.getKeyword())) {
            String kw = dto.getKeyword().trim();
            w.and(q -> q.like(BizPatientMergeLog::getMergeNo, kw)
                    .or().like(BizPatientMergeLog::getMasterName, kw)
                    .or().like(BizPatientMergeLog::getMergedName, kw)
                    .or().like(BizPatientMergeLog::getMasterNo, kw)
                    .or().like(BizPatientMergeLog::getMergedNo, kw));
        }
        w.orderByDesc(BizPatientMergeLog::getMergeTime);
        Page<BizPatientMergeLog> page = bizPatientMergeLogMapper.selectPage(
                new Page<>(dto.getPageNum(), dto.getPageSize()), w);
        List<PatientMergeLogVO> vos = page.getRecords().stream().map(x -> toLogVO(x, true)).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), vos);
    }

    @Override
    public PatientIndexStatVO stats() {
        PatientIndexStatVO cached = statCache;
        if (cached != null && System.currentTimeMillis() - statCacheAt < STAT_CACHE_MS) {
            return cached;
        }
        // 标量子查询恒返回一行且 COUNT(*) 不会为 null，直接取值
        PatientIndexStatVO vo = patientIndexMapper.selectIndexStats();
        long total = vo.getPatientTotal();
        long strongDup = vo.getStrongDupGroups();
        long idCardMissing = vo.getIdCardMissing();

        // 唯一性：身份证重复组不超标才算过（口径见 Mapper 注释）
        vo.setUniqueRate(rate(total - strongDup, total));
        vo.setIdCardCompleteRate(rate(total - idCardMissing, total));
        // 合并动作本身也是"唯一性治理"的进展指标
        vo.setMergeActions(bizPatientMergeLogMapper.selectCount(null));
        statCache = vo;
        statCacheAt = System.currentTimeMillis();
        return vo;
    }

    @Override
    public List<PatientQualityIssueVO> qualityIssues() {
        List<PatientQualityIssueVO> cached = issueCache;
        if (cached != null && System.currentTimeMillis() - issueCacheAt < STAT_CACHE_MS) {
            return cached;
        }
        PatientQualityIssueStatVO stat = patientIndexMapper.selectQualityIssueStats();
        List<PatientQualityIssueVO> list = new ArrayList<>(4);
        // 提示文案直接取 tipOf(级别)：清单与检测页说同一句话，不各写一份
        list.add(issue("ID_CARD_DUP", "身份证号重复",
                stat.getIdCardDupGroups(), PatientMatchLevelEnum.ID_CARD.getCode(), "DUP"));
        list.add(issue("NAME_BIRTH_DUP", "姓名+性别+出生日期重复",
                stat.getNameBirthDupGroups(), PatientMatchLevelEnum.NAME_GENDER_BIRTH.getCode(), "DUP"));
        list.add(issue("PHONE_SHARED", "手机号被多人共用",
                stat.getPhoneSharedGroups(), PatientMatchLevelEnum.NAME_PHONE.getCode(), "DUP"));

        PatientQualityIssueVO missing = new PatientQualityIssueVO();
        missing.setKey("ID_CARD_MISSING");
        missing.setLabel("档案缺身份证号");
        missing.setCount(stat.getIdCardMissing() == null ? 0L : stat.getIdCardMissing());
        missing.setStrong(false);
        missing.setActionType("MISSING_IDCARD");
        missing.setHint("没有证件号就进不了「强重复」判定，也无法与医保、病案对上人；"
                + "建档/挂号时应作为必填项补采。");
        list.add(missing);
        issueCache = list;
        issueCacheAt = System.currentTimeMillis();
        return list;
    }

    private PatientQualityIssueVO issue(String key, String label, Long count, Integer level, String actionType) {
        PatientQualityIssueVO vo = new PatientQualityIssueVO();
        vo.setKey(key);
        vo.setLabel(label);
        vo.setCount(count == null ? 0L : count);
        vo.setLevel(level);
        vo.setStrong(PatientMatchRules.isStrong(level));
        vo.setHint(tipOf(level));
        vo.setActionType(actionType);
        return vo;
    }

    /**
     * 批量补齐完整度 / 数据量 / 主档信息（禁止逐条查，列表页会退化成 N+1）
     *
     * @param withDataCount 是否统计 10 张业务表的数据量。列表页传 false（那一列已不在列表上），
     *                      详情与重复检测传 true（合并时要看"数据在谁名下"）
     */
    private List<PatientIndexVO> enrich(List<BizPatient> patients, boolean withDataCount) {
        if (patients == null || patients.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> ids = patients.stream().map(BizPatient::getId).toList();
        Map<Long, Map<String, Integer>> dataMap = withDataCount ? loadDataCounts(ids) : Map.of();
        Map<Long, Integer> shadowMap = loadShadowCounts(ids);
        Map<Long, BizPatient> masterMap = loadMasters(patients);

        List<PatientIndexVO> out = new ArrayList<>(patients.size());
        for (BizPatient p : patients) {
            PatientIndexVO vo = new PatientIndexVO();
            BeanUtils.copyProperties(p, vo);
            vo.setGenderText(SysGenderEnum.getLabel(p.getGender()));

            PatientProfileFields.ProfileScore sc = PatientProfileFields.score(p);
            vo.setCompleteCount(sc.completeCount());
            vo.setTotalFieldCount(sc.totalCount());
            vo.setCompleteRate(sc.rate());
            vo.setMissingFields(sc.missingFields());

            if (withDataCount) {
                Map<String, Integer> counts = dataMap.getOrDefault(p.getId(), Map.of());
                List<PatientIndexVO.DataCountItem> items = new ArrayList<>();
                int sum = 0;
                for (Map.Entry<String, String> e : PatientDataTables.LABELS.entrySet()) {
                    int c = counts.getOrDefault(e.getKey(), 0);
                    sum += c;
                    PatientIndexVO.DataCountItem item = new PatientIndexVO.DataCountItem();
                    item.setKey(e.getKey());
                    item.setLabel(e.getValue());
                    item.setCount(c);
                    items.add(item);
                }
                vo.setDataCounts(items);
                vo.setTotalDataCount(sum);
            }

            if (p.getMasterId() != null) {
                BizPatient m = masterMap.get(p.getMasterId());
                if (m != null) {
                    vo.setMasterNo(m.getPatientNo());
                    vo.setMasterName(m.getPatientName());
                }
            }
            vo.setShadowCount(shadowMap.getOrDefault(p.getId(), 0));
            boolean shadow = isShadow(p);
            vo.setCanMerge(!shadow);
            vo.setCanBeMaster(!shadow && p.getMasterId() == null);
            out.add(vo);
        }
        return out;
    }

    private Map<Long, Map<String, Integer>> loadDataCounts(Collection<Long> ids) {
        Map<Long, Map<String, Integer>> m = new HashMap<>();
        if (ids == null || ids.isEmpty()) {
            return m;
        }
        for (PatientDataCountVO row : patientIndexMapper.countDataByPatientIds(ids)) {
            if (row.getPatientId() == null || row.getDataTable() == null) {
                continue;
            }
            long cnt = row.getCnt() == null ? 0L : row.getCnt();
            m.computeIfAbsent(row.getPatientId(), x -> new LinkedHashMap<>())
                    .put(row.getDataTable(), (int) cnt);
        }
        return m;
    }

    private Map<Long, Integer> loadShadowCounts(Collection<Long> ids) {
        Map<Long, Integer> m = new HashMap<>();
        if (ids == null || ids.isEmpty()) {
            return m;
        }
        LambdaQueryWrapper<BizPatient> w = new LambdaQueryWrapper<>();
        w.select(BizPatient::getMasterId).in(BizPatient::getMasterId, ids);
        for (BizPatient s : bizPatientMapper.selectList(w)) {
            m.merge(s.getMasterId(), 1, Integer::sum);
        }
        return m;
    }

    private Map<Long, BizPatient> loadMasters(List<BizPatient> patients) {
        Map<Long, BizPatient> m = new HashMap<>();
        List<Long> masterIds = patients.stream()
                .map(BizPatient::getMasterId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (masterIds.isEmpty()) {
            return m;
        }
        for (BizPatient p : bizPatientMapper.selectBatchIds(masterIds)) {
            m.put(p.getId(), p);
        }
        return m;
    }

    private boolean isShadow(BizPatient p) {
        return p != null && Objects.equals(p.getMergeStatus(), PatientMergeStatusEnum.MERGED.getCode());
    }

    /**
     * 合并时可选把被并档的字段补进主档空位；返回补了哪些字段（中文名）
     */
    private List<String> fillBlankFields(BizPatient master, BizPatient merged) {
        List<String> filled = new ArrayList<>();
        if (!TextUtil.hasText(master.getIdCard()) && TextUtil.hasText(merged.getIdCard())) {
            master.setIdCard(merged.getIdCard());
            filled.add("身份证号");
        }
        if (!TextUtil.hasText(master.getPhone()) && TextUtil.hasText(merged.getPhone())) {
            master.setPhone(merged.getPhone());
            filled.add("手机号");
        }
        if (master.getBirthDate() == null && merged.getBirthDate() != null) {
            master.setBirthDate(merged.getBirthDate());
            filled.add("出生日期");
        }
        if (!TextUtil.hasText(master.getAddress()) && TextUtil.hasText(merged.getAddress())) {
            master.setAddress(merged.getAddress());
            filled.add("家庭住址");
        }
        if (!TextUtil.hasText(master.getAllergyHistory()) && TextUtil.hasText(merged.getAllergyHistory())) {
            master.setAllergyHistory(merged.getAllergyHistory());
            filled.add("过敏史");
        }
        if (!TextUtil.hasText(master.getMedicalHistory()) && TextUtil.hasText(merged.getMedicalHistory())) {
            master.setMedicalHistory(merged.getMedicalHistory());
            filled.add("既往病史");
        }
        if (!TextUtil.hasText(master.getBloodType()) && TextUtil.hasText(merged.getBloodType())) {
            master.setBloodType(merged.getBloodType());
            filled.add("血型");
        }
        if (!TextUtil.hasText(master.getMedicalInsuranceType()) && TextUtil.hasText(merged.getMedicalInsuranceType())) {
            master.setMedicalInsuranceType(merged.getMedicalInsuranceType());
            filled.add("医保类型");
        }
        return filled;
    }

    /**
     * 档案关键字段快照（撤销时靠它还原，不靠猜）
     */
    private PatientMergeSnapshotVO snapshot(BizPatient p) {
        PatientMergeSnapshotVO vo = new PatientMergeSnapshotVO();
        vo.setId(p.getId());
        vo.setPatientNo(p.getPatientNo());
        vo.setPatientName(p.getPatientName());
        vo.setGender(p.getGender());
        vo.setBirthDate(p.getBirthDate());
        vo.setIdCard(p.getIdCard());
        vo.setPhone(p.getPhone());
        vo.setStatus(p.getStatus());
        vo.setMergeStatus(p.getMergeStatus());
        return vo;
    }

    private String nextMergeNo() {
        return redisSequenceService.generatePatientMergeNo();
    }

    private PatientMergeLogVO toLogVO(BizPatientMergeLog e, boolean computeCanRevert) {
        PatientMergeLogVO vo = new PatientMergeLogVO();
        BeanUtils.copyProperties(e, vo);
        vo.setMatchTypeText(PatientMatchLevelEnum.getLabel(e.getMatchType()));
        vo.setLogStatusText(Objects.equals(e.getLogStatus(), 1) ? "已合并" : "已撤销");
        if (computeCanRevert) {
            fillCanRevert(e, vo);
        } else {
            vo.setCanRevert(false);
        }
        return vo;
    }

    private void fillCanRevert(BizPatientMergeLog e, PatientMergeLogVO vo) {
        if (!Objects.equals(e.getLogStatus(), 1)) {
            vo.setCanRevert(false);
            return;
        }
        BizPatient merged = bizPatientMapper.selectById(e.getMergedId());
        vo.setCanRevert(merged != null
                && Objects.equals(merged.getMasterId(), e.getMasterId())
                && Objects.equals(merged.getMergeStatus(), PatientMergeStatusEnum.MERGED.getCode()));
    }

    private Integer readIntFromJson(String json, String field) {
        if (!TextUtil.hasText(json)) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(json).get(field);
            return node == null || node.isNull() ? null : node.asInt();
        } catch (Exception ex) {
            log.warn("解析档案快照失败，撤销时将使用默认在册状态。json={}", json, ex);
            return null;
        }
    }

    private String toJson(Object o) {
        try {
            if (o instanceof Map<?, ?> map) {
                ObjectNode node = objectMapper.createObjectNode();
                map.forEach((k, v) -> node.set(String.valueOf(k), objectMapper.valueToTree(v)));
                return objectMapper.writeValueAsString(node);
            }
            return objectMapper.writeValueAsString(o);
        } catch (Exception ex) {
            throw new BusinessException("生成审计快照失败，已中止操作（审计不完整不允许落库）");
        }
    }

    @Override
    public PatientIndexDictVO dict() {
        List<PatientMatchLevelSelectListVO> levels = new ArrayList<>();
        for (int code : new int[]{PatientMatchLevelEnum.ID_CARD.getCode(), PatientMatchLevelEnum.NAME_GENDER_BIRTH.getCode(),
                PatientMatchLevelEnum.NAME_PHONE.getCode(), PatientMatchLevelEnum.MANUAL.getCode()}) {
            PatientMatchLevelSelectListVO item = new PatientMatchLevelSelectListVO();
            item.setCode(code);
            item.setText(PatientMatchLevelEnum.getLabel(code));
            item.setStrong(PatientMatchRules.isStrong(code));
            item.setMinReasonLength(PatientMatchRules.minReasonLength(code));
            levels.add(item);
        }
        PatientIndexDictVO vo = new PatientIndexDictVO();
        vo.setMatchLevels(levels);
        vo.setProfileFields(PatientProfileFields.FIELDS);
        return vo;
    }
}
