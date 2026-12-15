package com.his.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.enums.EnableStatusEnum;
import com.his.common.enums.IcdCodeStdEnum;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.platform.dto.Icd10PageQueryDTO;
import com.his.platform.dto.Icd10PredictDTO;
import com.his.platform.dto.Icd10UpsertDTO;
import com.his.platform.entity.SysIcd10;
import com.his.platform.mapper.SysIcd10Mapper;
import com.his.platform.service.Icd10Service;
import com.his.platform.vo.Icd10ListVO;
import com.his.platform.vo.Icd10PredictVO;
import com.his.platform.vo.SysIcd10SelectListVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class Icd10ServiceImpl extends ServiceImpl<SysIcd10Mapper, SysIcd10> implements Icd10Service {

    /**
     * 精确/前缀命中池上限。这一池是"高置信"的（比如输入「肺炎」时名称以肺炎开头的 31 条），
     * 必须先捞进来，否则宽池按任意顺序截断会把正确编码挤掉。
     */
    private static final int PREFIX_POOL_LIMIT = 300;

    /**
     * 包含命中池上限。用来兜住"输入的是名称片段、但不在开头"的情况
     * （比如输入「并发肺炎」）。上限存在的意义是避免输入单个高频字（如「病」）
     * 时把几万行全拉进内存。
     */
    private static final int CONTAINS_POOL_LIMIT = 600;

    /**
     * 码表缓存时长。ICD 是低频变更的主数据，5 分钟足够，
     * 也避免每次智能预测都全表扫一遍。
     */
    private static final long CACHE_TTL_MS = 300_000L;

    private final SysIcd10Mapper sysIcd10Mapper;
    private final AtomicLong cachedAt = new AtomicLong(0L);
    private volatile List<SysIcd10> cachedCodes;

    // 检索

    @Override
    public List<SysIcd10> search(String keyword, int limit) {
        int size = limit <= 0 ? 20 : limit;
        if (!TextUtil.hasText(keyword)) {
            // 空关键字：按维护顺序给前若干条（与历史行为一致，不按字典序乱跳）
            List<SysIcd10> all = activeCodes();
            return all.size() > size ? new ArrayList<>(all.subList(0, size)) : all;
        }

        String kw = keyword.trim();
        Map<Long, SysIcd10> pool = new LinkedHashMap<>();

        // ① 高置信池：编码/名称精确或以关键词开头
        LambdaQueryWrapper<SysIcd10> prefixWrapper = new LambdaQueryWrapper<>();
        prefixWrapper.eq(SysIcd10::getStatus, 1)
                .and(w -> w.eq(SysIcd10::getIcdCode, kw)
                        .or().likeRight(SysIcd10::getIcdCode, kw)
                        .or().eq(SysIcd10::getIcdName, kw)
                        .or().likeRight(SysIcd10::getIcdName, kw))
                .last("LIMIT " + PREFIX_POOL_LIMIT);
        for (SysIcd10 code : safeSelect(prefixWrapper)) {
            pool.put(code.getId(), code);
        }

        // ② 宽池：包含命中（补「并发肺炎」这类不在开头的片段）
        LambdaQueryWrapper<SysIcd10> containsWrapper = new LambdaQueryWrapper<>();
        containsWrapper.eq(SysIcd10::getStatus, 1)
                .and(w -> w.like(SysIcd10::getIcdCode, kw)
                        .or().like(SysIcd10::getIcdName, kw))
                .last("LIMIT " + CONTAINS_POOL_LIMIT);
        for (SysIcd10 code : safeSelect(containsWrapper)) {
            pool.putIfAbsent(code.getId(), code);
        }

        List<SysIcd10> ranked = new ArrayList<>(pool.values());
        ranked.sort(relevanceComparator(kw));
        return ranked.size() > size ? new ArrayList<>(ranked.subList(0, size)) : ranked;
    }

    @Override
    public List<SysIcd10SelectListVO> selectOptions(String keyword, int limit) {
        return search(keyword, limit).stream().map(code -> {
            SysIcd10SelectListVO vo = new SysIcd10SelectListVO();
            BeanUtils.copyProperties(code, vo);
            return vo;
        }).collect(Collectors.toList());
    }

    // 码表维护（编码字典页）

    @Override
    public IPage<Icd10ListVO> listPage(Icd10PageQueryDTO query) {
        String keyword = TextUtil.hasText(query.getKeyword()) ? query.getKeyword().trim() : null;
        LambdaQueryWrapper<SysIcd10> wrapper = new LambdaQueryWrapper<SysIcd10>()
                .eq(query.getStatus() != null, SysIcd10::getStatus, query.getStatus())
                .eq(query.getCodeStd() != null, SysIcd10::getCodeStd, query.getCodeStd())
                .and(keyword != null, w -> w.like(SysIcd10::getIcdCode, keyword)
                        .or().like(SysIcd10::getIcdName, keyword)
                        .or().like(SysIcd10::getIcdCategory, keyword))
                // 分页必须补唯一二级键：同一 sort_order 的行翻页时会在两页重复出现
                .orderByAsc(SysIcd10::getSortOrder)
                .orderByAsc(SysIcd10::getIcdCode);
        return page(new Page<>(query.getPageNum(), query.getPageSize()), wrapper).convert(this::toListVo);
    }

    @Override
    public Long upsert(Icd10UpsertDTO dto) {
        String icdCode = dto.getIcdCode().trim();
        String icdName = dto.getIcdName().trim();
        assertCodeNotDuplicated(icdCode, dto.getId());

        SysIcd10 entity;
        if (dto.getId() == null) {
            entity = new SysIcd10();
            entity.setIcdCode(icdCode);
            entity.setCodeStd(dto.getCodeStd() == null ? IcdCodeStdEnum.LEGACY.getCode() : dto.getCodeStd());
            entity.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
            entity.setStatus(dto.getStatus() == null ? EnableStatusEnum.ENABLED.getCode() : dto.getStatus());
        } else {
            entity = getById(dto.getId());
            if (entity == null) {
                throw new BusinessException("ICD 编码不存在");
            }
            entity.setIcdCode(icdCode);
            if (dto.getCodeStd() != null) {
                entity.setCodeStd(dto.getCodeStd());
            }
            if (dto.getSortOrder() != null) {
                entity.setSortOrder(dto.getSortOrder());
            }
            if (dto.getStatus() != null) {
                entity.setStatus(dto.getStatus());
            }
        }
        entity.setIcdName(icdName);
        entity.setIcdCategory(TextUtil.hasText(dto.getIcdCategory()) ? dto.getIcdCategory().trim() : null);
        entity.setRemark(trimRemark(dto.getRemark()));
        saveOrUpdate(entity);
        // 预测/下拉走 activeCodes 的 TTL 缓存，改完不刷当天选不到新码
        refreshCache();
        return entity.getId();
    }

    @Override
    public void deleteById(Long id) {
        SysIcd10 entity = getById(id);
        if (entity == null) {
            throw new BusinessException("ICD 编码不存在");
        }
        // 逻辑删：诊断历史行按快照名称渲染，不需要物理清行
        removeById(id);
        refreshCache();
    }

    /**
     * 同一编码只留一条：下拉与病案首页按编码回查名称，重复码会出现两个不同病名
     */
    private void assertCodeNotDuplicated(String icdCode, Long excludeId) {
        Long hits = baseMapper.selectCount(new LambdaQueryWrapper<SysIcd10>()
                .eq(SysIcd10::getIcdCode, icdCode)
                .ne(excludeId != null, SysIcd10::getId, excludeId));
        if (hits != null && hits > 0) {
            throw new BusinessException("该 ICD 编码已存在，请换一个编码");
        }
    }

    private String trimRemark(String remark) {
        if (remark == null) {
            return null;
        }
        String trimmed = remark.trim();
        return trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed;
    }

    private Icd10ListVO toListVo(SysIcd10 row) {
        Icd10ListVO vo = new Icd10ListVO();
        vo.setId(row.getId());
        vo.setIcdCode(row.getIcdCode());
        vo.setIcdName(row.getIcdName());
        vo.setIcdCategory(row.getIcdCategory());
        vo.setCodeStd(row.getCodeStd());
        vo.setCodeStdText(IcdCodeStdEnum.getLabel(row.getCodeStd()));
        vo.setSortOrder(row.getSortOrder());
        vo.setStatus(row.getStatus());
        vo.setStatusText(EnableStatusEnum.getLabel(row.getStatus()));
        vo.setRemark(row.getRemark());
        vo.setUpdateTime(row.getUpdateTime());
        return vo;
    }

    /**
     * 相关性排序：命中位置越"确定"越靠前，其次名称越短越靠前（越贴近检索词本身），
     * 最后按维护顺序 sort_order、编码字典序兜底保证稳定。
     */
    private Comparator<SysIcd10> relevanceComparator(String keyword) {
        String kw = keyword.toLowerCase();
        return Comparator
                .comparingInt((SysIcd10 code) -> relevanceRank(code, kw))
                .thenComparingInt(code -> nameLength(code))
                .thenComparingInt(code -> code.getSortOrder() == null ? Integer.MAX_VALUE : code.getSortOrder())
                .thenComparing(code -> code.getIcdCode() == null ? "" : code.getIcdCode());
    }

    /**
     * 命中档位，数字越小越靠前：
     * 0 名称全等 &gt; 1 编码全等 &gt; 2 名称前缀 &gt; 3 编码前缀 &gt; 4 名称包含 &gt; 5 编码包含
     */
    private int relevanceRank(SysIcd10 code, String kwLower) {
        String name = code.getIcdName() == null ? "" : code.getIcdName().toLowerCase();
        String icdCode = code.getIcdCode() == null ? "" : code.getIcdCode().toLowerCase();
        if (name.equals(kwLower)) {
            return 0;
        }
        if (icdCode.equals(kwLower)) {
            return 1;
        }
        if (name.startsWith(kwLower)) {
            return 2;
        }
        if (icdCode.startsWith(kwLower)) {
            return 3;
        }
        if (name.contains(kwLower)) {
            return 4;
        }
        return 5;
    }

    private int nameLength(SysIcd10 code) {
        return code.getIcdName() == null ? Integer.MAX_VALUE : code.getIcdName().length();
    }

    private List<SysIcd10> safeSelect(LambdaQueryWrapper<SysIcd10> wrapper) {
        try {
            List<SysIcd10> list = sysIcd10Mapper.selectList(wrapper);
            return list == null ? List.of() : list;
        } catch (Exception ex) {
            log.error("[ICD] 检索 sys_icd10 失败，本次返回空结果", ex);
            return List.of();
        }
    }

    // 缓存

    @Override
    public List<SysIcd10> activeCodes() {
        long now = System.currentTimeMillis();
        List<SysIcd10> local = cachedCodes;
        if (local != null && now - cachedAt.get() <= CACHE_TTL_MS) {
            return local;
        }
        synchronized (this) {
            if (cachedCodes == null || now - cachedAt.get() > CACHE_TTL_MS) {
                cachedCodes = load();
                cachedAt.set(now);
            }
            return cachedCodes;
        }
    }

    @Override
    public void refreshCache() {
        cachedAt.set(0L);
    }

    private List<SysIcd10> load() {
        try {
            List<SysIcd10> list = sysIcd10Mapper.selectList(new LambdaQueryWrapper<SysIcd10>()
                    .eq(SysIcd10::getStatus, 1)
                    .orderByAsc(SysIcd10::getSortOrder)
                    .orderByAsc(SysIcd10::getIcdCode));
            return list == null ? List.of() : list;
        } catch (Exception ex) {
            log.error("[ICD] 加载 sys_icd10 失败，缓存返回空集合", ex);
            return List.of();
        }
    }

    // 规则版推荐（原 Icd10Controller 逻辑原样下沉，行为不变）

    @Override
    public List<Icd10PredictVO> predict(Icd10PredictDTO predictDTO) {
        String chiefComplaint = predictDTO.getChiefComplaint() != null ? predictDTO.getChiefComplaint() : "";
        String presentIllness = predictDTO.getPresentIllness() != null ? predictDTO.getPresentIllness() : "";
        String specialistExam = predictDTO.getSpecialistExam() != null ? predictDTO.getSpecialistExam() : "";
        String diagnosis = predictDTO.getDiagnosis() != null ? predictDTO.getDiagnosis() : "";
        String allText = chiefComplaint + " " + presentIllness + " " + specialistExam + " " + diagnosis;

        List<Icd10PredictVO> predictions = new ArrayList<>();
        for (SysIcd10 icd : activeCodes()) {
            int score = calculateMatchScore(allText, icd);
            if (score > 0) {
                Icd10PredictVO item = new Icd10PredictVO();
                item.setIcdCode(icd.getIcdCode());
                item.setIcdName(icd.getIcdName());
                item.setIcdCategory(icd.getIcdCategory());
                item.setScore(score);
                predictions.add(item);
            }
        }

        predictions.sort((a, b) -> b.getScore() - a.getScore());
        return predictions.size() > 10 ? new ArrayList<>(predictions.subList(0, 10)) : predictions;
    }

    /**
     * 计算ICD编码与文本的匹配分数
     */
    private int calculateMatchScore(String text, SysIcd10 icd) {
        if (!TextUtil.hasText(icd.getIcdName())) {
            return 0;
        }
        int score = 0;
        String icdName = icd.getIcdName().toLowerCase();
        String icdCategory = icd.getIcdCategory() != null ? icd.getIcdCategory().toLowerCase() : "";
        String textLower = text.toLowerCase();

        if (textLower.contains(icdName)) {
            score += 100;
        }

        String[] nameParts = icdName.split("[\\s、/]+");
        for (String part : nameParts) {
            if (part.length() >= 2 && textLower.contains(part)) {
                score += 30;
            }
        }

        if (TextUtil.hasText(icdCategory) && textLower.contains(icdCategory)) {
            score += 20;
        }

        for (String[] entry : symptomKeywords()) {
            String category = entry[0];
            for (int i = 1; i < entry.length; i++) {
                String keyword = entry[i];
                if (textLower.contains(keyword) && icdCategory.contains(category)) {
                    score += 15;
                    break;
                }
            }
        }

        return score;
    }

    /**
     * 症状关键词到ICD分类的映射
     */
    private List<String[]> symptomKeywords() {
        List<String[]> list = new ArrayList<>();
        list.add(new String[]{"呼吸", "咳嗽", "咳痰", "气喘", "胸闷", "呼吸困难", "鼻塞", "咽痛"});
        list.add(new String[]{"消化", "腹痛", "腹泻", "恶心", "呕吐", "胃痛", "反酸", "便血", "便秘"});
        list.add(new String[]{"心血管", "胸痛", "心悸", "心慌", "高血压", "头晕", "水肿"});
        list.add(new String[]{"神经", "头痛", "偏瘫", "麻木", "抽搐", "意识障碍", "失眠"});
        list.add(new String[]{"骨", "骨折", "关节痛", "腰痛", "颈椎", "扭伤", "骨质疏松"});
        list.add(new String[]{"泌尿", "尿频", "尿急", "尿痛", "血尿", "肾结石"});
        list.add(new String[]{"皮肤", "皮疹", "瘙痒", "红肿", "过敏", "荨麻疹"});
        list.add(new String[]{"眼", "视力", "眼睛", "眼痛", "白内障", "近视"});
        list.add(new String[]{"耳鼻喉", "耳鸣", "听力", "鼻炎", "扁桃体"});
        list.add(new String[]{"内分泌", "糖尿病", "血糖", "甲状腺", "甲亢"});
        list.add(new String[]{"传染", "发热", "发烧", "感染", "炎症", "病毒"});
        return list;
    }
}
