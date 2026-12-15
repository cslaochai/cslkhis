-- =====================================================================
-- 518-急诊交班清零按岗位归位（医生交班的权限缺口）
-- 日期：2026-12-15
--
-- 问题：急诊医生站点了「交班清零」→ 提交必然 403，交班台账永远是空的。
--   前端按钮码：opd:emergencyDoctor:edit（医生角色有）
--   后端接口码：opd:emergency:handover（只有「急诊分诊护士」role 44 有）
--   两个码错配的后果不只是点不动：医生交班是整个功能的主场景
--  （清单口径 = 本科室未闭环 ∧（无人指派 ∨ 挂我名下），护士交班时一条也查不出），
--   而分诊护士能交班却看不见医生名下的人 —— 于是 biz_emergency_handover 恒为 0 行。
--
-- 处置：保留后端码 opd:emergency:handover 作为唯一写权限（交班是写动作，码名带动作更准），
--   把该码授给「急诊医生」role 8；前端医生站按钮的 v-perm 同步改成同一个码
--  （EmergencyDoctorView.vue），从此按钮可见性与接口授权同源。
--
-- 归位后一次真实交班（周海永 白班下班 → 董雪洁 前夜班）：
--   44 条逐条点名，台账 EJ202612150001 落单，44 条明细，责任医生与叫号/挂号单一并换人。
-- =====================================================================

SET NAMES utf8mb4;

-- 幂等：按 (role_id, menu_id) 判重，权限码按 permission 反查，不写死 menu_id 之外的猜测
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 921000000000000502, 8, m.id, 'sql518', NOW(), 'sql518', NOW(), 1, 1
FROM `sys_menu` m
WHERE m.`permission` = 'opd:emergency:handover'
  AND m.`del_flag` = 0
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` rm WHERE rm.`role_id` = 8 AND rm.`menu_id` = m.id)
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` rm2 WHERE rm2.`id` = 921000000000000502);

-- 回查（应恰好 1 行：role 8 → 菜单 2601 急诊工作站-交班清零）
SELECT rm.`role_id`, r.`role_name`, rm.`menu_id`, m.`permission`
FROM `sys_role_menu` rm
JOIN `sys_menu` m ON m.`id` = rm.`menu_id`
JOIN `sys_role` r ON r.`id` = rm.`role_id`
WHERE m.`permission` = 'opd:emergency:handover'
ORDER BY rm.`role_id`;
