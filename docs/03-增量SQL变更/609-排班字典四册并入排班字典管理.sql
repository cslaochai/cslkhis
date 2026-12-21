-- ----------------------------
-- 609 排班字典四册并入「排班字典管理」
-- ----------------------------
-- 背景：
--   排班值守中心下原来平铺 14 个二级菜单，其中 4 个是纯配置（班次字典、公共工位、值班点位、
--   值班类型、人力配置标准），与「门诊排班」「护理排班」等业务入口同级，谁也分不清哪个是干活哪个是配置。
--   20261221 起：班次字典 / 公共工位 / 值班类型 / 值班点位 / 人力配置标准 五册合并到
--   「排班字典管理」（menu 2939, /shift-dict）做 Tab，其余 3 个菜单隐藏，只留这一个入口。
--
-- 配套前端（同批）：
--   views/schedule/ShiftDictView.vue    五册 Tab（新增值班类型/值班点位/人力配置标准三册）
--   router/index.js                     /duty-type、/duty-post、/staff-plan-rule 改为 redirect 到 /shift-dict?tab=xxx
--
-- 权限码不变：三个被隐藏菜单及其子按钮菜单仍然保留（权限码 Tab 内 v-perm / hasPerm 继续用），
-- 只是不再出现在侧栏。菜单隐藏后，原本只有这三个菜单的角色需要补授 2939，否则进不去页面。
--
-- 回滚：
--   UPDATE sys_menu SET is_visible = 1 WHERE id IN (2936, 2983, 2937);
--   DELETE FROM sys_role_menu WHERE menu_id = 2939 AND role_id IN (36, 26);

-- 1. 隐藏 3 个配置菜单（保留记录与权限码，侧栏不再出现）
UPDATE sys_menu SET is_visible = 0, update_by = 'system', update_time = NOW()
WHERE id IN (2936, 2983, 2937) AND del_flag = 0;

-- 2. 原来只挂这 3 个菜单、没有 2939 的角色补授「排班字典管理」
--    院办值班管理员(36)：值班类型 + 值班点位
--    医务科管理员(26)：人力配置标准
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by, create_time, update_time)
SELECT 9223000000006000101, 36, 2939, 'system', 'system', NOW(), NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 36 AND menu_id = 2939)
  AND EXISTS (SELECT 1 FROM sys_role r WHERE r.id = 36 AND r.del_flag = 0);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, update_by, create_time, update_time)
SELECT 9223000000006000102, 26, 2939, 'system', 'system', NOW(), NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 26 AND menu_id = 2939)
  AND EXISTS (SELECT 1 FROM sys_role r WHERE r.id = 26 AND r.del_flag = 0);

-- 3. 回查（手工执行时看这两条）
-- SELECT id, menu_name, is_visible FROM sys_menu WHERE id IN (2936, 2937, 2939, 2983);
-- SELECT rm.role_id, r.role_name, rm.menu_id, m.menu_name FROM sys_role_menu rm
--   JOIN sys_role r ON r.id = rm.role_id JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE rm.menu_id = 2939;
