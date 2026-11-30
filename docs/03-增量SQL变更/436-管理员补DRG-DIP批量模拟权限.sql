-- 436 管理员补 DRG/DIP 批量模拟权限
-- 背景：DRG/DIP 分组模拟接口挂 report:drg:sim / report:dip:sim，菜单 9072/9074 原先只挂在
--       角色 10027（医保办职员），而该岗位当前没有任何在岗人员，导致仿真脚本用 admin 跑
--       批量入组一律 403「没有权限访问」，看板上的 DRG 结果长期停在种子数据。
-- 口径：分组模拟属于病案/医保统计岗的活，正式上线时应由病案统计岗持有；
--       本地开发环境给超管开一条代跑通道，避免仿真、联调被权限卡死。
-- 影响：仅追加两条角色-菜单映射，不动菜单、不动其他角色授权。

INSERT INTO sys_role_menu (id, role_id, menu_id, create_time)
SELECT (SELECT IFNULL(MAX(id), 0) + 1 FROM sys_role_menu t), 1, 9072, NOW()
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 9072);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_time)
SELECT (SELECT IFNULL(MAX(id), 0) + 2 FROM sys_role_menu t), 1, 9074, NOW()
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 9074);

-- 生效：权限码按角色缓存在 Redis（his:perm:role:<role_code>），改完要么等 10 分钟 TTL
--       自然过期，要么在角色管理里重新保存一次授权触发 invalidate。
