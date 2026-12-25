-- 683 补授设备与供应室管理员「手术管理」目录
--
-- 起因：679/681 给 设备与供应室管理员(10049) 授了「手术间管理」页面(8930000000000000001) 与
--       两个按钮码(8930000000000000002/3)，但漏了它的父目录「手术管理」(29810)。
--       菜单树按 parent 收敛，父目录没授权 → 子节点被丢弃：设备科侧栏看不到「手术间管理」，
--       直接敲 /surgery-rooms 被路由守卫弹回首页（表现就是「给了权限却进不去」）。
-- 做法：补授目录 29810（目录本身不带权限码，只当容器）。

SET NAMES utf8mb4;

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 9223000000000683001, r.id, 29810, 'sql683', NOW(), 'sql683', NOW(), 1, 1
FROM sys_role r WHERE r.role_code = '10049'
ON DUPLICATE KEY UPDATE update_by = 'sql683', update_time = NOW();
