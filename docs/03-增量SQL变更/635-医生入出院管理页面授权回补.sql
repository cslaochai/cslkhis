-- 635 医生（role_id=2）回补「入出院管理」页面 301
-- 背景：479 的注释写明「只给医生（role_id=2）页面 301 + 修改 2016」，但库内 role 2 只有 2016，
--       缺 301（入出院管理 /inpatient 页面）——医生被路由守卫挡在页面外，
--       出院办理与出院记录表单在界面上没有入口（只能靠接口调用）。
--       2016（ipd:inpatient:edit）、2023（ipd:record:edit）role 2 均已具备，缺的只是页面本身。
-- 口径：只补页面 301；不给 2015（医生不在护士站办入院）。

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9210000000000063501, 2, 301, 'sql635', NOW(), 'sql635', NOW(), 0, 0
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 2 AND `menu_id` = 301);

-- 回查
-- SELECT rm.id, rm.role_id, m.id AS menu_id, m.menu_name, m.permission
-- FROM sys_role_menu rm JOIN sys_menu m ON m.id = rm.menu_id
-- WHERE rm.role_id = 2 AND rm.menu_id IN (301, 2015, 2016, 2023);
