-- 470 补页面父级授权：信息科/检验技师打开「患者中心 → 患者主索引 / 检验项目白话词典」
SET NAMES utf8mb4;

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047201, 33, 700, 'sql470', 'sql470' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 33 AND x.menu_id = 700);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by)
SELECT 9210000000000047202, 11, 700, 'sql470', 'sql470' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 11 AND x.menu_id = 700);

-- 回滚：DELETE FROM sys_role_menu WHERE create_by = 'sql470';
