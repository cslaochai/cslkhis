-- 550 科主任（role_code=10037）补齐出院评估所需临床权限
-- 背景：出院评估草稿门槛 ipd:record:edit / ipd:order:add、签名门槛 ipd:record:edit，
--       代码已明确「科主任可代为主持」，但科主任角色此前只有 ipd:inpatient:edit，导致代签走不通。
-- 口径：与住院医生（10013）一致，补住院病历查看/新增/修改与住院医嘱新增。
-- id 段使用 2150000000000551 起，避免与并行会话占位冲突；唯一键 uk_role_menu 兜底重复执行。

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, update_by, update_by_id)
SELECT 2150000000000551, r.id, m.id, 'admin', 1, 'admin', 1
FROM sys_role r JOIN sys_menu m ON m.permission = 'ipd:record:list'
WHERE r.role_code = '10037'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = r.id AND x.menu_id = m.id);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, update_by, update_by_id)
SELECT 2150000000000552, r.id, m.id, 'admin', 1, 'admin', 1
FROM sys_role r JOIN sys_menu m ON m.permission = 'ipd:record:add'
WHERE r.role_code = '10037'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = r.id AND x.menu_id = m.id);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, update_by, update_by_id)
SELECT 2150000000000553, r.id, m.id, 'admin', 1, 'admin', 1
FROM sys_role r JOIN sys_menu m ON m.permission = 'ipd:record:edit'
WHERE r.role_code = '10037'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = r.id AND x.menu_id = m.id);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_by_id, update_by, update_by_id)
SELECT 2150000000000554, r.id, m.id, 'admin', 1, 'admin', 1
FROM sys_role r JOIN sys_menu m ON m.permission = 'ipd:order:add'
WHERE r.role_code = '10037'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = r.id AND x.menu_id = m.id);