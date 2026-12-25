package com.his.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.his.platform.entity.SysMenu;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 菜单Mapper
 */
@Mapper
public interface SysMenuMapper extends BaseMapper<SysMenu> {

    @Select("SELECT DISTINCT m.* FROM sys_menu m " +
            "INNER JOIN sys_role_menu rm ON m.id = rm.menu_id " +
            "INNER JOIN sys_employee_post ur ON rm.role_id = ur.role_id " +
            "WHERE ur.employee_id = #{employeeId} AND m.del_flag = 0 AND m.status = 1 " +
            // is_visible=0 的菜单不进侧栏：目录合并后旧目录保留在库里、按隐藏处理，靠这一条真正生效
            "AND m.is_visible = 1 " +
            // 兜底键必须带 id：sort_order 允许并列，只按它排时并列行的顺序取决于执行计划
            "ORDER BY m.sort_order, m.id")
    List<SysMenu> selectMenusByEmployeeId(@Param("employeeId") Long employeeId);

    /**
     * 按「员工 + 当前角色」查询菜单
     * <p>
     * 权限口径：菜单展示跟随**当前角色**（JWT 里带 currentRole，切换角色会换 token），
     * 而不是员工全部角色的并集。并集会让多角色员工（如同时挂医生 + 药剂师）越权看到
     * 另一个角色的菜单，「切换角色」也就失去意义。
     * <p>
     * 返回结果里可能同时含菜单与它的一级目录，交由调用方 buildMenuTree 组装。
     */
    @Select("SELECT DISTINCT m.* FROM sys_menu m " +
            "INNER JOIN sys_role_menu rm ON m.id = rm.menu_id " +
            "INNER JOIN sys_employee_post ur ON rm.role_id = ur.role_id " +
            "INNER JOIN sys_role r ON r.id = ur.role_id " +
            "WHERE ur.employee_id = #{employeeId} AND r.role_code = #{roleCode} " +
            "AND r.del_flag = 0 AND r.status = 1 " +
            "AND m.del_flag = 0 AND m.status = 1 " +
            "AND m.is_visible = 1 " +
            "ORDER BY m.sort_order, m.id")
    List<SysMenu> selectMenusByEmployeeIdAndRole(@Param("employeeId") Long employeeId,
                                                 @Param("roleCode") String roleCode);

    /**
     * 「员工 + 当前角色」拿到的全部权限码：**不过滤 is_visible**。
     *
     * <p>可见菜单树用来画侧栏，权限码集合用来判「这个按钮能不能点」。按钮行 252/488 是
     * is_visible=0（菜单管理里新增按钮默认不显示），拿可见树去算权限集就会把这些码全丢掉，
     * 前端 hasPermission 恒 false，权限里明明允许的动作被渲染成只读。
     */
    @Select("SELECT DISTINCT m.permission FROM sys_menu m " +
            "INNER JOIN sys_role_menu rm ON m.id = rm.menu_id " +
            "INNER JOIN sys_employee_post ur ON rm.role_id = ur.role_id " +
            "INNER JOIN sys_role r ON r.id = ur.role_id " +
            "WHERE ur.employee_id = #{employeeId} AND r.role_code = #{roleCode} " +
            "AND r.del_flag = 0 AND r.status = 1 " +
            "AND m.del_flag = 0 AND m.status = 1 " +
            "AND m.permission IS NOT NULL AND m.permission <> ''")
    List<String> selectPermsByEmployeeIdAndRole(@Param("employeeId") Long employeeId,
                                                @Param("roleCode") String roleCode);

    /** 员工没挂角色时的兜底：按员工取全部角色的权限码，口径同上（不过滤 is_visible）。 */
    @Select("SELECT DISTINCT m.permission FROM sys_menu m " +
            "INNER JOIN sys_role_menu rm ON m.id = rm.menu_id " +
            "INNER JOIN sys_employee_post ur ON rm.role_id = ur.role_id " +
            "WHERE ur.employee_id = #{employeeId} " +
            "AND m.del_flag = 0 AND m.status = 1 " +
            "AND m.permission IS NOT NULL AND m.permission <> ''")
    List<String> selectPermsByEmployeeId(@Param("employeeId") Long employeeId);
}
