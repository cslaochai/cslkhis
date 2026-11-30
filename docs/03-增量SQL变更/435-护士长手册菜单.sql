-- 435 护理管理 → 护士长手册（病区级管理视角聚合页）
--
-- 背景：护士长的菜单被零散堆了 38 个（434 已收到 33），但一个「管理视角」都没有：
-- 床位/人力/质量/风险患者/器械包 散在五个页面，护士长每天要点五遍。
-- 本页只做聚合与跳转，不新增统计口径（全部取既有看板接口，见 views/nurse/NurseLeadBoard.vue 的注释）。
--
-- 菜单挂在「护理管理」330 下、sort 1（排在 VTE / 质控之前）。
-- 只授 role 1（管理员，用于配菜单/排查）与 role 10（护士长）：
--   护理部主任(29)/科护士长(30) 的主岗位科室是护理部/片区这种"没有床位的管理节点"，
--   本页的床位与器械包是按岗位科室收口的，授给他们只会看到一排 0，反而误导。
--
-- ⚠ BIGINT 陷阱：menu/grant id 均为 19 位，一律写带引号的字符串（裸数字经 JS number 会坍缩）。

SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO `sys_menu`
(`id`, `parent_id`, `menu_name`, `menu_type`, `path`, `component`, `menu_key`, `permission`, `sort_order`,
 `icon`, `is_cache`, `is_frame`, `is_visible`, `status`, `remark`, `create_by`, `create_time`, `update_by`, `update_time`,
 `create_by_id`, `update_by_id`, `del_flag`)
SELECT '8920614350000000001', '330', '护士长手册', 2, '/nurse-lead', 'nurse/NurseLeadBoard', 'nursing.leadBoard',
       'nursing:leadBoard:view', 1, 'Notebook', 0, 0, 1, 1,
       '病区级管理视角：在院/床位使用率、今日在岗、四条质量指标、VTE 高危与漏评、本科室器械包在途',
       'sql435', NOW(), 'sql435', NOW(), 0, 0, 0
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = '8920614350000000001')
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `menu_key` = 'nursing.leadBoard');

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT '8920614350000000011', 1, '8920614350000000001', 'sql435', NOW(), 'sql435', NOW(), 0, 0
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 1 AND `menu_id` = '8920614350000000001');

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT '8920614350000000012', 10, '8920614350000000001', 'sql435', NOW(), 'sql435', NOW(), 0, 0
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 10 AND `menu_id` = '8920614350000000001');

COMMIT;

-- 执行后：清权限缓存 his:perm:role:10012 / :10021（或全量 DEL his:perm:role:*）
