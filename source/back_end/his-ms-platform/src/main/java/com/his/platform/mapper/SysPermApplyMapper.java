package com.his.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.platform.entity.SysPermApply;
import com.his.platform.vo.PermApplyEmployeeVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/**
 * 权限申请单 Mapper。
 */
@Mapper
public interface SysPermApplyMapper extends BaseMapper<SysPermApply> {

    /**
     * 当日已开单数：单号 = PA + yyyyMMdd + 4 位当日序号。
     */
    @Select("SELECT COUNT(1) FROM sys_perm_apply WHERE apply_no LIKE CONCAT(#{prefix}, '%')")
    int countByApplyNoPrefix(@Param("prefix") String prefix);

    /**
     * 弹框里的员工候选：按申请人科室收口，deptId 为空表示不限（审批岗看全院）。
     * 只回在职、账号启用的员工，离职/停用的不给人选。
     */
    @Select("<script>" +
            "SELECT e.id AS id, e.emp_name AS empName, e.dept_id AS deptId, e.dept_name AS deptName " +
            "FROM sys_employee e " +
            "WHERE e.del_flag = 0 AND e.status = 1 " +
            "<if test='deptId != null'> AND e.dept_id = #{deptId} </if>" +
            "<if test='keyword != null and keyword != \"\"'> AND e.emp_name LIKE CONCAT('%', #{keyword}, '%') </if>" +
            "ORDER BY e.emp_name LIMIT 200" +
            "</script>")
    List<PermApplyEmployeeVO> selectEmployeeCandidates(@Param("deptId") Long deptId,
                                                       @Param("keyword") String keyword);

    /**
     * 该员工当前是否已持有该角色、且在生效期内的岗位：是则无需临时授权，直接拒绝并提示。
     */
    @Select("SELECT COUNT(1) FROM sys_employee_post p " +
            "WHERE p.employee_id = #{employeeId} AND p.role_id = #{roleId} " +
            "AND (p.effective_date IS NULL OR p.effective_date &lt;= #{today}) " +
            "AND (p.expire_date IS NULL OR p.expire_date &gt;= #{today})")
    int countActivePostOfRole(@Param("employeeId") Long employeeId,
                              @Param("roleId") Long roleId,
                              @Param("today") LocalDate today);

    /**
     * 同 (员工, 角色, 科室, 生效日) 的岗位是否已存在：命中的话 insert 会撞唯一键
     * uk_emp_role_dept_date，先给出可读的提示而不是 500。
     */
    @Select("SELECT COUNT(1) FROM sys_employee_post " +
            "WHERE employee_id = #{employeeId} AND role_id = #{roleId} AND dept_id = #{deptId} " +
            "AND effective_date = #{effectiveDate}")
    int countSamePost(@Param("employeeId") Long employeeId,
                      @Param("roleId") Long roleId,
                      @Param("deptId") Long deptId,
                      @Param("effectiveDate") LocalDate effectiveDate);
}