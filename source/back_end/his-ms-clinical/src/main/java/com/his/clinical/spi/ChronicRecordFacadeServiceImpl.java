package com.his.clinical.spi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.clinical.entity.BizChronicRecord;
import com.his.clinical.mapper.BizChronicRecordMapper;
import com.his.common.enums.ChronicConfirmStatusEnum;
import com.his.spi.service.ChronicRecordFacadeService;
import com.his.spi.vo.ChronicRecordListVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * ChronicRecordFacadeService 的病历域实现（叶子端口：只依赖本模块 mapper）。
 */
@Service
@RequiredArgsConstructor
public class ChronicRecordFacadeServiceImpl implements ChronicRecordFacadeService {

    private final BizChronicRecordMapper bizChronicRecordMapper;

    @Override
    public List<ChronicRecordListVO> activeList(Long patientId) {
        if (patientId == null) {
            return Collections.emptyList();
        }
        // 有效档案 = 已认定 + 未过有效期（与 ChronicRecordServiceImpl.activeList 同口径，
        // 过期未复审的档案对随访话术、CDR 标签等消费方同样不再有效）
        return bizChronicRecordMapper.selectList(new LambdaQueryWrapper<BizChronicRecord>()
                        .eq(BizChronicRecord::getPatientId, patientId)
                        .eq(BizChronicRecord::getConfirmStatus, ChronicConfirmStatusEnum.CONFIRMED.getCode())
                        .and(w -> w.isNull(BizChronicRecord::getValidTo)
                                .or().ge(BizChronicRecord::getValidTo, LocalDate.now()))
                        .orderByDesc(BizChronicRecord::getId)).stream()
                .map(this::toVO)
                .collect(Collectors.toList());
    }

    private ChronicRecordListVO toVO(BizChronicRecord row) {
        ChronicRecordListVO vo = new ChronicRecordListVO();
        vo.setId(row.getId());
        vo.setRecordNo(row.getRecordNo());
        vo.setPatientId(row.getPatientId());
        vo.setPatientNo(row.getPatientNo());
        vo.setPatientName(row.getPatientName());
        vo.setDiseaseCode(row.getDiseaseCode());
        vo.setDiseaseName(row.getDiseaseName());
        vo.setDoctorId(row.getDoctorId());
        vo.setDoctorName(row.getDoctorName());
        vo.setDeptId(row.getDeptId());
        vo.setDeptName(row.getDeptName());
        vo.setConfirmStatus(row.getConfirmStatus());
        vo.setConfirmTime(row.getConfirmTime());
        vo.setValidFrom(row.getValidFrom());
        vo.setValidTo(row.getValidTo());
        vo.setReviewCount(row.getReviewCount());
        vo.setLastReviewTime(row.getLastReviewTime());
        vo.setRemark(row.getRemark());
        vo.setCreateTime(row.getCreateTime());
        return vo;
    }
}
