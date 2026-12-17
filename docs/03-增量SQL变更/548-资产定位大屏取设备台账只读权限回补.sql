-- 548-资产定位大屏取设备台账只读权限回补
-- 现场：2026-12-17 系统管理员(role_id=1, role_code=10012)打开 /iot-assets，页头红条
--       "Request failed with status code 403"；控制台指向 POST /api/equipment/equipment/listPage。
-- 原因：该接口 @PreAuthorize("hasAuthority('asset:equipment:list')")，权限码挂在菜单 902「设备管理」上，
--       902 只授给了设备科(role 39)，系统管理员没有 → 大屏补设备编码/型号/维保时被拦。
-- 依据：资产定位大屏（3750000000000000101）本身已授 role 1；大屏只读台账摘要，管理员理应可见。
--       只补权限码所在节点 902，不补其父 800：userMenus 以 parent_id=0 为根建树，
--       孤儿节点不会出现在侧边栏，因此不会给管理员多出一个「设备管理」入口。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE role_id = 1
--     AND menu_id = 902 AND id = 5480000000000000001;
-- 执行后需清权限缓存：redis-cli -h 192.168.88.132 DEL his:perm:role:10012（否则最长 10 分钟才生效）。

SET NAMES utf8mb4;

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT * FROM (
    SELECT 5480000000000000001 AS id, 1 AS role_id, 902 AS menu_id, '超级管理员' AS create_by, NOW() AS create_time, '超级管理员' AS update_by, NOW() AS update_time, 1 AS create_by_id, 1 AS update_by_id
) t
WHERE NOT EXISTS (
        SELECT 1 FROM `sys_role_menu` x WHERE x.role_id = t.role_id AND x.menu_id = t.menu_id
    )
  AND NOT EXISTS (
        SELECT 1 FROM `sys_role_menu` y WHERE y.id = t.id
    )
  AND EXISTS (
        SELECT 1 FROM `sys_menu` m WHERE m.id = t.menu_id AND m.del_flag = 0 AND m.status = 1
    );

-- 回查：期望 1 行
-- SELECT menu_id FROM sys_role_menu WHERE role_id = 1 AND menu_id = 902;
