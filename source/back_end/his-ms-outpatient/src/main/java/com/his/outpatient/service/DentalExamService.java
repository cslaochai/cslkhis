package com.his.outpatient.service;

import com.his.common.base.PageResult;
import com.his.outpatient.dto.DentalExamPageQueryDTO;
import com.his.outpatient.dto.DentalExamUpsertDTO;
import com.his.outpatient.vo.DentalExamDetailVO;
import com.his.outpatient.vo.DentalExamListVO;

/**
 * 口腔牙位检查单：口腔科的专科记录单，菜单侧按科室开通 dental 模块才可见。
 */
public interface DentalExamService {

    /**
     * 分页查询（患者姓名/单号/状态/日期区间）
     */
    PageResult<DentalExamListVO> listPage(DentalExamPageQueryDTO pageQueryDTO);

    /**
     * 详情：含牙位明细
     */
    DentalExamDetailVO getDetailById(Long id);

    /**
     * 新增或修改（id 为空走新增），返回主键
     */
    Long upsert(DentalExamUpsertDTO upsertDTO);

    /**
     * 删除（逻辑删）
     */
    void deleteById(Long id);
}
