package com.his.outpatient.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.outpatient.entity.FrontDeskLocation;
import org.apache.ibatis.annotations.Mapper;

/** 院内位置指引（导诊问路速查） */
@Mapper
public interface FrontDeskLocationMapper extends BaseMapper<FrontDeskLocation> {
}
