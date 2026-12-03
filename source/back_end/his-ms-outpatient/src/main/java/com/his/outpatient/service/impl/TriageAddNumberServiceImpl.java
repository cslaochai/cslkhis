package com.his.outpatient.service.impl;

import com.his.common.exception.BusinessException;
import com.his.outpatient.entity.BizClinicSource;
import com.his.outpatient.mapper.BizClinicSourceMapper;
import com.his.outpatient.service.AppointService;
import com.his.outpatient.service.BizClinicSourceService;
import com.his.outpatient.service.TriageAddNumberService;
import com.his.spi.dto.AppointAddNumberDTO;
import com.his.spi.dto.AppointUpsertDTO;
import com.his.spi.vo.BizAppointInfoListVO;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * 分诊加号实现：先给当日班次追加 1 个号源，再按正常挂号链路建单。
 * <p>
 * 为什么先加号源：号源已满时挂号会被「号源已约满」拦住，加号的语义就是突破原号源上限。
 * 加 1 再扣 1，班次余号不变、总数 +1，号源变更留痕里能看到「加号」这一次动作。
 * 挂号来源仍记窗口（患者随后到窗口缴费），加号事实写在挂号备注与号源变更日志里。
 */
@Service
@RequiredArgsConstructor
public class TriageAddNumberServiceImpl implements TriageAddNumberService {

    private static final int REMARK_MAX_LEN = 500;

    private final AppointService appointService;
    private final BizClinicSourceService bizClinicSourceService;
    private final BizClinicSourceMapper bizClinicSourceMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BizAppointInfoListVO addNumber(AppointAddNumberDTO dto) {
        BizClinicSource source = bizClinicSourceMapper.selectById(dto.getScheduleId());
        if (source == null) {
            throw new BusinessException("所选号源不存在或已停诊，请重新选择");
        }
        // 加号只当日：隔日号源属于正常预约，不能借加号绕开预约池
        if (source.getScheduleDate() == null || !LocalDate.now().equals(source.getScheduleDate())) {
            throw new BusinessException("加号只能给当日班次，跨日请走正常预约挂号");
        }
        String reason = StringUtils.trimToEmpty(dto.getReason());
        if (!bizClinicSourceService.addSource(dto.getScheduleId(), 1, "分诊加号：" + reason)) {
            throw new BusinessException("加号失败：班次已停诊或已过期，请核对该医生当日排班");
        }

        AppointUpsertDTO upsert = new AppointUpsertDTO();
        upsert.setPatientId(dto.getPatientId());
        upsert.setScheduleId(dto.getScheduleId());
        upsert.setSlotId(dto.getSlotId());
        upsert.setVisitType(1);
        upsert.setRegistSource(1);
        upsert.setRemark(StringUtils.left("分诊加号：" + reason, REMARK_MAX_LEN));
        return appointService.appointUpsert(upsert);
    }
}
