package com.his.inpatient.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.inpatient.entity.SysWardNurseBed;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 责任护士包干床位 Mapper（唯一键 uk_nurse_bed_shift 不含 del_flag，删除走物理删）
 */
@Mapper
public interface SysWardNurseBedMapper extends BaseMapper<SysWardNurseBed> {

    /**
     * 物理删除一条包床（软删会继续占 uk_nurse_bed_shift 的「病区+床位+班次」键位）
     */
    @Delete("DELETE FROM sys_ward_nurse_bed WHERE id = #{id}")
    int purgeById(@Param("id") Long id);

    /**
     * 物理删除某张床某个班次的包干（重新指定责任护士时先清后插）
     */
    @Delete("DELETE FROM sys_ward_nurse_bed WHERE ward_id = #{wardId} AND bed_id = #{bedId} AND shift = #{shift}")
    int purgeByBedShift(@Param("wardId") Long wardId, @Param("bedId") Long bedId, @Param("shift") Integer shift);
}