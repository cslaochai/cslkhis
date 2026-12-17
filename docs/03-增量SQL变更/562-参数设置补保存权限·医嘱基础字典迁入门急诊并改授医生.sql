-- 562-参数设置补保存权限·医嘱基础字典迁入门急诊并改授医生
-- 背景：
--   1) 参数设置 6 个页签均为代码固定渲染，但页签内「保存配置」按钮与后端保存接口统一挂
--      system:config:add(2158)。信息科管理员(33) 只有页面权限 1105、缺 2158，导致各页签无保存入口。
--   2) 医嘱基础字典(2383) 挂在系统管理(1100)下，且只授给了系统管理员(1) 与信息科管理员(33)。
--      该菜单属于门（急）诊管理业务字典，应迁到 200 下并交给医生角色(2)维护，信息科管理员收回。
-- 影响：
--   sys_role_menu +4/-3 行（33 加 2158 删 2383/2384/2386；2 加 2383/2384/2386）
--   sys_menu 1 行：2383 parent_id 1100→200、sort_order 42→12
-- 幂等：授权按 NOT EXISTS 判重插入，删除按 (role_id, menu_id) 幂等。
-- 执行后清权限缓存：DEL his:perm:role:10043 his:perm:role:10012，并清 his:user:identity:*。

START TRANSACTION;

-- 1) 信息科管理员(33) 补「参数设置-新增」按钮(2158)
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5620000000000000001, 33, 2158, 'sql562', NOW(), 'sql562', NOW(), 0, 0
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 33 AND menu_id = 2158);

-- 2) 医嘱基础字典(2383) 由 系统管理(1100) 迁入 门（急）诊管理(200)，排在末尾
UPDATE sys_menu
   SET parent_id = 200, sort_order = 12, update_by = 'sql562', update_time = NOW()
 WHERE id = 2383 AND del_flag = 0;

-- 3) 信息科管理员(33) 收回 医嘱基础字典 页面/新增/删除
DELETE FROM sys_role_menu
 WHERE role_id = 33
   AND menu_id IN (2383, 2384, 2386);

-- 4) 医生(2) 授 医嘱基础字典 页面/新增/删除（2385 编辑按钮已下线，页内编辑走 add 码）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5620000000000000002, 2, 2383, 'sql562', NOW(), 'sql562', NOW(), 0, 0
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 2383);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5620000000000000003, 2, 2384, 'sql562', NOW(), 'sql562', NOW(), 0, 0
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 2384);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 5620000000000000004, 2, 2386, 'sql562', NOW(), 'sql562', NOW(), 0, 0
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = 2386);

COMMIT;

-- 回查 1：2383 已在 200 下且 sort_order=12
-- SELECT id, parent_id, sort_order FROM sys_menu WHERE id = 2383;
-- 回查 2：信息科管理员 33 有 2158、无 2383/2384/2386；医生 2 有 2383/2384/2386
-- SELECT role_id, menu_id FROM sys_role_menu WHERE (role_id=33 AND menu_id IN (2158,2383,2384,2386)) OR (role_id=2 AND menu_id IN (2383,2384,2386));