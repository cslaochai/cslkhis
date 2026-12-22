package com.his.outpatient.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.outpatient.entity.EmergencyHandover;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 急诊交班单 Mapper。
 */
@Mapper
public interface EmergencyHandoverMapper extends BaseMapper<EmergencyHandover> {

    /**
     * 交出人在本科室上一次交班的结束时刻（滚动区间起点）。
     *
     * <p>用 {@code MAX(period_end)} 而不是"最近一条记录"：取最大值可免疫乱序插入。
     * 查不到（从未交班）返回 null，由调用方回落到当日 00:00:00。
     */
    @Select("SELECT MAX(period_end) FROM biz_emergency_handover "
            + " WHERE del_flag = 0 AND from_emp_id = #{empId} AND dept_id = #{deptId}")
    LocalDateTime selectLastPeriodEnd(@Param("empId") Long empId, @Param("deptId") Long deptId);

    /**
     * 本人在本科室上一次「接手」的时刻（别人交给我、或班次自动承接给我）。
     *
     * <p>责任区间真正的起点是这里：从上一班把责任交到我手上那一刻起算。
     * 交班人已下班、查不到当前班次时（例如 17:59 才补点白班的交班），
     * 靠这条兜底才不会把漏交的几天整段算进这一班。
     */
    @Select("SELECT MAX(period_end) FROM biz_emergency_handover "
            + " WHERE del_flag = 0 AND take_emp_id = #{empId} AND dept_id = #{deptId}")
    LocalDateTime selectLastTakeEnd(@Param("empId") Long empId, @Param("deptId") Long deptId);

    /**
     * 交班台账里出现过的科室（= 有急诊交班业务的科室）。
     *
     * <p>缺班对账的范围不能取「读者本人的科室」：台账读者是科主任/医务科/质控，
     * 他们挂在临床科室或职能科室，按自己科室算出来的缺班永远是空表。
     */
    @Select("SELECT DISTINCT dept_id FROM biz_emergency_handover WHERE del_flag = 0 AND dept_id IS NOT NULL")
    List<Long> selectHandoverDeptIds();
}
