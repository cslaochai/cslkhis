package com.his.inpatient.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.inpatient.entity.SysMedGroup;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 医疗组 Mapper（唯一键 uk_med_group_code 不含 del_flag，删除走物理删）
 */
@Mapper
public interface SysMedGroupMapper extends BaseMapper<SysMedGroup> {

    /**
     * 物理删除医疗组（软删的行会继续占着 uk_med_group_code 的编码键位）
     */
    @Delete("DELETE FROM sys_med_group WHERE id = #{id}")
    int purgeById(@Param("id") Long id);
}