-- 538-监控大屏菜单回补系统管理员
-- 现场：2026-12-16 16:49:45 在「角色管理 → 菜单权限」保存系统管理员(role_id=1)时，saveRoleMenu 走整表替换
--       （先删该角色全部关联行再按提交的 id 集合插回），同批提交里没带「监控大屏」整支，
--       导致 role 1 的 300 行里 0 行命中 3770000000000000101 子树，侧边栏与路由守卫一起把 /iot-gas 收敛掉。
--       同一次保存还丢了在院患者(3000000000000000301)、护士长手册(8920614350000000001)、
--       报告审核 2 个按钮(4450000000000000101/102)、取药队列(3540000000000000101) 等，本脚本只回补大屏这一支。
-- 依据：docs/02-铺底基础数据/01-系统基础（…）/sys_role_menu.sql 中 role 1 原本持有该支（377 + 9 页）；
--       sys_menu 里该 10 个节点 del_flag=0、status=1，全部在树上。
-- 回滚：
--   DELETE FROM sys_role_menu WHERE role_id = 1
--     AND menu_id IN (3770000000000000101, 3570000000000000101, 3590000000000000101, 3640000000000000101,
--                     3680000000000000101, 3750000000000000101, 3860000000000000101,
--                     4530000000000000101, 4530000000000000102, 4530000000000000103)
--     AND id BETWEEN 5380000000000000001 AND 5380000000000000010;
-- 执行后需清权限缓存：redis-cli -h 192.168.88.132 DEL 掉 his:perm:role:* （否则最长 10 分钟才生效）。

SET NAMES utf8mb4;

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT * FROM (
    SELECT 5380000000000000001 AS id, 1 AS role_id, 3770000000000000101 AS menu_id, '超级管理员' AS create_by, NOW() AS create_time, '超级管理员' AS update_by, NOW() AS update_time, 1 AS create_by_id, 1 AS update_by_id
    UNION ALL SELECT 5380000000000000002, 1, 3570000000000000101, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
    UNION ALL SELECT 5380000000000000003, 1, 3590000000000000101, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
    UNION ALL SELECT 5380000000000000004, 1, 3640000000000000101, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
    UNION ALL SELECT 5380000000000000005, 1, 3680000000000000101, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
    UNION ALL SELECT 5380000000000000006, 1, 3750000000000000101, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
    UNION ALL SELECT 5380000000000000007, 1, 3860000000000000101, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
    UNION ALL SELECT 5380000000000000008, 1, 4530000000000000101, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
    UNION ALL SELECT 5380000000000000009, 1, 4530000000000000102, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
    UNION ALL SELECT 5380000000000000010, 1, 4530000000000000103, '超级管理员', NOW(), '超级管理员', NOW(), 1, 1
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

-- 回查：期望 10 行
-- SELECT menu_id FROM sys_role_menu WHERE role_id = 1
--   AND menu_id IN (3770000000000000101,3570000000000000101,3590000000000000101,3640000000000000101,3680000000000000101,
--                   3750000000000000101,3860000000000000101,4530000000000000101,4530000000000000102,4530000000000000103);
