package com.his.inpatient.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.inpatient.entity.SysMedGroupBed;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 医疗组包干床位 Mapper（唯一键 uk_med_group_bed 不含 del_flag，删除走物理删）
 */
@Mapper
public interface SysMedGroupBedMapper extends BaseMapper<SysMedGroupBed> {

    /**
     * 物理删除某个医疗组的全部包床（换组维护时先清后插，软删会撞 uk_med_group_bed）
     */
    @Delete("DELETE FROM sys_med_group_bed WHERE group_id = #{groupId}")
    int purgeByGroupId(@Param("groupId") Long groupId);

    /**
     * 物理删除某张床的包干关系（一张床同一时刻只归一个组）
     */
    @Delete("DELETE FROM sys_med_group_bed WHERE ward_id = #{wardId} AND bed_id = #{bedId}")
    int purgeByBed(@Param("wardId") Long wardId, @Param("bedId") Long bedId);
}