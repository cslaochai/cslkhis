-- ============================================================================
-- 614 收费员/前台导诊的患者主档权限补齐（门诊建卡建档）
-- ----------------------------------------------------------------------------
-- 现象：门诊输液仿真（cssimlab InfusionRunner）第一步「建档」调
--       POST /patient/patientUpsert 返回「没有权限访问」，输液站待接单队列长期为空。
--       InfusionRunner 用收费员（cashier，role_code 10015）做建档，因为真实医院
--       初诊患者是先到收费处/建卡窗口办就诊卡，再挂号。
--
-- 根因：PatientController 的注释已经写明行业口径——
--       「鉴权只认 patient:list … 按行业口径只给建档与检索岗（前台导诊/收费/药房/体检前台/管理员）」，
--       但库里实际只授了 701(patient:list) 给 1/5/7/13/43，2105(patient:add) 只给了 43。
--       收费员（role_id 4，role_code 10015）patient:* 一个都没有，与注释承诺的口径不符。
--       前台导诊（role_id 7，role_code 10018）remark 写着「患者建档与信息更正」，同样只有 list。
--
-- 本次补齐：
--   1) 收费员 role 4：701 patient:list + 2105 patient:add
--      —— 建卡窗口必须能查重（list）再建档（add）。
--   2) 前台导诊 role 7：2105 patient:add + 2106 patient:edit
--      —— 与角色 remark「患者建档与信息更正」对齐；导诊不挂号、不收费，故不给其他码。
--
-- 不动的：药剂师(5)/临床药师(13)/体检前台(43) 现有授权保持原样；护士仍不拿这张全院台账
--         （选患者走 /patient/selectListPage，对登录岗开放）。
--
-- 执行后必须刷新权限缓存：POST /api/system/role/refreshAllPermissionCache（admin）
-- 幂等：WHERE NOT EXISTS。
-- ============================================================================

START TRANSACTION;

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time)
SELECT 9223000000006140001, 4, 701, 'sql614', 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 4 AND menu_id = 701);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time)
SELECT 9223000000006140002, 4, 2105, 'sql614', 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 4 AND menu_id = 2105);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time)
SELECT 9223000000006140003, 7, 2105, 'sql614', 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 7 AND menu_id = 2105);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, create_time)
SELECT 9223000000006140004, 7, 2106, 'sql614', 0, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 7 AND menu_id = 2106);

COMMIT;

-- 回查：应返回 4 行（role 4 两条、role 7 两条）
-- SELECT rm.role_id, r.role_name, rm.menu_id, m.permission
-- FROM sys_role_menu rm JOIN sys_role r ON r.id = rm.role_id JOIN sys_menu m ON m.id = rm.menu_id
-- WHERE rm.id BETWEEN 9223000000006140001 AND 9223000000006140004 ORDER BY rm.id;
