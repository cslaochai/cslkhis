-- ----------------------------
-- 507 手术室护士（role 32）开放「编码字典」只读
--
-- 背景：术式准入目录现实里由手术室提交、病案室定编码，护士长需要自查术式有没有码。
--       角色 32 此前没有「医疗质量与病案」目录的任何授权，故一并授父目录 29700 —— 只是侧边栏出现该一级目录，
--       其下仅可见「编码字典」一项（607/604/602/608/610/609/2159/29626/614/613/616/1136/617 均未授权，不会露出）。
-- 只授查看：1141 新增/修改、1142 删除 一律不给，护士不加码、不改码。
-- 附带补漏：信息科管理员 33 缺父目录 29700 授权（505 只授了页面与按钮），同批补上。
--
-- 幂等：按 (role_id, menu_id) 判重；主键取 9223 段 + role_id*10 + 1/2/0，与 505/506 不撞。
-- 跑完回查：
--   SELECT role_id, menu_id FROM sys_role_menu WHERE role_id IN (32,33) AND menu_id IN (29700,1140,1141,1142);
-- 授权后清权限缓存（his:perm:role:* TTL 10min）。
-- ----------------------------
SET NAMES utf8mb4;

-- 1) 父目录：仅为了让「医疗质量与病案」这个一级入口出现
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000000000321, 32, 29700, 'sql507', now(), 'sql507', now(), 0, 0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 32 AND `menu_id` = 29700);

-- 2) 页面：编码字典（只读）
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000000000322, 32, 1140, 'sql507', now(), 'sql507', now(), 0, 0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 32 AND `menu_id` = 1140);

-- 3) 补漏：信息科管理员 33 在 505 里只授了 1140/1141/1142，没授父目录 29700，菜单挂不上（回查发现 目录=0）。
--    只补目录授权，不涉及页面权限变动。
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000000000330, 33, 29700, 'sql507', now(), 'sql507', now(), 0, 0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 33 AND `menu_id` = 29700);
