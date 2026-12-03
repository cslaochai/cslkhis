package com.his.outpatient.service;

import com.his.spi.dto.AppointAddNumberDTO;
import com.his.spi.vo.BizAppointInfoListVO;

/**
 * 分诊加号：当日班次追加号源 + 建挂号单。
 */
public interface TriageAddNumberService {

    /**
     * 分诊护士为患者加号（只允许当日班次）。
     *
     * @param dto 患者 / 班次 / 时段 / 原因
     * @return 新建的挂号单
     */
    BizAppointInfoListVO addNumber(AppointAddNumberDTO dto);
}
