-- 623-系统管理员补授临床路径维护/执行按钮码
-- 背景：专项质控的「临床路径」页签按按钮码收口（路径模板/变异分析 = qc:clinicalPath:add，
--      在径管理/不入径登记 = qc:clinicalPath:edit）。2165/2166 原先只授给病案质控员/医务科管理员/
--      科主任/医生/急诊医生，系统管理员手里只有页面码 qc:clinicalPath:list，收口后四页签全部隐藏，
--      进专项质控是一片空白。系统管理员是全院运维角色，按「菜单即权限」补授两个按钮码。
-- 幂等：已存在则跳过（uk_role_menu 唯一键）。

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time)
SELECT 6232165000000000001, 1, 2165, 'admin', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 2165);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time)
SELECT 6232166000000000001, 1, 2166, 'admin', NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 2166);