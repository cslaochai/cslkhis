package com.his.patient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.common.enums.CheckupItemSourceEnum;
import com.his.common.enums.CheckupStatusEnum;
import com.his.common.enums.InsRecordStatusEnum;
import com.his.common.enums.LabRecordStatusEnum;
import com.his.common.util.TextUtil;
import com.his.patient.entity.BizCheckupRecord;
import com.his.patient.entity.BizCheckupResult;
import com.his.patient.mapper.BizCheckupRecordMapper;
import com.his.patient.mapper.BizCheckupResultMapper;
import com.his.patient.service.CheckupReportService;
import com.his.patient.support.CheckupPublicHealthSupport;
import com.his.spi.service.MedicalTechFacadeService;
import com.his.spi.vo.CheckupTechVOs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 体检结果 ← 医技执行记录 同步。
 *
 * <p>只在医技**审核后**才把结果写进体检：设备刚出结果时只是技师草稿，总检不能拿它下结论。
 * 主路径是事件驱动：医技审核落库后推 {@code TechResultPublishedDTO}，
 * {@code CheckupTechResultListener} 按单回填；{@code CheckupTechSyncJob} 只做兜底对账。
 * 体检详情/总检/签发打开时仍会拉一次，保证页面看到的是最新值。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckupTechSyncService {

    private final BizCheckupResultMapper bizCheckupResultMapper;

    private final BizCheckupRecordMapper bizCheckupRecordMapper;

    private final MedicalTechFacadeService medicalTechFacadeService;

    private final CheckupReportService checkupReportService;

    /**
     * 按单张医技记录回填（事件入口）。
     *
     * <p>医技审核落库后推 {@code TechResultPublishedDTO} 过来，这里反查「哪几张体检结果行挂了这张单」，
     * 只同步这几张体检单。一张检验单常被一个组合的多行共享，所以先 distinct 体检单。
     */
    public void syncByTechRecord(Integer techType, Long techRecordId) {
        if (techType == null || techRecordId == null) {
            return;
        }
        List<Long> recordIds = bizCheckupResultMapper.selectList(new LambdaQueryWrapper<BizCheckupResult>()
                        .select(BizCheckupResult::getRecordId)
                        .eq(BizCheckupResult::getTechRecordId, techRecordId)
                        .eq(BizCheckupResult::getDelFlag, 0))
                .stream()
                .map(BizCheckupResult::getRecordId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        for (Long recordId : recordIds) {
            syncRecord(recordId);
        }
    }

    /**
     * 把某次体检下所有挂了医技单的结果行与医技记录对齐。
     *
     * <p>REQUIRES_NEW：事件监听器在 AFTER_COMMIT 阶段调用，原事务已提交但连接还挂在同步上下文里，
     * 默认的 REQUIRED 会"加入"那个已完成的事务，写入没人提交。这里必须开新事务。</p>
     *
     * @return true=有字段被更新
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public boolean syncRecord(Long recordId) {
        if (recordId == null) {
            return false;
        }
        List<BizCheckupResult> rows = bizCheckupResultMapper.selectList(new LambdaQueryWrapper<BizCheckupResult>()
                .eq(BizCheckupResult::getRecordId, recordId)
                .eq(BizCheckupResult::getDelFlag, 0)
                .gt(BizCheckupResult::getTechRecordId, 0));
        if (rows.isEmpty()) {
            return false;
        }

        Map<String, CheckupTechVOs.Snapshot> cache = new HashMap<>();
        List<BizCheckupResult> dirty = new ArrayList<>();
        for (BizCheckupResult row : rows) {
            String key = row.getTechRecordType() + ":" + row.getTechRecordId();
            CheckupTechVOs.Snapshot snapshot = cache.computeIfAbsent(key,
                    k -> medicalTechFacadeService.getCheckupTechSnapshot(row.getTechRecordType(), row.getTechRecordId()));
            if (snapshot == null) {
                continue;
            }
            if (!Objects.equals(row.getTechRecordStatus(), snapshot.getStatus())) {
                row.setTechRecordStatus(snapshot.getStatus());
                dirty.add(row);
            }
            if (!isAudited(row.getTechRecordType(), snapshot.getStatus())) {
                continue;
            }
            if (applySnapshot(row, snapshot) && !dirty.contains(row)) {
                dirty.add(row);
            }
        }
        if (!dirty.isEmpty()) {
            for (BizCheckupResult row : dirty) {
                bizCheckupResultMapper.updateById(row);
            }
            log.info("[体检回填] 体检单 {} 回填 {} 行", recordId, dirty.size());
        }
        // 状态推进不能挂在 dirty 上：首轮回填后再次同步会因字段已一致而 dirty 为空，
        // 登记单就会永远停在「已登记」。这里每次同步都按当前结果值校正一次。
        BizCheckupRecord record = bizCheckupRecordMapper.selectById(recordId);
        if (record != null) {
            boolean anyFilled = rows.stream().anyMatch(r -> TextUtil.hasText(r.getResultValue()));
            if (anyFilled && Objects.equals(record.getRecordStatus(), CheckupStatusEnum.REGISTERED.getCode())) {
                record.setRecordStatus(CheckupStatusEnum.IN_PROGRESS.getCode());
                bizCheckupRecordMapper.updateById(record);
            }
            checkupReportService.markFinishedIfComplete(record, record.getUpdateBy());
        }
        return !dirty.isEmpty();
    }

    /**
     * 检查 5-已审核/6-已发布，检验 6-已审核/7-已发布；已取消视同无需医技，不参与回填。
     */
    private boolean isAudited(Integer techType, Integer status) {
        if (status == null) {
            return false;
        }
        if (Objects.equals(techType, CheckupItemSourceEnum.INSPECTION.getCode())) {
            return status >= InsRecordStatusEnum.REVIEWED.getCode()
                    || status.equals(InsRecordStatusEnum.CANCELLED.getCode());
        }
        return status >= LabRecordStatusEnum.REVIEWED.getCode()
                || Objects.equals(status, LabRecordStatusEnum.CANCELLED.getCode());
    }

    /**
     * 审核后的医技结果覆盖体检结果（覆盖手工录入：审核结论才是最终口径）。
     */
    private boolean applySnapshot(BizCheckupResult row, CheckupTechVOs.Snapshot snapshot) {
        // 取消码两套枚举口径不同：检查 CANCELLED=7，检验 CANCELLED=8；必须按类型分别比对，
        // 否则检验已发布(7)会撞上检查取消码(7)被误判为取消、整组结果回填不上。
        boolean cancelled = Objects.equals(row.getTechRecordType(), CheckupItemSourceEnum.INSPECTION.getCode())
                ? Objects.equals(snapshot.getStatus(), InsRecordStatusEnum.CANCELLED.getCode())
                : Objects.equals(snapshot.getStatus(), LabRecordStatusEnum.CANCELLED.getCode());
        if (cancelled) {
            return false;
        }
        String value = null;
        String unit = null;
        String ref = null;
        Integer abnormal = null;
        if (Objects.equals(row.getTechRecordType(), CheckupItemSourceEnum.INSPECTION.getCode())) {
            value = TextUtil.hasText(snapshot.getConclusion())
                    ? snapshot.getConclusion() : null;
            abnormal = looksNormal(value) ? 0 : 1;
        } else if (snapshot.getDetails() != null) {
            CheckupTechVOs.Detail matched = null;
            for (CheckupTechVOs.Detail detail : snapshot.getDetails()) {
                if (TextUtil.hasText(row.getItemCode()) && row.getItemCode().equalsIgnoreCase(detail.getItemCode())) {
                    matched = detail;
                    break;
                }
            }
            // 组合只回了一条明细时按唯一明细落行，避免编码口径不一致导致整组回填不上
            if (matched == null && snapshot.getDetails().size() == 1) {
                matched = snapshot.getDetails().get(0);
            }
            if (matched != null) {
                value = matched.getValue();
                unit = matched.getUnit();
                ref = matched.getReferenceRange();
                abnormal = matched.getAbnormalFlag();
            }
        }
        if (!TextUtil.hasText(value)) {
            return false;
        }
        boolean changed = !Objects.equals(row.getResultValue(), value)
                || !Objects.equals(row.getResultSource(), 2)
                || !Objects.equals(row.getAbnormalFlag(), abnormal == null ? row.getAbnormalFlag() : abnormal);
        row.setResultValue(value);
        if (TextUtil.hasText(unit) && !TextUtil.hasText(row.getUnit())) {
            row.setUnit(unit);
        }
        if (TextUtil.hasText(ref) && !TextUtil.hasText(row.getRefStandard())) {
            row.setRefStandard(ref);
        }
        if (abnormal != null) {
            row.setAbnormalFlag(abnormal);
        }
        row.setResultSource(2);
        row.setPublicHealthFlag(CheckupPublicHealthSupport.isPublicHealth(row.getItemCode(), row.getItemName()) ? 1 : 0);
        if (TextUtil.hasText(snapshot.getCheckerName())) {
            row.setCheckerName(snapshot.getCheckerName());
        }
        row.setResultTime(snapshot.getResultTime() == null ? LocalDateTime.now() : snapshot.getResultTime());
        return changed;
    }

    private boolean looksNormal(String conclusion) {
        if (!TextUtil.hasText(conclusion)) {
            return false;
        }
        return conclusion.contains("未见明显异常") || conclusion.contains("未见异常")
                || conclusion.contains("未见著变") || conclusion.contains("正常");
    }
}