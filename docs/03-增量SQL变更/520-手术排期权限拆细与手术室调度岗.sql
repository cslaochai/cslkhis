-- ============================================================================
-- 520-手术排期权限拆细与手术室调度岗（手术管理）
-- 现状问题：ipd:surgery:edit 一个码同时管「排台 / 术前核对 / 开台 / 登记完成 / 改申请」，
--           麻醉医师与手术室护士拿到的是同一套写权限；而真实医院排台主责是手术室调度。
-- 本次变更：
--   ① 拆出 4 个职责按钮码：ipd:surgery:schedule / preopCheck / start / finish；
--      ipd:surgery:edit 收窄为「修改申请」；
--   ② 新增角色 45「手术室调度」（排台/改期 + 定版 + 列表，不给审批）；
--   ③ 授权：手术室护士(32) 四个新码全给；麻醉医师(31) 保留核对/开台/完成，不再排台；
--      手术室调度(45) 给页面 + 排台(111) + 定版(102)；
--   ④ 演示岗位：高淑敏(8999000000000093007) 兼岗 45（非主岗，仅麻醉科）。
-- 幂等：菜单三道键判重（id / permission / menu_key）；角色按 id/role_code 判重；授权按 (role_id, menu_id) 判重。
-- 执行后需清缓存：his:perm:role:* 与 his:user:identity:*（TTL 10 分钟）或重新登录。
-- ============================================================================
SET NAMES utf8mb4;

-- ----------------------------
-- 1. 拆细手术排期职责按钮码
-- ----------------------------
INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000111, '手术排台', 306, 3, 3, NULL, NULL, 'ipd.surgery.schedule', NULL, 'ipd:surgery:schedule', 0, 0, 1, 1, 1, 'sql520', now(), 'sql520', now(), 0, '排台与改期（手术室调度/手术室护士）', 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 8930000000000000111)
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'ipd:surgery:schedule')
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `menu_key` = 'ipd.surgery.schedule');

INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000112, '术前核对', 306, 4, 3, NULL, NULL, 'ipd.surgery.preopCheck', NULL, 'ipd:surgery:preopCheck', 0, 0, 1, 1, 1, 'sql520', now(), 'sql520', now(), 0, '术前必核项核对（手术室护士/麻醉医师）', 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 8930000000000000112)
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'ipd:surgery:preopCheck')
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `menu_key` = 'ipd.surgery.preopCheck');

INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000113, '手术开台', 306, 5, 3, NULL, NULL, 'ipd.surgery.start', NULL, 'ipd:surgery:start', 0, 0, 1, 1, 1, 'sql520', now(), 'sql520', now(), 0, '登记实际开台时间（手术室护士/麻醉医师）', 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 8930000000000000113)
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'ipd:surgery:start')
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `menu_key` = 'ipd.surgery.start');

INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000114, '手术完成登记', 306, 6, 3, NULL, NULL, 'ipd.surgery.finish', NULL, 'ipd:surgery:finish', 0, 0, 1, 1, 1, 'sql520', now(), 'sql520', now(), 0, '登记完成并回写首页与手术记录（手术室护士/麻醉医师）', 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 8930000000000000114)
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `permission` = 'ipd:surgery:finish')
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `menu_key` = 'ipd.surgery.finish');

-- ----------------------------
-- 2. 手术室调度岗
-- ----------------------------
INSERT INTO `sys_role` (`id`, `role_code`, `role_name`, `role_type`, `staff_type`, `data_scope`, `sort_order`, `status`, `sign_required`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 45, '10055', '手术室调度', 1, 2, 1, 50, 1, 0, 'sql520', now(), 'sql520', now(), 0, '手术室排程调度岗：负责手术排台与改期、护理人力安排、排台定版；不审批、不写病历。', 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_role` WHERE `id` = 45)
  AND NOT EXISTS (SELECT 1 FROM `sys_role` WHERE `role_code` = '10055');

-- ----------------------------
-- 3. 按钮与页面授权
-- ----------------------------
-- 3.1 手术室调度(45)：页面 306 + 排台 111 + 定版 102
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000311, 45, 306, 'sql520', now(), 'sql520', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 45 AND `menu_id` = 306);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000312, 45, 8930000000000000111, 'sql520', now(), 'sql520', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 45 AND `menu_id` = 8930000000000000111);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000313, 45, 8930000000000000102, 'sql520', now(), 'sql520', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 45 AND `menu_id` = 8930000000000000102);

-- 3.2 手术室护士(32)：四个新码全给（原 edit 能力中性迁移）
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000314, 32, 8930000000000000111, 'sql520', now(), 'sql520', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 32 AND `menu_id` = 8930000000000000111);
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000315, 32, 8930000000000000112, 'sql520', now(), 'sql520', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 32 AND `menu_id` = 8930000000000000112);
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000316, 32, 8930000000000000113, 'sql520', now(), 'sql520', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 32 AND `menu_id` = 8930000000000000113);
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000317, 32, 8930000000000000114, 'sql520', now(), 'sql520', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 32 AND `menu_id` = 8930000000000000114);

-- 3.3 麻醉医师(31)：术前核对 / 开台 / 完成；排台收回（排台归手术室调度）
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000318, 31, 8930000000000000112, 'sql520', now(), 'sql520', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 31 AND `menu_id` = 8930000000000000112);
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000319, 31, 8930000000000000113, 'sql520', now(), 'sql520', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 31 AND `menu_id` = 8930000000000000113);
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000320, 31, 8930000000000000114, 'sql520', now(), 'sql520', now(), 1, 1 FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 31 AND `menu_id` = 8930000000000000114);

-- ----------------------------
-- 4. 演示岗位：高淑敏兼 手术室调度（非主岗）
-- ----------------------------
INSERT INTO `sys_employee_post` (`id`, `employee_id`, `role_id`, `dept_id`, `is_primary`, `effective_date`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000450, 8999000000000093007, 45, 19580039, 0, CURDATE(), 'sql520', now(), 'sql520', now(), 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_employee_post` WHERE `employee_id` = 8999000000000093007 AND `role_id` = 45 AND `dept_id` = 19580039);

-- 回查：
-- SELECT id, menu_name, permission FROM sys_menu WHERE id BETWEEN 8930000000000000111 AND 8930000000000000114;
-- SELECT role_id, menu_id FROM sys_role_menu WHERE role_id IN (45, 32, 31) AND menu_id IN (306, 8930000000000000111, 8930000000000000112, 8930000000000000113, 8930000000000000114, 8930000000000000102);
-- SELECT * FROM sys_role WHERE id = 45;
-- SELECT * FROM sys_employee_post WHERE employee_id = 8999000000000093007;