package com.his.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.enums.IcdCodeKindEnum;
import com.his.common.enums.IcdStdRelationEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.common.utils.UserUtils;
import com.his.platform.dto.IcdLedgerPageQueryDTO;
import com.his.platform.dto.IcdMappingImportDTO;
import com.his.platform.dto.IcdMappingPageQueryDTO;
import com.his.platform.dto.IcdMappingPendingPageQueryDTO;
import com.his.platform.dto.IcdMappingUpsertDTO;
import com.his.platform.entity.SysIcd10;
import com.his.platform.entity.SysIcd9cm3;
import com.his.platform.entity.SysIcdMapping;
import com.his.platform.mapper.SysIcd10Mapper;
import com.his.platform.mapper.SysIcd9cm3Mapper;
import com.his.platform.mapper.SysIcdMappingMapper;
import com.his.platform.service.IcdStdMappingService;
import com.his.platform.vo.IcdCoverageVO;
import com.his.platform.vo.IcdLedgerVO;
import com.his.platform.vo.IcdMappingImportVO;
import com.his.platform.vo.IcdMappingListVO;
import com.his.platform.vo.IcdMappingPendingVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * ICD 医保贯标对照服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IcdStdMappingServiceImpl extends ServiceImpl<SysIcdMappingMapper, SysIcdMapping>
        implements IcdStdMappingService {

    /**
     * 解析缓存时长。对照是人工核对结果，变更频率低；报盘时会逐条调，必须缓存。
     *
     * <p>取 30 分钟：整表 3.7 万条映射装一次 1s（SQL 207ms + 建 Map），5 分钟一过期就是每 5 分钟卡一个请求。
     * 新增/删除对照都会走 {@link #refreshCache()} 主动失效，这个 TTL 只是兜底，不怕改完看不到。
     */
    private static final long CACHE_TTL_MS = 1_800_000L;

    private final SysIcd10Mapper sysIcd10Mapper;
    private final SysIcd9cm3Mapper sysIcd9cm3Mapper;

    private final AtomicLong cachedAt = new AtomicLong(0L);

    /**
     * key = srcKind|srcCode，value = 该临床码已核对的全部对照行
     */
    private volatile Map<String, List<SysIcdMapping>> cachedMapping;

    /**
     * 覆盖率统计缓存（全表扫 60 万行级 join，不能每次开页都算）
     */
    private volatile List<IcdCoverageVO> cachedCoverage;

    private final AtomicLong coverageAt = new AtomicLong(0L);

    @Override
    public IPage<IcdMappingListVO> listPage(IcdMappingPageQueryDTO query) {
        String keyword = TextUtil.hasText(query.getKeyword()) ? query.getKeyword().trim() : null;
        LambdaQueryWrapper<SysIcdMapping> wrapper = new LambdaQueryWrapper<SysIcdMapping>()
                .eq(query.getSrcKind() != null, SysIcdMapping::getSrcKind, query.getSrcKind())
                .eq(query.getRelation() != null, SysIcdMapping::getRelation, query.getRelation())
                .eq(query.getVerified() != null, SysIcdMapping::getVerified, query.getVerified())
                .and(keyword != null, w -> w.like(SysIcdMapping::getSrcCode, keyword)
                        .or().like(SysIcdMapping::getSrcName, keyword)
                        .or().like(SysIcdMapping::getYbCode, keyword))
                // 分页补唯一二级键：同一临床码可能多行（一对多），只按主键排会跨页重复
                .orderByAsc(SysIcdMapping::getSrcKind)
                .orderByAsc(SysIcdMapping::getSrcCode)
                .orderByAsc(SysIcdMapping::getYbCode);
        return page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper).convert(this::toListVo);
    }

    @Override
    public IPage<IcdMappingPendingVO> pendingPage(IcdMappingPendingPageQueryDTO query) {
        IcdMappingPendingPageQueryDTO q = new IcdMappingPendingPageQueryDTO();
        q.setSrcKind(query.getSrcKind());
        q.setKeyword(TextUtil.hasText(query.getKeyword()) ? query.getKeyword().trim() : null);
        IPage<IcdMappingPendingVO> page = baseMapper.selectPending(
                new Page<>(query.getPageNum(), query.getPageSize()), q);
        page.getRecords().forEach(row -> row.setSrcKindText(IcdCodeKindEnum.getLabel(row.getSrcKind())));
        return page;
    }

    @Override
    public IPage<IcdLedgerVO> ledgerPage(IcdLedgerPageQueryDTO query) {
        IcdLedgerPageQueryDTO q = new IcdLedgerPageQueryDTO();
        q.setSrcKind(query.getSrcKind());
        q.setKeyword(TextUtil.hasText(query.getKeyword()) ? query.getKeyword().trim() : null);
        // 编码与名称分两条路走：编码写成前缀 LIKE 'kw%' 才吃得到码索引，
        // 混成 (码 LIKE '%kw%' OR 名 LIKE '%kw%') 会让每次搜索都退化成全表扫（6 万行实测 2.9s）
        if (q.getKeyword() != null && q.getKeyword().matches("[A-Za-z0-9.*+\\-]{1,20}")) {
            q.setCodePrefix(q.getKeyword());
            q.setKeyword(null);
        }
        q.setOnlyUnmapped(query.getOnlyUnmapped());
        Page<IcdLedgerVO> page = new Page<>(query.getPageNum(), query.getPageSize());
        // 「只看未对照」不带关键字时，总数恰好等于覆盖率里的未维护数：
        // 直接用它当 total，省掉一次 6 万行 × 4 万行的 NOT EXISTS 全表 count（实测 4 秒）
        boolean skipCount = Boolean.TRUE.equals(q.getOnlyUnmapped())
                && q.getKeyword() == null && q.getCodePrefix() == null;
        if (skipCount) {
            int unmapped = coverage().stream()
                    .filter(v -> v.getSrcKind().equals(query.getSrcKind()))
                    .map(v -> v.getUnmapped() == null ? 0 : v.getUnmapped())
                    .findFirst().orElse(0);
            page.setSearchCount(false);
            page.setTotal(unmapped);
        }
        IPage<IcdLedgerVO> result = IcdCodeKindEnum.OPERATION.getCode() == query.getSrcKind()
                ? baseMapper.selectOperLedger(page, q)
                : baseMapper.selectDiagLedger(page, q);
        for (IcdLedgerVO row : result.getRecords()) {
            row.setSrcKind(query.getSrcKind());
            row.setRelationText(row.getRelation() == null ? null : IcdStdRelationEnum.getLabel(row.getRelation()));
            row.setVerifiedText(row.getMappingId() == null ? "未维护"
                    : (row.getVerified() != null && row.getVerified() == 1 ? "已核对" : "候选待核"));
        }
        return result;
    }

    @Override
    public List<IcdCoverageVO> coverage() {
        // 全表统计不随点击变化，缓存 60 秒；对照表一改动（upsert/删除/导入）就 refreshCache 作废
        List<IcdCoverageVO> cached = cachedCoverage;
        if (cached != null && System.currentTimeMillis() - coverageAt.get() < CACHE_TTL_MS) {
            return cached;
        }
        IcdCoverageVO diag = baseMapper.selectDiagCoverage();
        IcdCoverageVO oper = baseMapper.selectOperCoverage();
        diag.setSrcKind(IcdCodeKindEnum.DIAGNOSIS.getCode());
        oper.setSrcKind(IcdCodeKindEnum.OPERATION.getCode());
        for (IcdCoverageVO vo : Arrays.asList(diag, oper)) {
            int total = vo.getTotal() == null ? 0 : vo.getTotal();
            int mapped = vo.getMapped() == null ? 0 : vo.getMapped();
            int pending = vo.getPending() == null ? 0 : vo.getPending();
            vo.setTotal(total);
            vo.setMapped(mapped);
            vo.setPending(pending);
            // 三个数必须自洽：未维护 = 总数 - 可报盘 - 候选待核
            vo.setUnmapped(Math.max(0, total - mapped - pending));
        }
        List<IcdCoverageVO> result = Arrays.asList(diag, oper);
        cachedCoverage = result;
        coverageAt.set(System.currentTimeMillis());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long upsert(IcdMappingUpsertDTO dto) {
        String srcCode = dto.getSrcCode().trim();
        String ybCode = TextUtil.hasText(dto.getYbCode()) ? dto.getYbCode().trim() : null;
        boolean noMatch = IcdStdRelationEnum.NO_MATCH.getCode() == dto.getRelation();

        // 无对应码是「这条临床码无处可换」的结论，挂了医保码就自相矛盾
        if (noMatch && ybCode != null) {
            throw new BusinessException("对照关系为「无对应码」时不能填医保码");
        }
        if (!noMatch && ybCode == null) {
            throw new BusinessException("对照关系为「一对一/一对多」时必须填医保码");
        }

        SysIcdMapping entity;
        if (dto.getId() == null) {
            entity = new SysIcdMapping();
            entity.setSrcKind(dto.getSrcKind());
            entity.setSrcCode(srcCode);
        } else {
            entity = getById(dto.getId());
            if (entity == null) {
                throw new BusinessException("对照记录不存在");
            }
            entity.setSrcKind(dto.getSrcKind());
            entity.setSrcCode(srcCode);
        }
        assertNotDuplicated(dto.getSrcKind(), srcCode, ybCode, dto.getId());

        entity.setYbCode(ybCode);
        entity.setRelation(dto.getRelation());
        // 人工录入默认视为已核对；批量导入的候选走 verified=0 单独落库
        entity.setVerified(dto.getVerified() == null ? 1 : dto.getVerified());
        if (entity.getVerified() == 1) {
            entity.setVerifyTime(LocalDateTime.now());
            // 核对人留痕：详情页要能答「这条对照是谁认下来的」
            entity.setVerifier(UserUtils.getCurrentUser().getRealName());
        }
        entity.setSrcName(lookupCodeName(dto.getSrcKind(), srcCode));
        entity.setYbName(ybCode == null ? null : lookupCodeName(dto.getSrcKind(), ybCode));
        entity.setRemark(TextUtil.hasText(dto.getRemark()) ? dto.getRemark().trim() : null);
        saveOrUpdate(entity);
        refreshCache();
        return entity.getId();
    }

    @Override
    public void deleteById(Long id) {
        SysIcdMapping entity = getById(id);
        if (entity == null) {
            throw new BusinessException("对照记录不存在");
        }
        baseMapper.purgeById(id);
        refreshCache();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IcdMappingImportVO importMapping(IcdMappingImportDTO dto) {
        int srcKind = dto.getSrcKind();
        int defaultRelation = dto.getRelationDefault() == null
                ? IcdStdRelationEnum.ONE_TO_ONE.getCode() : dto.getRelationDefault();
        IcdMappingImportVO result = new IcdMappingImportVO();

        // 解析：逗号或制表符分隔，首行若像表头就跳过；同一 (临床码,医保码) 在文件里重复以最后一行为准
        Map<String, String[]> parsed = new LinkedHashMap<>();
        List<String> badLines = new ArrayList<>();
        int skipped = 0;
        String[] lines = dto.getContent().split("\\r?\\n");
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] cols = line.split("[,\\t]");
            String srcCode = cols.length > 0 ? cols[0].trim() : "";
            String ybCode = cols.length > 1 ? cols[1].trim() : "";
            if (i == 0 && !srcCode.matches(".*\\d.*")) {
                // 表头：首列不含数字（码必然含数字）就跳过，不占统计
                continue;
            }
            if (srcCode.isEmpty() || ybCode.isEmpty()) {
                skipped++;
                continue;
            }
            String relationText = cols.length > 2 ? cols[2].trim() : "";
            int relation = defaultRelation;
            if (relationText.matches("[123]")) {
                relation = Integer.parseInt(relationText);
            } else if (!relationText.isEmpty()) {
                badLines.add("第 " + (i + 1) + " 行对照关系「" + relationText + "」不是 1/2/3，按默认处理");
            }
            parsed.put(srcCode.toUpperCase() + "|" + ybCode.toUpperCase(), new String[]{srcCode, ybCode, String.valueOf(relation)});
        }
        if (parsed.isEmpty()) {
            throw new BusinessException("没有解析到有效数据行，格式应为每行「临床码,医保码[,关系]」");
        }

        // 码表核对：不在码表里的临床码单独回给编码员，不阻断整批
        List<String> srcCodes = parsed.values().stream().map(c -> c[0]).distinct().collect(Collectors.toList());
        Map<String, String> codeName = new HashMap<>(Math.max(16, srcCodes.size()));
        for (int from = 0; from < srcCodes.size(); from += 500) {
            List<String> chunk = srcCodes.subList(from, Math.min(from + 500, srcCodes.size()));
            if (IcdCodeKindEnum.DIAGNOSIS.getCode() == srcKind) {
                for (SysIcd10 row : sysIcd10Mapper.selectList(new LambdaQueryWrapper<SysIcd10>()
                        .select(SysIcd10::getIcdCode, SysIcd10::getIcdName).in(SysIcd10::getIcdCode, chunk))) {
                    codeName.put(row.getIcdCode().toUpperCase(), row.getIcdName());
                }
            } else {
                for (SysIcd9cm3 row : sysIcd9cm3Mapper.selectList(new LambdaQueryWrapper<SysIcd9cm3>()
                        .select(SysIcd9cm3::getOpCode, SysIcd9cm3::getOpName).in(SysIcd9cm3::getOpCode, chunk))) {
                    codeName.put(row.getOpCode().toUpperCase(), row.getOpName());
                }
            }
        }
        List<String> unknown = srcCodes.stream().filter(c -> !codeName.containsKey(c.toUpperCase())).collect(Collectors.toList());

        // 已存在的对照按 (临床码,医保码) 取出来做覆盖更新，避免唯一键冲突
        Map<String, SysIcdMapping> existing = new HashMap<>(Math.max(16, parsed.size()));
        List<String> knownCodes = srcCodes.stream().filter(c -> codeName.containsKey(c.toUpperCase())).collect(Collectors.toList());
        for (int from = 0; from < knownCodes.size(); from += 500) {
            List<String> chunk = knownCodes.subList(from, Math.min(from + 500, knownCodes.size()));
            for (SysIcdMapping row : baseMapper.selectList(new LambdaQueryWrapper<SysIcdMapping>()
                    .eq(SysIcdMapping::getSrcKind, srcKind).in(SysIcdMapping::getSrcCode, chunk))) {
                existing.put(row.getSrcCode().toUpperCase() + "|" + row.getYbCode().toUpperCase(), row);
            }
        }

        String operator = UserUtils.getCurrentUser().getRealName();
        LocalDateTime now = LocalDateTime.now();
        List<SysIcdMapping> inserts = new ArrayList<>();
        List<SysIcdMapping> updates = new ArrayList<>();
        for (String[] cols : parsed.values()) {
            String srcCode = cols[0];
            String ybCode = cols[1];
            String name = codeName.get(srcCode.toUpperCase());
            if (name == null) {
                continue;
            }
            SysIcdMapping row = existing.get(srcCode.toUpperCase() + "|" + ybCode.toUpperCase());
            boolean isNew = row == null;
            if (isNew) {
                row = new SysIcdMapping();
                row.setSrcKind(srcKind);
                row.setSrcCode(srcCode);
                row.setYbCode(ybCode);
            }
            row.setSrcName(name);
            row.setYbName(lookupCodeName(srcKind, ybCode));
            row.setRelation(Integer.parseInt(cols[2]));
            row.setVerified(1);
            row.setVerifyTime(now);
            row.setVerifier(operator);
            row.setRemark("批量导入");
            (isNew ? inserts : updates).add(row);
        }
        if (!inserts.isEmpty()) {
            saveBatch(inserts, 500);
        }
        if (!updates.isEmpty()) {
            updateBatchById(updates, 500);
        }
        refreshCache();

        result.setTotal(parsed.size());
        result.setInserted(inserts.size());
        result.setUpdated(updates.size());
        result.setSkipped(skipped);
        result.setUnknownCount(unknown.size());
        result.setUnknownCodes(unknown.stream().limit(50).collect(Collectors.toList()));
        result.setBadLines(badLines.stream().limit(20).collect(Collectors.toList()));
        return result;
    }

    @Override
    public List<SysIcdMapping> resolve(Integer srcKind, String srcCode) {
        if (srcKind == null || !TextUtil.hasText(srcCode)) {
            return Collections.emptyList();
        }
        Map<String, List<SysIcdMapping>> local = cachedMapping;
        if (local == null || System.currentTimeMillis() - cachedAt.get() > CACHE_TTL_MS) {
            synchronized (this) {
                if (cachedMapping == null || System.currentTimeMillis() - cachedAt.get() > CACHE_TTL_MS) {
                    cachedMapping = load();
                    cachedAt.set(System.currentTimeMillis());
                }
                local = cachedMapping;
            }
        }
        return local.getOrDefault(key(srcKind, srcCode.trim().toUpperCase()), Collections.emptyList());
    }

    @Override
    public void refreshCache() {
        cachedAt.set(0L);
        // 覆盖率跟着对照表走：录一条、删一条都必须让顶部那行数字立刻变
        cachedCoverage = null;
        coverageAt.set(0L);
    }

    private Map<String, List<SysIcdMapping>> load() {
        try {
            List<SysIcdMapping> all = baseMapper.selectAllVerified();
            Map<String, List<SysIcdMapping>> result = new HashMap<>(Math.max(16, all.size()));
            for (SysIcdMapping row : all) {
                if (!TextUtil.hasText(row.getSrcCode())) {
                    continue;
                }
                result.computeIfAbsent(key(row.getSrcKind(), row.getSrcCode().trim().toUpperCase()),
                        k -> new java.util.ArrayList<>()).add(row);
            }
            return result;
        } catch (Exception ex) {
            // 读失败返回空表而不是抛出：报盘链路上的调用方会把「空」判成未维护并拦截，
            // 语义安全（宁可拦住，不可放行），同时留日志便于排查建表是否漏执行
            log.error("[ICD对照] 加载 sys_icd_mapping 失败，本次按「未维护」处理", ex);
            return Collections.emptyMap();
        }
    }

    private String key(Integer srcKind, String srcCode) {
        return srcKind + "|" + srcCode;
    }

    /**
     * 码名称快照：诊断查 sys_icd10，手术查 sys_icd9cm3。查不到留 null（不阻断保存，
     * 码表可能尚未导入该码，但对照本身仍然成立）。
     */
    private String lookupCodeName(Integer srcKind, String code) {
        if (srcKind == null || !TextUtil.hasText(code)) {
            return null;
        }
        if (IcdCodeKindEnum.DIAGNOSIS.getCode() == srcKind) {
            List<SysIcd10> rows = sysIcd10Mapper.selectList(new LambdaQueryWrapper<SysIcd10>()
                    .eq(SysIcd10::getIcdCode, code).orderByAsc(SysIcd10::getId).last("LIMIT 1"));
            return rows.isEmpty() ? null : rows.get(0).getIcdName();
        }
        List<SysIcd9cm3> rows = sysIcd9cm3Mapper.selectList(new LambdaQueryWrapper<SysIcd9cm3>()
                .eq(SysIcd9cm3::getOpCode, code).last("LIMIT 1"));
        return rows.isEmpty() ? null : rows.get(0).getOpName();
    }

    private void assertNotDuplicated(Integer srcKind, String srcCode, String ybCode, Long id) {
        String yb = ybCode == null ? "" : ybCode;
        List<SysIcdMapping> exists = baseMapper.selectList(new LambdaQueryWrapper<SysIcdMapping>()
                .eq(SysIcdMapping::getSrcKind, srcKind)
                .eq(SysIcdMapping::getSrcCode, srcCode)
                .eq(SysIcdMapping::getYbCode, yb)
                .ne(id != null, SysIcdMapping::getId, id)
                .last("LIMIT 1"));
        if (!exists.isEmpty()) {
            throw new BusinessException("该临床码与医保码的对照已存在");
        }
    }

    private IcdMappingListVO toListVo(SysIcdMapping row) {
        IcdMappingListVO vo = new IcdMappingListVO();
        vo.setId(row.getId());
        vo.setSrcKind(row.getSrcKind());
        vo.setSrcKindText(IcdCodeKindEnum.getLabel(row.getSrcKind()));
        vo.setSrcCode(row.getSrcCode());
        vo.setSrcName(row.getSrcName());
        vo.setYbCode(row.getYbCode());
        vo.setYbName(row.getYbName());
        vo.setRelation(row.getRelation());
        vo.setRelationText(IcdStdRelationEnum.getLabel(row.getRelation()));
        vo.setVerified(row.getVerified());
        vo.setVerifiedText(row.getVerified() != null && row.getVerified() == 1 ? "已核对" : "候选待核");
        vo.setVerifier(row.getVerifier());
        vo.setVerifyTime(row.getVerifyTime());
        vo.setRemark(row.getRemark());
        return vo;
    }
}
