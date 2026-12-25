-- =====================================================================
-- 675 护理部干事(10044)补护理排班录入码 nursing:schedule:add
-- ---------------------------------------------------------------------
-- 现状 5 个无病区护士长(10021)的门诊/平台科室：在岗护理为住院护士(10014)/门诊分诊
-- 护士(10020)，无持护士长岗者，仿真铺班兜底到护理部干事(10044，调度员)。
-- 10044 data_scope=1 全院可见，但原有排班权限只有 nursing:schedule:list，
-- 批量铺班/提交周排班端点要求 nursing:schedule:add（@PreAuthorize 码闸，
-- 403「没有权限访问」），整周草稿建不起来。
-- 按真实医院分工：护理部干事/调度员是全院护理排班的执行统筹岗，协助护士长录班、
-- 调班、补位；代录无护士长在岗的门诊/平台科室周排班归口合理。本次只补录入码 add，
-- 审核发布仍由护理部主任(10039)持 audit 码完成，提交人与审核人不同，不自审。
-- 覆盖单元：
--   19580039 麻醉医学中心、19580068 发热门诊、19580069 肠道门诊、
--   19580072 体检科、19580074 预防保健科
-- 不新增人员、不新建病区；仅补一条角色-菜单授权。
-- 同步：铺底 sys_role_menu.sql；变更后清 Redis 角色权限缓存 his:perm:role:10044。
-- =====================================================================

DELETE FROM `sys_role_menu` WHERE `role_id` = 34 AND `menu_id` = 2650;

INSERT INTO `sys_role_menu`
  (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
VALUES
  (9223122300000000210, 34, 2650, 'sql675', NOW(), 'sql675', NOW(), 1, 1);

COMMIT;

-- 回查：期望 1 行 permission = nursing:schedule:add
-- SELECT rm.role_id, r.role_code, m.id, m.permission
--   FROM sys_role_menu rm JOIN sys_role r ON r.id=rm.role_id JOIN sys_menu m ON m.id=rm.menu_id
--  WHERE rm.role_id=34 AND m.id=2650;
