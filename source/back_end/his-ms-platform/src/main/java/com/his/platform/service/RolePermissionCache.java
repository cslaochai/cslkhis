package com.his.platform.service;

import java.util.List;

public interface RolePermissionCache {

    public static final String KEY_PREFIX = "his:perm:role:";

    /**
     * 角色 + 岗位科室 → 权限码集合。
     *
     * <p>必须带科室：专科菜单（sys_menu.module_code 非空）按科室开通（sys_department.module_scope），
     * 同一角色在不同科室拿到的码不同，只按角色缓存会串味。deptId 为 null 时按 0 缓存，
     * 结果 = 不含任何专科码（fail-closed）。
     */
    List<String> permissionsOfRole(String roleCode, Long deptId);

    void invalidate(String roleCode);

    void invalidateAll();
}
