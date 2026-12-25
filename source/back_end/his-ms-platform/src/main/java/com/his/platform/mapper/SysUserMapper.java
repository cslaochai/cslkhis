package com.his.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.platform.entity.SysUser;
import com.his.platform.vo.EmployeeRoleNameVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户Mapper
 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {

    /**
     * 通过员工ID查询角色（院内用户）。
     *
     * <p>排序决定「登录后默认落在哪个岗位」（{@code AuthServiceImpl.determineCurrentRole} 取第一个），
     * 所以主岗必须排最前：一人兼两岗时（护士长兼门诊输液室护士、护士长兼门诊治疗室护士），
     * 若按 sort_order 排，病区护士长（sort_order 更小）会顶掉本人的业务主岗，
     * 登录后拿着护士长角色的权限去开输液站页面 → 403，人站在输液室里却打不开自己科室的台子。
     *
     * <p>{@code MAX(ur.is_primary)}：同一角色可能挂在多个科室行上，任一行标主岗即视为主岗。
     */
    @Select("SELECT r.role_code FROM sys_role r " +
            "INNER JOIN sys_employee_post ur ON r.id = ur.role_id " +
            "WHERE ur.employee_id = #{employeeId} AND r.del_flag = 0 " +
            "GROUP BY r.role_code " +
            "ORDER BY MAX(ur.is_primary) DESC, MIN(r.sort_order), MIN(r.id)")
    List<String> selectRolesByEmployeeId(@Param("employeeId") Long employeeId);

    /**
     * 批量取员工名下角色名称（用户列表整页一次查回，避免逐行 N+1）
     */
    @Select("<script>" +
            "SELECT p.employee_id AS employeeId, r.role_name AS roleName " +
            "FROM sys_employee_post p " +
            "INNER JOIN sys_role r ON r.id = p.role_id AND r.del_flag = 0 " +
            "WHERE p.employee_id IN " +
            "<foreach collection='employeeIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "GROUP BY p.employee_id, r.role_name, r.sort_order " +
            "ORDER BY p.employee_id, r.sort_order, r.role_name" +
            "</script>")
    List<EmployeeRoleNameVO> selectRoleNamesByEmployeeIds(@Param("employeeIds") List<Long> employeeIds);

    /**
     * 通过员工ID查询权限（院内用户）
     */
    @Select("SELECT DISTINCT m.permission FROM sys_menu m " +
            "INNER JOIN sys_role_menu rm ON m.id = rm.menu_id " +
            "INNER JOIN sys_employee_post ur ON rm.role_id = ur.role_id " +
            "WHERE ur.employee_id = #{employeeId} AND m.del_flag = 0 AND m.permission IS NOT NULL AND m.permission != ''")
    List<String> selectPermissionsByEmployeeId(@Param("employeeId") Long employeeId);

    /**
     * 通过角色编码查询权限（= 该角色被授的菜单里配了权限码的那些），并按「岗位科室」过滤专科模块。
     *
     * <p>带 module_code 的菜单要求 deptId 对应科室在 sys_department.module_scope 里开通了同码模块；
     * deptId 为 null（老 token 无科室声明）时专科菜单与权限码一律不出现，通用菜单不受影响。
     * 系统管理员（10012）豁免该过滤，与 {@code SysMenuMapper.SYSTEM_ADMIN_ROLE_CODE} 同源。
     */
    @Select("SELECT DISTINCT m.permission FROM sys_menu m " +
            "INNER JOIN sys_role_menu rm ON m.id = rm.menu_id " +
            "INNER JOIN sys_role r ON r.id = rm.role_id " +
            "WHERE r.role_code = #{roleCode} AND r.del_flag = 0 AND m.del_flag = 0 " +
            "AND m.permission IS NOT NULL AND m.permission != '' " +
            "AND (r.role_code = '10012' OR m.module_code IS NULL OR m.module_code = '' OR EXISTS ("
            + "SELECT 1 FROM sys_department md WHERE md.id = #{deptId} AND md.del_flag = 0 "
            + "AND FIND_IN_SET(m.module_code, IFNULL(md.module_scope, '')) > 0))")
    List<String> selectPermissionsByRoleCode(@Param("roleCode") String roleCode,
                                             @Param("deptId") Long deptId);

    /**
     * 持有指定权限码的全部员工ID（去重）。
     * 链路：sys_menu.permission → sys_role_menu → sys_employee_post.employee_id。
     * 用于「谁有处置权就通知谁」的预警接收人圈定（如无签结诊告警发给医务科）。
     */
    @Select("SELECT DISTINCT p.employee_id FROM sys_menu m " +
            "INNER JOIN sys_role_menu rm ON m.id = rm.menu_id " +
            "INNER JOIN sys_employee_post p ON rm.role_id = p.role_id " +
            "WHERE m.permission = #{permission} AND m.del_flag = 0")
    List<Long> selectEmployeeIdsByPermission(@Param("permission") String permission);

    /**
     * 持有指定权限码、且名下没有指定角色编码岗位的全部员工ID（去重）。
     *
     * <p>与上一条的区别只在 NOT EXISTS：超管为应急处置持业务权限码（sql/412），
     * 按权限码圈业务催办接收人时要按角色编码把它排除，否则业务提醒全落超管。
     */
    @Select("SELECT DISTINCT p.employee_id FROM sys_menu m " +
            "INNER JOIN sys_role_menu rm ON m.id = rm.menu_id " +
            "INNER JOIN sys_employee_post p ON rm.role_id = p.role_id " +
            "WHERE m.permission = #{permission} AND m.del_flag = 0 " +
            "AND NOT EXISTS (SELECT 1 FROM sys_employee_post ep " +
            "INNER JOIN sys_role er ON er.id = ep.role_id " +
            "WHERE ep.employee_id = p.employee_id AND er.role_code = #{excludeRoleCode} AND er.del_flag = 0)")
    List<Long> selectEmployeeIdsByPermissionExcludingRole(@Param("permission") String permission,
                                                          @Param("excludeRoleCode") String excludeRoleCode);

    /**
     * 某员工名下岗位是否被授予指定权限码（计数，排班资质闸用）。
     *
     * <p>与 {@link #selectEmployeeIdsByPermission(String)} 同一条关联链，只换成「按人计数」：
     * 排班保存是单行操作，没必要把全院持码人员捞回来再逐个比对。
     */
    @Select("SELECT COUNT(1) FROM sys_menu m " +
            "INNER JOIN sys_role_menu rm ON m.id = rm.menu_id " +
            "INNER JOIN sys_employee_post p ON rm.role_id = p.role_id " +
            "WHERE m.permission = #{permission} AND m.del_flag = 0 " +
            "AND p.employee_id = #{employeeId}")
    int countEmployeePermission(@Param("employeeId") Long employeeId, @Param("permission") String permission);
}
