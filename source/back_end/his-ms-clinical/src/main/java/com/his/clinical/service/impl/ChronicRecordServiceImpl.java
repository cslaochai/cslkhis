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
import com.his.clinical.dto.ChronicUpsertDTO;
import com.his.clinical.entity.BizChronicRecord;
import com.his.common.enums.ChronicConfirmStatusEnum;
import com.his.clinical.mapper.BizChronicRecordMapper;
import com.his.clinical.service.ChronicRecordService;
import com.his.spi.vo.ChronicMyRecordsVO;
import com.his.spi.vo.ChronicRecordListVO;
import com.his.spi.service.DeptScopeService;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 慢病建档/认定（M1，医生工作站）。
 */
@Service
@RequiredArgsConstructor
public class ChronicRecordServiceImpl extends ServiceImpl<BizChronicRecordMapper, BizChronicRecord> implements ChronicRecordService {

    private final BizChronicRecordMapper bizChronicRecordMapper;
    private final RedisSequenceService redisSequenceService;
    private final DeptScopeService deptScopeService;

    @Override
    public ChronicRecordListVO upsert(ChronicUpsertDTO dto) {
        var current = UserUtils.getCurrentUser();
        // 同患者同慢病唯一有效档案
        Long exist = bizChronicRecordMapper.selectCount(new LambdaQueryWrapper<BizChronicRecord>()
                .eq(BizChronicRecord::getPatientId, dto.getPatientId())
                .eq(BizChronicRecord::getDiseaseCode, dto.getDiseaseCode())
                .eq(BizChronicRecord::getConfirmStatus, 1));
        if (exist != null && exist > 0) {
            throw new BusinessException("该患者已存在「" + dto.getDiseaseName() + "」的有效慢病档案，不可重复建档");
        }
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
        record.setRemark(dto.getRemark());
        bizChronicRecordMapper.insert(record);
        return toVO(record);
    }

    @Override
    public void cancel(ChronicCancelDTO dto) {
        BizChronicRecord record = bizChronicRecordMapper.selectById(dto.getRecordId());
        if (record == null) {
            throw new BusinessException("慢病档案不存在");
        }
        deptScopeService.assertDeptAccessible(record.getDeptId());
        if (record.getConfirmStatus() != 1) {
            throw new BusinessException("仅「已认定」的慢病档案可作废");
        }
        record.setConfirmStatus(ChronicConfirmStatusEnum.CANCELLED.getCode());
        record.setConfirmTime(LocalDateTime.now());
        bizChronicRecordMapper.updateById(record);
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
        return PageResult.of(page.getTotal(), page.getCurrent(),
                page.getSize(), page.getPages(), toVOList(page.getRecords()));
    }

    @Override
    public List<ChronicRecordListVO> activeList(Long patientId) {
        return toVOList(bizChronicRecordMapper.selectList(new LambdaQueryWrapper<BizChronicRecord>()
                .eq(BizChronicRecord::getPatientId, patientId)
                .eq(BizChronicRecord::getConfirmStatus, 1)
                .orderByDesc(BizChronicRecord::getId)));
    }

    @Override
    public ChronicRecordListVO assertLongPrescriptionEligible(Long patientId, String diagnosisCode,
                                                             String diagnosisName, String diagnosisText) {
        if (patientId == null) {
            throw new BusinessException("患者信息不完整，不能开慢病长处方");
        }
        List<ChronicRecordListVO> actives = activeList(patientId);
        if (actives.isEmpty()) {
            throw new BusinessException("该患者无已认定的慢病档案，不能开慢病长处方；请先在「慢病建档与长处方认定」完成认定");
        }
        String code = TextUtil.trimToEmpty(diagnosisCode).toUpperCase(Locale.ROOT);
        String name = TextUtil.trimToEmpty(diagnosisName);
        String text = TextUtil.trimToEmpty(diagnosisText);
        // 诊断是病种匹配的唯一入口：没诊断就无从判断「按哪个病种开」，不能默认放行
        if (code.isEmpty() && name.isEmpty() && text.isEmpty()) {
            throw new BusinessException("开慢病长处方必须先填写诊断，且诊断需对应已认定的慢病病种");
        }
        String nameAndText = name + " " + text;
        for (ChronicRecordListVO record : actives) {
            if (matchesDisease(record, code, nameAndText)) {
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
        List<ChronicRecordListVO> records = listByPatient(UserUtils.getCurrentUser().getPatientId());
        ChronicMyRecordsVO vo = new ChronicMyRecordsVO();
        vo.setRecords(records);
        vo.setLongRxEligible(records.stream().anyMatch(r -> Integer.valueOf(1).equals(r.getConfirmStatus())));
        return vo;
    }
}
