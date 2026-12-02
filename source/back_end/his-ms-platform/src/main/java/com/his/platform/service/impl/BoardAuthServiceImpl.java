package com.his.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.his.common.exception.BusinessException;
import com.his.platform.dto.BoardAuthSaveDTO;
import com.his.platform.entity.SysMenu;
import com.his.platform.entity.SysRole;
import com.his.platform.entity.SysRoleMenu;
import com.his.platform.mapper.SysMenuMapper;
import com.his.platform.mapper.SysRoleMapper;
import com.his.platform.mapper.SysRoleMenuMapper;
import com.his.platform.service.BoardAuthService;
import com.his.platform.service.RolePermissionCache;
import com.his.platform.service.UserIdentityCache;
import com.his.platform.vo.BoardAuthMatrixVO;
import com.his.platform.vo.BoardRoleGrantVO;
import com.his.platform.vo.BoardScreenVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 大屏授权实现
 *
 * <p>三段只读口径：
 * ① 屏 = 大屏目录（377…101）下 del_flag=0/status=1 的页面菜单，按 sort_order 排；
 * ② 勾选 = sys_role_menu 里该角色在这段菜单上的行；
 * ③ 管理员固定全选：库里不给管理员写这段授权（写了也会被这条规则忽略），
 *    侧边栏对管理员恒显示全部屏，避免「管理员误清空后自己进不去」。
 */
@Service
@RequiredArgsConstructor
public class BoardAuthServiceImpl implements BoardAuthService {

    /** 大屏目录 */
    private static final Long BOARD_ROOT_ID = 3770000000000000101L;
    /** 系统管理员：恒可见全部大屏，不参与配置 */
    private static final String ADMIN_ROLE_CODE = "10012";

    private final SysMenuMapper sysMenuMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysRoleMenuMapper sysRoleMenuMapper;
    private final RolePermissionCache rolePermissionCache;
    private final UserIdentityCache userIdentityCache;

    @Override
    public BoardAuthMatrixVO matrix() {
        List<BoardScreenVO> screens = screens();
        Set<Long> screenIds = screens.stream().map(BoardScreenVO::getId).collect(Collectors.toSet());

        List<SysRole> roles = sysRoleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getDelFlag, 0)
                .eq(SysRole::getStatus, 1)
                .orderByAsc(SysRole::getSortOrder)
                .orderByAsc(SysRole::getId));

        Map<Long, List<Long>> granted = new HashMap<>();
        if (!screenIds.isEmpty()) {
            List<SysRoleMenu> rows = sysRoleMenuMapper.selectList(new LambdaQueryWrapper<SysRoleMenu>()
                    .in(SysRoleMenu::getMenuId, screenIds));
            for (SysRoleMenu row : rows) {
                granted.computeIfAbsent(row.getRoleId(), k -> new ArrayList<>()).add(row.getMenuId());
            }
        }

        List<BoardRoleGrantVO> rows = new ArrayList<>();
        for (SysRole role : roles) {
            BoardRoleGrantVO row = new BoardRoleGrantVO();
            row.setRoleId(role.getId());
            row.setRoleCode(role.getRoleCode());
            row.setRoleName(role.getRoleName());
            boolean admin = ADMIN_ROLE_CODE.equals(role.getRoleCode());
            row.setFixedAll(admin);
            row.setMenuIds(admin ? new ArrayList<>(screenIds) : granted.getOrDefault(role.getId(), new ArrayList<>()));
            rows.add(row);
        }

        BoardAuthMatrixVO matrix = new BoardAuthMatrixVO();
        matrix.setBoardRootId(BOARD_ROOT_ID);
        matrix.setScreens(screens);
        matrix.setRoles(rows);
        return matrix;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(BoardAuthSaveDTO saveDTO) {
        SysRole role = sysRoleMapper.selectById(saveDTO.getRoleId());
        if (role == null || Integer.valueOf(1).equals(role.getDelFlag())) {
            throw new BusinessException("角色不存在");
        }
        if (ADMIN_ROLE_CODE.equals(role.getRoleCode())) {
            throw new BusinessException("系统管理员固定可见全部大屏，无需配置");
        }

        Set<Long> screenIds = screens().stream().map(BoardScreenVO::getId).collect(Collectors.toSet());
        // 只认大屏目录下的屏 id，前端传别的菜单 id 一律丢弃（否则这个页面就成了绕过整套菜单授权的后门）
        List<Long> selected = (saveDTO.getMenuIds() == null ? List.<Long>of() : saveDTO.getMenuIds())
                .stream().filter(screenIds::contains).distinct().collect(Collectors.toList());

        // 大屏这段的旧授权整体换掉；该角色其他菜单的行不动
        Set<Long> scope = new HashSet<>(screenIds);
        scope.add(BOARD_ROOT_ID);
        sysRoleMenuMapper.delete(new LambdaQueryWrapper<SysRoleMenu>()
                .eq(SysRoleMenu::getRoleId, saveDTO.getRoleId())
                .in(SysRoleMenu::getMenuId, scope));

        if (!selected.isEmpty()) {
            // 有屏就必须带上目录：侧边栏只渲染目录，目录没授等于整段看不见（450 踩过）
            insertRoleMenu(role.getId(), BOARD_ROOT_ID);
            for (Long menuId : selected) {
                insertRoleMenu(role.getId(), menuId);
            }
        }

        rolePermissionCache.invalidate(role.getRoleCode());
        userIdentityCache.invalidateAll();
    }

    private List<BoardScreenVO> screens() {
        List<SysMenu> menus = sysMenuMapper.selectList(new LambdaQueryWrapper<SysMenu>()
                .eq(SysMenu::getParentId, BOARD_ROOT_ID)
                .eq(SysMenu::getMenuType, 2)
                .eq(SysMenu::getDelFlag, 0)
                .eq(SysMenu::getStatus, 1)
                .orderByAsc(SysMenu::getSortOrder)
                .orderByAsc(SysMenu::getId));
        List<BoardScreenVO> list = new ArrayList<>();
        for (SysMenu menu : menus) {
            BoardScreenVO vo = new BoardScreenVO();
            vo.setId(menu.getId());
            vo.setMenuName(menu.getMenuName());
            vo.setPath(menu.getPath());
            vo.setSortOrder(menu.getSortOrder());
            list.add(vo);
        }
        return list;
    }

    private void insertRoleMenu(Long roleId, Long menuId) {
        SysRoleMenu row = new SysRoleMenu();
        row.setRoleId(roleId);
        row.setMenuId(menuId);
        sysRoleMenuMapper.insert(row);
    }
}
