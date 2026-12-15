-- ============================================================================
-- 514-临床路径岗位授权按真实医院分工归位
-- 现状问题：607（专项质控·临床路径只读）、2165（模板维护与发布）、2166（入径/变异/完成/退径）
--           全压在「病案质控员」一个角色上，医生站看不到路径台账、医生不能入径，
--           等于质控员既编模板又替临床入径。
-- 真实分工（三级医院通行）：
--   模板编写 → 科室（科主任/科室路径管理员）；审核发布 → 医务科；入径与变异登记 → 主管医生；
--   质控办（病案质控员）做代录与统计。
-- 本次授权（只加不减，保证既有演示账号不断功能）：
--   607   → 医生(2)、急诊医生(8)
--   2166  → 医生(2)、急诊医生(8)、科主任(27)
--   2165  → 医务科管理员(26)、科主任(27)
-- 幂等：按 (role_id, menu_id) 唯一键判重，主键段 9222000000000000001 起。
-- 执行后需清权限缓存：his:perm:role:*（TTL 10 分钟）或重新登录。
-- ============================================================================
SET NAMES utf8mb4;

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9222000000000000001, 2, 607, '医务科', now(), '医务科', now(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 2 AND `menu_id` = 607);
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9222000000000000002, 8, 607, '医务科', now(), '医务科', now(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 8 AND `menu_id` = 607);
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9222000000000000003, 2, 2166, '医务科', now(), '医务科', now(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 2 AND `menu_id` = 2166);
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9222000000000000004, 8, 2166, '医务科', now(), '医务科', now(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 8 AND `menu_id` = 2166);
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9222000000000000005, 27, 2166, '医务科', now(), '医务科', now(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 27 AND `menu_id` = 2166);
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9222000000000000006, 26, 2165, '医务科', now(), '医务科', now(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 26 AND `menu_id` = 2165);
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9222000000000000007, 27, 2165, '医务科', now(), '医务科', now(), 1, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 27 AND `menu_id` = 2165);

