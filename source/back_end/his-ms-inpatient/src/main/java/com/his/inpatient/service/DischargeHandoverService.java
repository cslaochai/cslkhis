package com.his.inpatient.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.his.inpatient.dto.DischargeHandoverPageQueryDTO;
import com.his.inpatient.dto.DischargeHandoverSaveDTO;
import com.his.inpatient.vo.DischargeHandoverVO;

/**
 * 出院交接单服务。
 */
public interface DischargeHandoverService {

    /**
     * 保存交接单：同一入院只保留一张，重复保存即更新。
     */
    DischargeHandoverVO save(DischargeHandoverSaveDTO dto);

    /**
     * 某次住院的交接单（没有返回 null）。
     */
    DischargeHandoverVO getByAdmission(Long admissionId);

    /**
     * 交接单分页。
     */
    IPage<DischargeHandoverVO> listPage(DischargeHandoverPageQueryDTO query);
}