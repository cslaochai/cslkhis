-- 590-监控大屏菜单移入顶栏观察台
--
-- 背景：
--   侧栏「监控大屏」（目录 3770000000000000101）下挂着 9 块屏，按角色授权后很多人看不到入口，
--   而大屏本来就是「全院谁都能抬头看一眼」的观察台。本次把整目录从侧栏撤掉，入口改为顶栏
--   一个屏幕图标（components/his/BoardConsole.vue）：点开全屏浮层，左侧屏清单、右侧整页。
--
-- 口径：
--   ① 只隐藏，不删行：sys_role_menu 里的授权、菜单管理里的配置都保留，回滚把 is_visible 改回 1 即可；
--   ② 访问能力不靠菜单：大屏页路由已挂 meta.standalone（router/index.js），路由守卫照常放行；
--      只读数据边界仍在服务端（各屏接口 isAuthenticated + 岗位科室收口），不放开任何写接口；
--   ③ 子菜单是两层结构（目录 → 页面），没有第三层，所以 parent_id 一条就够。
--
-- 回滚：
--   UPDATE sys_menu SET is_visible = 1 WHERE id = 3770000000000000101 OR parent_id = 3770000000000000101;

UPDATE sys_menu
SET is_visible = 0,
    update_by   = 'sql590',
    update_time = NOW()
WHERE del_flag = 0
  AND (id = 3770000000000000101
    OR parent_id = 3770000000000000101);

-- 回查：应全部 is_visible = 0（目录 + 其下全部页面，含早已隐藏/停用的历史行）
SELECT id, menu_name, parent_id, path, is_visible, status
FROM sys_menu
WHERE id = 3770000000000000101
   OR parent_id = 3770000000000000101
ORDER BY parent_id, sort_order, id;