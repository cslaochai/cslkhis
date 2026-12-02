-- 450 回滚：把「大屏」目录退回 449 的形态（顶层页面「大屏导航」）
--
-- 说明：449 的形态在侧边栏里本来就不显示（顶层页面被 Sidebar.toNavGroups 过滤），
-- 回滚等于恢复「大屏项在菜单里消失」的旧问题，只在确认不需要侧边栏入口时执行。

-- 1. 清掉 450 新增的两个页面菜单的授权（sys_role_menu 无 del_flag，物理删）
DELETE FROM sys_role_menu WHERE menu_id IN (4500000000000000101, 4500000000000000102);

-- 2. 两个页面菜单软删（sys_menu 有 del_flag，留行便于审计）
UPDATE sys_menu
   SET status = 0, del_flag = 1, update_by = 'system', update_time = NOW()
 WHERE id IN (4500000000000000101, 4500000000000000102);

-- 3. 377 退回 449 的形态：顶层页面「大屏导航」
UPDATE sys_menu
   SET menu_name = '大屏导航',
       menu_type = 2,
       path = '/board',
       component = 'board/BoardIndexView',
       menu_key = 'board.index',
       icon = 'Monitor',
       sort_order = 15,
       remark = '大屏导航（449 形态：顶层页面，侧边栏不显示）',
       update_by = 'system',
       update_time = NOW()
 WHERE id = 3770000000000000101;
