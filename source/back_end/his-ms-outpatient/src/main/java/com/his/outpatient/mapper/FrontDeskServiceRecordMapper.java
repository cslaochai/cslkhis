package com.his.outpatient.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.outpatient.entity.FrontDeskServiceRecord;
import org.apache.ibatis.annotations.Mapper;

/** 导诊台综合服务登记（失物/盖章/报告/陪诊） */
@Mapper
public interface FrontDeskServiceRecordMapper extends BaseMapper<FrontDeskServiceRecord> {
}
