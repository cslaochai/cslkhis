package com.his.outpatient.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.outpatient.entity.BizDentalExam;
import org.apache.ibatis.annotations.Mapper;

/**
 * 口腔牙位检查单 Mapper：只有单表分页与主键读写，全部走 MyBatis-Plus，不写自定义 SQL。
 */
@Mapper
public interface BizDentalExamMapper extends BaseMapper<BizDentalExam> {
}
