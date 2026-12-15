-- ----------------------------
-- 506 编码字典迁入「医疗质量与病案」，并按病案岗位重新授权
--
-- 背景：505 把 1140 编码字典挂在了「系统管理」1100 下，只授给已拥有字典管理的角色 1/33。
--       真实 HIS 里 ICD-10 诊断码与 ICD-9-CM-3 手术码的维护主体是病案室编码员，信息科只兜底，
--       管理员默认全量可见。挂在系统管理下，业务岗位（病案室）永远看不到，位置也不对。
-- 本文件只改菜单归属、同级排序与授权；不动码表数据、不动 505 已经建的三行菜单。
--
-- 变更：
--   1) 1140 父级 1100 → 29700（医疗质量与病案），排在「病案管理 609」之后；
--      29700 下 2159/29626/614/613/616/1136 依次后移一位（只改展示顺序，无业务含义）。
--   2) 授权：14 病案编码员 = 页 + 新增/修改 + 删除；15 病案质控员、26 医务科管理员 = 只读页；
--      1 系统管理员、33 信息科管理员 沿用 505 已授的全量。三个角色均已有 29700 父目录授权，无需补父级。
--
-- 幂等：UPDATE 写死目标值可重复跑；role_menu 插入按 (role_id, menu_id) 判重。
-- 跑完回查：
--   SELECT id, menu_name, parent_id, sort_order FROM sys_menu WHERE parent_id = 29700 ORDER BY sort_order;
--   SELECT role_id, menu_id FROM sys_role_menu WHERE menu_id IN (1140,1141,1142) ORDER BY role_id, menu_id;
-- 授权后必须清权限缓存（his:perm:role:* TTL 10min），否则新授权不生效。
-- ----------------------------
SET NAMES utf8mb4;

-- 1) 同级后移：病案管理(6) 之后的条目各 +1，给编码字典腾出 7
UPDATE `sys_menu` SET `sort_order` = 8,  `update_by` = 'sql506', `update_time` = now() WHERE `id` = 2159  AND `sort_order` = 7;
UPDATE `sys_menu` SET `sort_order` = 9,  `update_by` = 'sql506', `update_time` = now() WHERE `id` = 29626 AND `sort_order` = 8;
UPDATE `sys_menu` SET `sort_order` = 10, `update_by` = 'sql506', `update_time` = now() WHERE `id` = 614   AND `sort_order` = 9;
UPDATE `sys_menu` SET `sort_order` = 11, `update_by` = 'sql506', `update_time` = now() WHERE `id` = 613   AND `sort_order` = 10;
UPDATE `sys_menu` SET `sort_order` = 12, `update_by` = 'sql506', `update_time` = now() WHERE `id` = 616   AND `sort_order` = 11;
UPDATE `sys_menu` SET `sort_order` = 13, `update_by` = 'sql506', `update_time` = now() WHERE `id` = 1136  AND `sort_order` = 12;

-- 2) 编码字典归位：系统管理 1100 → 医疗质量与病案 29700，sort 7（紧跟病案管理 609）
UPDATE `sys_menu`
SET `parent_id` = 29700, `sort_order` = 7, `update_by` = 'sql506', `update_time` = now()
WHERE `id` = 1140;

-- 3) 授权：病案编码员 14 全量（页 + 新增/修改 + 删除）
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000000000141, 14, 1140, 'sql506', now(), 'sql506', now(), 0, 0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 14 AND `menu_id` = 1140);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000000000142, 14, 1141, 'sql506', now(), 'sql506', now(), 0, 0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 14 AND `menu_id` = 1141);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000000000143, 14, 1142, 'sql506', now(), 'sql506', now(), 0, 0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 14 AND `menu_id` = 1142);

-- 4) 授权：病案质控员 15、医务科管理员 26 只读（查码、核对口径，不改码表）
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000000000151, 15, 1140, 'sql506', now(), 'sql506', now(), 0, 0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 15 AND `menu_id` = 1140);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000000000261, 26, 1140, 'sql506', now(), 'sql506', now(), 0, 0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 26 AND `menu_id` = 1140);
