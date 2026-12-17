-- 560-检验项目字典写权限收口（检验技师只读 · 字典不改价）
-- 背景：
--   1. 检验项目字典（菜单 405）此前没有任何按钮码，页面新增/编辑/删除/明细按钮未做 v-perm 控制；
--      后端 laboratoryUpsert / detailUpsert 错挂检查项目字典的 medtech:inspectionItems:add / delete，
--      检验技师(11) 只看得到菜单也能看到写按钮，点击才 403。
--   2. 检查/检验项目字典编辑弹框里的「价格」由字典维护人直接改，绕开了价格管理（物价员调价单）。
-- 方案：
--   1. 新增检验项目字典按钮码：medtech:laboratoryItems:add / medtech:laboratoryItems:delete（挂 405 下）。
--   2. 写权限只授医技人员(6，同时维护检查项目字典)；检验技师(11) 保持只读。
--   3. 后端实验室接口改挂 medtech:laboratoryItems:*；字典 upsert 不再写 price，价格唯一入口仍是
--      「价格管理」（物价员 40，finance:price:edit）。
-- 幂等：sys_menu 按 id / menu_key / permission 三重 NOT EXISTS 守卫；sys_role_menu 按 (role_id, menu_id) 守卫。
-- 影响：sys_menu +2 行，sys_role_menu +2 行。执行后需清权限缓存：his:perm:role:*。

START TRANSACTION;

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                     is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by,
                     update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 5490000000000000001, '检验项目字典-新增', 405, 1, 3, NULL, NULL,
       'medtech.laboratoryItems:add', NULL, 'medtech:laboratoryItems:add',
       0, 1, 1, 0, 1, 'admin', '2026-12-17 20:00:00', 'sql560', '2026-12-17 20:00:00', 0, NULL, 1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 5490000000000000001
                    OR menu_key = 'medtech.laboratoryItems:add'
                    OR permission = 'medtech:laboratoryItems:add');

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon, permission,
                     is_frame, is_cache, open_type, is_visible, status, create_by, create_time, update_by,
                     update_time, del_flag, remark, create_by_id, update_by_id)
SELECT 5490000000000000002, '检验项目字典-删除', 405, 3, 3, NULL, NULL,
       'medtech.laboratoryItems:delete', NULL, 'medtech:laboratoryItems:delete',
       0, 1, 1, 0, 1, 'admin', '2026-12-17 20:00:00', 'sql560', '2026-12-17 20:00:00', 0, NULL, 1, 1
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 5490000000000000002
                    OR menu_key = 'medtech.laboratoryItems:delete'
                    OR permission = 'medtech:laboratoryItems:delete');

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time,
                          create_by_id, update_by_id)
SELECT 4870000000000000101, 6, m.id, 'sql560', '2026-12-17 20:00:00', 'sql560', '2026-12-17 20:00:00', 1, 1
  FROM sys_menu m
 WHERE m.permission = 'medtech:laboratoryItems:add'
   AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 6 AND rm.menu_id = m.id)
   AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 4870000000000000101);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time,
                          create_by_id, update_by_id)
SELECT 4870000000000000102, 6, m.id, 'sql560', '2026-12-17 20:00:00', 'sql560', '2026-12-17 20:00:00', 1, 1
  FROM sys_menu m
 WHERE m.permission = 'medtech:laboratoryItems:delete'
   AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 6 AND rm.menu_id = m.id)
   AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE id = 4870000000000000102);

COMMIT;

-- 回查 1：检验项目字典按钮两行已落库
-- SELECT id, menu_name, parent_id, permission FROM sys_menu
--  WHERE parent_id = 405 AND menu_type = 3 AND del_flag = 0;
-- 回查 2：写权限只给 6，检验技师 11 没有写按钮
-- SELECT m.permission, GROUP_CONCAT(rm.role_id ORDER BY rm.role_id) roles
--   FROM sys_menu m LEFT JOIN sys_role_menu rm ON rm.menu_id = m.id
--  WHERE m.permission IN ('medtech:laboratoryItems:add', 'medtech:laboratoryItems:delete')
--  GROUP BY m.permission;
-- 回查 3：检验技师仍保留检验项目字典只读入口（405）
-- SELECT role_id, menu_id FROM sys_role_menu WHERE role_id = 11 AND menu_id = 405;