package com.his.outpatient.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.outpatient.entity.FrontDeskLoan;
import org.apache.ibatis.annotations.Mapper;

/** 导诊台便民物品借还记录 */
@Mapper
public interface FrontDeskLoanMapper extends BaseMapper<FrontDeskLoan> {
}
