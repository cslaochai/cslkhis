-- 554-系统管理员角色补齐全部菜单授权
-- 背景：系统管理员（sys_role.role_code=10012，id=1）的菜单全靠 sys_role_menu 逐条绑定，
--       后续新增的菜单/按钮若没单独给 role 1 补绑定，管理员就看不到（如 8930000000000000000 手术间管理、
--       在院患者、取药队列、财务结算、物资设备、院感与公卫、营养膳食、远程医疗、药品与药事 6 个子目录等）。
--       实测管理员只绑了 301 条，全库有效菜单（del_flag=0 且 status=1）660 条，缺 359 条（14 目录 + 16 页面 + 329 按钮）。
-- 方案：把当前全部有效菜单一次性补绑给系统管理员（按 (role_id, menu_id) 判重，可重复执行）。
-- 影响：sys_role_menu 新增 359 行（role_id = 1，id 段 9223000000000554001 起）。
-- 执行后需清权限缓存：his:perm:role:*（或等 TTL 10 分钟）。

START TRANSACTION;

INSERT INTO sys_role_menu
  (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000554000 + ROW_NUMBER() OVER (ORDER BY m.sort_order, m.id),
       1, m.id, 'sql554', NOW(), 'sql554', NOW(), 1, 1
FROM sys_menu m
WHERE m.del_flag = 0
  AND m.status = 1
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.id
  );

COMMIT;

-- 回查：
-- SELECT COUNT(*) AS admin_menus FROM sys_role_menu rm JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE rm.role_id = 1 AND m.del_flag = 0 AND m.status = 1;  -- 期望 = 全库有效菜单数（当前 660）