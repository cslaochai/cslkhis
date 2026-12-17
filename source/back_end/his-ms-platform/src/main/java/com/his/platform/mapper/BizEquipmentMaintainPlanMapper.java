package com.his.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.platform.entity.BizEquipmentMaintainPlan;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 设备维保计划 Mapper。
 */
@Mapper
public interface BizEquipmentMaintainPlanMapper extends BaseMapper<BizEquipmentMaintainPlan> {

    /**
     * 物理删除某年度「待执行」的计划行。
     * <p>唯一键 uk_pm_plan 不含 del_flag，软删行仍占着键，重建计划必须先物理删，
     * 否则同一设备同月第二天重建就撞 Duplicate entry。
     */
    @Delete("DELETE FROM biz_equipment_maintain_plan WHERE plan_year = #{year} AND status = 1")
    int purgePendingByYear(@Param("year") Integer year);
}

