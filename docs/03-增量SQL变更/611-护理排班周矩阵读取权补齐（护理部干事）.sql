-- =====================================================================
-- 611-护理排班周矩阵读取权补齐（护理部干事 10044）
-- =====================================================================
-- 背景：610 把 /nursing/schedule/listPage 从 isAuthenticated() 收紧为
--       hasAnyAuthority('nursing:schedule:list','nursing:schedule:self')。
--       收紧本身是对的（护士只该看本人、护士长看本科室），但漏了「护理部干事」：
--       没有本科室护士长账号的科室（如 610 新建的门诊输液室/门诊治疗室）在降级
--       护理调配员(10044)兜底铺班时，第一步读周矩阵就 403：
--       simlab nurse-roster lastRun = {"code":500,"message":"读取周矩阵失败：没有权限访问（HTTP 403）"}
--
-- 判断依据：10044 的职责就是「全院护理排班兜底 + 备案」，看周矩阵是履职前提，
--           原本一条护理菜单都没有属历史漏授（role 28 科室排班员只管医生/门诊排班，
--           不该给它护理排班；10044 是护理部口径，应该给）。
--
-- 只补 331（查看/list）。审核发布(2981)仍归科护士长 10040 / 护理部主任 10039，
-- 备案(29610)不在本次范围。
-- =====================================================================

START TRANSACTION;

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id)
SELECT 9223000000006110001, 34, 331, 'admin', 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 34 AND menu_id = 331);

COMMIT;

-- ---------------------------------------------------------------------
-- 回查（应有 1 行：role 34 / menu 331 / nursing:schedule:list）
-- ---------------------------------------------------------------------
-- SELECT rm.role_id, r.role_name, rm.menu_id, m.menu_name, m.permission
--   FROM sys_role_menu rm
--   JOIN sys_role r ON r.id = rm.role_id
--   JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE m.permission = 'nursing:schedule:list'
--  ORDER BY rm.role_id;
