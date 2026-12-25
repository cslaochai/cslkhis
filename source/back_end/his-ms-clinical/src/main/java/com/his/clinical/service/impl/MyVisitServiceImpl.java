package com.his.clinical.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.his.clinical.dto.MyVisitQueryDTO;
import com.his.clinical.mapper.MyVisitMapper;
import com.his.clinical.service.MyVisitService;
import com.his.clinical.vo.MyVisitListVO;
import com.his.common.base.PageResult;
import com.his.common.entity.CurrentUser;
import com.his.common.enums.EmrCorrectionStatusEnum;
import com.his.common.enums.QueueStatusEnum;
import com.his.common.enums.RecordStatusEnum;
import com.his.common.enums.RegistTypeEnum;
import com.his.common.exception.BusinessException;
import com.his.common.utils.UserUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

/**
 * 「我的就诊」实现：医生ID不从入参取，一律按登录人回填（否则换个 doctorId 就能翻别人的病人）。
 */
@Service
@RequiredArgsConstructor
public class MyVisitServiceImpl implements MyVisitService {

    private final MyVisitMapper myVisitMapper;

    @Override
    public PageResult<MyVisitListVO> page(MyVisitQueryDTO query) {
        CurrentUser current = UserUtils.getCurrentUser();
        if (current == null || current.getEmployeeId() == null) {
            throw new BusinessException(401, "未取到当前登录员工信息");
        }
        query.setDoctorId(current.getEmployeeId());
        if (query.getVisitDate() == null) {
            query.setVisitDate(LocalDate.now());
        }
        IPage<MyVisitListVO> page = myVisitMapper.selectMyVisitPage(
                new Page<>(query.getPageNum(), query.getPageSize()), query);
        page.getRecords().forEach(this::decorate);
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), page.getPages(), page.getRecords());
    }

    private void decorate(MyVisitListVO vo) {
        vo.setQueueStatusText(QueueStatusEnum.getLabel(vo.getQueueStatus()));
        // RegistTypeEnum 是旧式模板（fromCode 返回 UNKNOWN、无 getLabel 静态口径），这里按实例取文案
        vo.setRegistTypeText(vo.getRegistType() == null
                ? "" : RegistTypeEnum.fromCode(vo.getRegistType()).getLabel());
        vo.setRecordStatusText(RecordStatusEnum.getLabel(vo.getRecordStatus()));
        vo.setCorrectionStatusText(EmrCorrectionStatusEnum.getLabel(vo.getCorrectionStatus()));
    }
}
