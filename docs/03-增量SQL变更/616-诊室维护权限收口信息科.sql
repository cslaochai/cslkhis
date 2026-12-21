-- 616 诊室维护权限收口到信息科
-- 背景：科室管理页「诊室维护」弹窗内的 新增诊室 / 建立关联 / 删除，属于维护动作，
--       只应给真正维护科室主数据的信息科管理员（role 33 信息科管理员）。
--       系统管理员（role 1）与门诊办管理员（role 25）此前被 613 顺带授予，现收回，只保留科室管理只读。
-- 关联按钮码：2116 org:clinicRoom:add（新增诊室 + 建立关联共用）、2117 org:clinicRoom:delete
-- 菜单 801 科室管理此前只授 role 1/25/26，信息科（33）连页面都进不去，本次一并补授（只读 + 三个动作）。

DELETE FROM sys_role_menu WHERE menu_id IN (2116, 2117) AND role_id IN (1, 25);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8610000000006160001, 33, 801, 'system', NOW(), 'system', NOW(), 0, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 33 AND menu_id = 801);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8610000000006160002, 33, 2116, 'system', NOW(), 'system', NOW(), 0, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 33 AND menu_id = 2116);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 8610000000006160003, 33, 2117, 'system', NOW(), 'system', NOW(), 0, 0 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 33 AND menu_id = 2117);
