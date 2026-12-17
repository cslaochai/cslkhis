package com.his.patient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 体检结果 ← 医技执行记录 同步。
 *
 * <p>只在医技**审核后**才把结果写进体检：设备刚出结果时只是技师草稿，总检不能拿它下结论。
 * 同步是拉取式的（打开体检详情/总检/签发时拉一次，另有定时兜底），不要求医技模块反向回调，
 * 避免两个模块互相依赖。</p>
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
     * 把某次体检下所有挂了医技单的结果行与医技记录对齐。
     *
     * @return true=有字段被更新
     */
    @Transactional(rollbackFor = Exception.class)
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
        boolean changed = false;
        for (BizCheckupResult row : rows) {
            String key = row.getTechRecordType() + ":" + row.getTechRecordId();
            CheckupTechVOs.Snapshot snapshot = cache.computeIfAbsent(key,
                    k -> medicalTechFacadeService.getCheckupTechSnapshot(row.getTechRecordType(), row.getTechRecordId()));
            if (snapshot == null) {
                continue;
            }
            if (!Objects.equals(row.getTechRecordStatus(), snapshot.getStatus())) {
                row.setTechRecordStatus(snapshot.getStatus());
                changed = true;
            }
            boolean audited = isAudited(row.getTechRecordType(), snapshot.getStatus());
            log.info("[诊断体检回填] 循环行 type={} trid={} code={} status={} audited={}", row.getTechRecordType(),
                    row.getTechRecordId(), row.getItemCode(), snapshot.getStatus(), audited);
            if (!audited) {
                continue;
            }
            if (applySnapshot(row, snapshot)) {
                changed = true;
            }
        }
        if (changed) {
            for (BizCheckupResult row : rows) {
                bizCheckupResultMapper.updateById(row);
            }
        }
        // 状态推进不能挂在 changed 上：首轮回填后再次同步会因字段已一致而 changed=false，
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
        return changed;
    }

    /**
     * 检查 5-已审核/6-已发布，检验 6-已审核/7-已发布；已取消视同无需医技，不参与回填。
     */
    private boolean isAudited(Integer techType, Integer status) {
        if (status == null) {
            return false;
        }
        if (Objects.equals(techType, 2)) {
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
        String detSample = snapshot.getDetails() == null ? "null" : snapshot.getDetails().stream()
                .map(d -> d.getItemCode() + "=" + d.getValue()).collect(java.util.stream.Collectors.joining("|"));
        log.info("[诊断体检回填] 进入apply type={} code={} status={} details={} detSample={}", row.getTechRecordType(), row.getItemCode(),
                snapshot.getStatus(), snapshot.getDetails() == null ? "null" : snapshot.getDetails().size(), detSample);
        if (Objects.equals(snapshot.getStatus(), InsRecordStatusEnum.CANCELLED.getCode())
                || Objects.equals(snapshot.getStatus(), LabRecordStatusEnum.CANCELLED.getCode())) {
            return false;
        }
        String value = null;
        String unit = null;
        String ref = null;
        Integer abnormal = null;
        if (Objects.equals(row.getTechRecordType(), 2)) {
            value = TextUtil.hasText(snapshot.getConclusion())
                    ? snapshot.getConclusion() : null;
            abnormal = looksNormal(value) ? 0 : 1;
        } else if (snapshot.getDetails() != null) {
            log.info("[诊断体检回填] 进检验匹配块 code={} details={} 首条={}", row.getItemCode(),
                    snapshot.getDetails().size(),
                    snapshot.getDetails().isEmpty() ? "-" : snapshot.getDetails().get(0).getItemCode() + "=" + snapshot.getDetails().get(0).getValue());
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
            log.info("[诊断体检回填] 行 {} code={} details={} matched={} value={}", row.getItemName(), row.getItemCode(),
                    snapshot.getDetails() == null ? 0 : snapshot.getDetails().size(), matched == null ? "否" : "是", value);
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