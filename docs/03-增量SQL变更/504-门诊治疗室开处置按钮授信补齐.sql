-- =====================================================================
-- 504-门诊治疗室「开处置」按钮授信补齐（急诊医生 / 科主任 / 系统管理员）
-- 背景：539 号只给 role 2「医生」授了 206+2012，实际只落了 2012（206 那条静默丢失）。
--       今日就诊中患者分布在 role 2 医生(58)、role 27 科主任(14)、role 8 急诊医生(7)，
--       后两者 permissions 里没有 opd:treatmentStation:add → 医生站「开处置」按钮不显示，
--       表现为「上游没数据 / 没人用」。
-- 口径：治疗室页面（206 列表）仍只给 门诊护士(9) 与 系统管理员(1)，属护士工作站；
--       医生侧只要隐藏按钮码 2012（menu_type=3, is_visible=0，不会在侧栏长出菜单）。
-- 幂等：按 (role_id, menu_id) 判重，重放 0 行。
-- =====================================================================

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time)
SELECT 5040000000000000001, 1, 2012, 'sql504', NOW()
WHERE EXISTS (SELECT 1 FROM sys_role WHERE id = 1)
  AND EXISTS (SELECT 1 FROM sys_menu WHERE id = 2012)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 2012)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 5040000000000000001);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time)
SELECT 5040000000000000002, 8, 2012, 'sql504', NOW()
WHERE EXISTS (SELECT 1 FROM sys_role WHERE id = 8)
  AND EXISTS (SELECT 1 FROM sys_menu WHERE id = 2012)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 8 AND menu_id = 2012)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 5040000000000000002);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time)
SELECT 5040000000000000003, 27, 2012, 'sql504', NOW()
WHERE EXISTS (SELECT 1 FROM sys_role WHERE id = 27)
  AND EXISTS (SELECT 1 FROM sys_menu WHERE id = 2012)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 2012)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 5040000000000000003);

-- 补 539 丢掉的 role 2「医生」的 206 列表（医生开单后要能回看本患者处置单；206 已存在则跳过）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time)
SELECT 5040000000000000004, 2, 206, 'sql504', NOW()
WHERE EXISTS (SELECT 1 FROM sys_role WHERE id = 2)
  AND EXISTS (SELECT 1 FROM sys_menu WHERE id = 206)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 206)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 5040000000000000004);
