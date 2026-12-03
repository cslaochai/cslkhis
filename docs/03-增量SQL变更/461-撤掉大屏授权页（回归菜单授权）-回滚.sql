-- 461 回滚：恢复「系统管理 → 大屏授权」页与管理员授权
-- 前置：前端 BoardAuthView / 路由 / api 与后端 BoardAuth* 需一并恢复（见 455 提交），
--       否则菜单会指向一个不存在的页面。
-- 幂等：菜单行按 id 复位；授权行按 (role_id, menu_id) 去重插入。

UPDATE sys_menu
   SET del_flag = 0, status = 1, is_visible = 1, update_by = 'system', update_time = NOW()
 WHERE id IN (4550000000000000101, 4550000000000000102, 4550000000000000103);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time,
                           create_by_id, update_by_id)
SELECT x.id, 1, x.menu_id, 'system', NOW(), 'system', NOW(), 1, 1
FROM (
    SELECT 4610000000000010001 AS id, 4550000000000000101 AS menu_id
    UNION ALL SELECT 4610000000000010002, 4550000000000000102
    UNION ALL SELECT 4610000000000010003, 4550000000000000103
) x
WHERE NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm
    WHERE rm.role_id = 1 AND rm.menu_id = x.menu_id
);

-- 执行后清 Redis his:perm:*。
