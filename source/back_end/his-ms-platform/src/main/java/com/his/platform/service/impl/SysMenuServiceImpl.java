package com.his.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.exception.BusinessException;
import com.his.common.util.TextUtil;
import com.his.platform.dto.MenuUpsertDTO;
import com.his.common.entity.CurrentUser;
import com.his.platform.entity.SysMenu;
import com.his.platform.mapper.SysMenuMapper;
import com.his.platform.service.RolePermissionCache;
import com.his.platform.service.SysMenuService;
import com.his.platform.service.UserIdentityCache;
import com.his.common.utils.UserUtils;
import com.his.platform.vo.MenuVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SysMenuServiceImpl extends ServiceImpl<SysMenuMapper, SysMenu> implements SysMenuService {

    private final SysMenuMapper sysMenuMapper;
    private final RolePermissionCache rolePermissionCache;
    private final UserIdentityCache userIdentityCache;

    /**
     * 门户目录下「不按角色授权、登录即见」的固定入口（菜单 id）。
     * 只有这三个：工作台 101 / 统一待办 29654 / 急诊值班表 29605。
     * 门户下其余菜单仍严格按 sys_role_menu 判定 —— 例如「我的排班」9210000000000015001
     * 是护士本人的班次（nursing:schedule:self），曾被旧逻辑「门户下的子菜单全补给每个人」
     * 摊给了所有角色：医务部主任侧栏出现「我的排班」，点进去接口 403。
     */
    private static final Set<Long> PORTAL_ALWAYS_ENTRY_IDS = Set.of(101L, 29654L, 29605L);

    @Override
    public List<MenuVO> tree() {
        List<SysMenu> allMenus = sysMenuMapper.selectList(
                new LambdaQueryWrapper<SysMenu>().orderByAsc(SysMenu::getSortOrder)
                        .orderByAsc(SysMenu::getId));
        List<MenuVO> voList = allMenus.stream().map(this::toVO).collect(Collectors.toList());
        return buildMenuTree(voList, 0L);
    }

    @Override
    public MenuVO getInfo(Long menuId) {
        SysMenu menu = sysMenuMapper.selectById(menuId);
        return toVO(menu);
    }

    @Override
    public List<MenuVO> userMenus() {
        CurrentUser user = UserUtils.getCurrentUser();
        if (Objects.isNull(user)) {
            return Collections.emptyList();
        }
        String roleCode = user.getCurrentRole();
        // 专科菜单按「当前岗位科室」判开通，与权限码同一口径（见 SysMenuMapper#DEPT_MODULE_COND）
        Long deptId = user.getDeptId();
        List<SysMenu> menus = TextUtil.hasText(roleCode)
                ? sysMenuMapper.selectMenusByEmployeeIdAndRole(user.getEmployeeId(), roleCode, deptId)
                : sysMenuMapper.selectMenusByEmployeeId(user.getEmployeeId(), deptId);
        List<MenuVO> voList = mergeWithPortalEntries(menus).stream().map(this::toVO).collect(Collectors.toList());
        return buildMenuTree(voList, 0L);
    }

    /**
     * 权限码集合只认「拿到了哪些码」，与是否显示在侧栏无关：不过滤 is_visible，
     * 也不合并门户固定入口（那是侧栏入口，不是动作权限）。
     */
    @Override
    public List<String> userPerms() {
        CurrentUser user = UserUtils.getCurrentUser();
        if (Objects.isNull(user)) {
            return Collections.emptyList();
        }
        String roleCode = user.getCurrentRole();
        Long deptId = user.getDeptId();
        List<String> perms = TextUtil.hasText(roleCode)
                ? sysMenuMapper.selectPermsByEmployeeIdAndRole(user.getEmployeeId(), roleCode, deptId)
                : sysMenuMapper.selectPermsByEmployeeId(user.getEmployeeId(), deptId);
        return perms.stream().filter(TextUtil::hasText).distinct().sorted().collect(Collectors.toList());
    }

    /**
     * 门户入口区（工作台 / 统一待办 / 急诊值班）不按角色授权过滤：这几项是登录后第一眼要用的入口，
     * 角色没被授就整片看不见等于「登进来没门」。只补 PORTAL_ALWAYS_ENTRY_IDS 白名单里的行，
     * 且必须 is_visible=1、status=1（被隐藏的如 102 消息中心不会被复活）；
     * 门户下其余菜单（如「我的排班」）以及门户外的菜单一律仍按 sys_role_menu 判定。
     */
    private List<SysMenu> mergeWithPortalEntries(List<SysMenu> granted) {
        List<SysMenu> portal = lambdaQuery()
                .in(SysMenu::getId, PORTAL_ALWAYS_ENTRY_IDS)
                .eq(SysMenu::getIsVisible, 1)
                .eq(SysMenu::getStatus, 1)
                .list();
        Set<Long> grantedIds = granted.stream().map(SysMenu::getId).collect(Collectors.toCollection(HashSet::new));
        List<SysMenu> merged = new ArrayList<>(granted);
        portal.stream().filter(menu -> grantedIds.add(menu.getId())).forEach(merged::add);
        merged.sort(Comparator.comparing(SysMenu::getSortOrder, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(SysMenu::getId));
        return merged;
    }

    @Override
    public String upsert(MenuUpsertDTO upsertDTO) {
        SysMenu menu = new SysMenu();
        BeanUtils.copyProperties(upsertDTO, menu);
        if (menu.getId() == null) {
            sysMenuMapper.insert(menu);
            // 菜单新增会改变各角色可见的按钮集合，全量失效
            rolePermissionCache.invalidateAll();
            userIdentityCache.invalidateAll();
            return "新增成功";
        }
        sysMenuMapper.updateById(menu);
        // 菜单的权限码可能被改了:所有角色的权限集合都可能变化,全量失效(角色数级,量小)
        rolePermissionCache.invalidateAll();
        userIdentityCache.invalidateAll();
        return "修改成功";
    }

    @Override
    public void delete(Long menuId) {
        Long childCount = sysMenuMapper.selectCount(new LambdaQueryWrapper<SysMenu>()
                .eq(SysMenu::getParentId, menuId));
        if (childCount > 0) {
            throw new BusinessException("该菜单下有子菜单，不能删除");
        }

        sysMenuMapper.deleteById(menuId);
        // 菜单没了,持有它的角色权限集合变小,全量失效
        rolePermissionCache.invalidateAll();
        userIdentityCache.invalidateAll();
    }

    private MenuVO toVO(SysMenu menu) {
        if (menu == null) {
            return null;
        }
        MenuVO vo = new MenuVO();
        BeanUtils.copyProperties(menu, vo);
        return vo;
    }

    private List<MenuVO> buildMenuTree(List<MenuVO> menus, Long parentId) {
        return menus.stream()
                .filter(menu -> parentId.equals(menu.getParentId()))
                .peek(menu -> menu.setChildren(buildMenuTree(menus, menu.getId())))
                .collect(Collectors.toList());
    }
}
