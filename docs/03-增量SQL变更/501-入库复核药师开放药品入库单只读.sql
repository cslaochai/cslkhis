-- 501 入库复核药师开放药品入库单只读
--
-- 背景：药品入库单生成后自动进「药事复核（药剂师 / 临床药师或签）」流程，
--       复核人要能点开单据看批号 / 效期 / 数量才敢审（统一待办里的「单据」按钮跳 /drug-inbound）。
--       当前药剂师(10016)、临床药师(10024) 没有任何入库单页面权限，点「单据」会被路由守卫挡回。
--
-- 口径：只授「供应链管理」29815 + 「药品入库单」506 两个菜单节点（menu_type=1/2，页面级），
--       **不授** 2078 入库单-修改 / 2079 入库单-删除 按钮码 → 药师在页面上只能看，不能改不能删。
--
-- 幂等：按 (role_id, menu_id) 判重，可重复执行。

SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO `sys_role_menu`
(`id`, `role_id`, `menu_id`, `create_by`, `create_by_id`, `create_time`, `update_by`, `update_by_id`, `update_time`)
SELECT * FROM (
    SELECT 921000000000000507 AS id, 5 AS role_id, 29815 AS menu_id, 'sql501' AS create_by, 1 AS create_by_id,
           NOW() AS create_time, 'sql501' AS update_by, 1 AS update_by_id, NOW() AS update_time
    UNION ALL SELECT 921000000000000508, 5, 506, 'sql501', 1, NOW(), 'sql501', 1, NOW()
    UNION ALL SELECT 921000000000000509, 13, 29815, 'sql501', 1, NOW(), 'sql501', 1, NOW()
    UNION ALL SELECT 921000000000000510, 13, 506, 'sql501', 1, NOW(), 'sql501', 1, NOW()
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` rm WHERE rm.role_id = t.role_id AND rm.menu_id = t.menu_id);

COMMIT;

-- 回查（应为 4 行：role 5/13 × menu 29815/506）
-- SELECT rm.role_id, r.role_name, rm.menu_id, m.menu_name
--   FROM sys_role_menu rm JOIN sys_role r ON r.id = rm.role_id JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE rm.role_id IN (5, 13) AND rm.menu_id IN (29815, 506);