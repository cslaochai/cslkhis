-- 488 护士入口改为「在院患者」
-- 背景：原菜单 301「入出院管理」同时给住院处和病区护士，两侧看到同一个名字、同一张表，职责分不清。
-- 口径：住院处（管理员）保留 301「入出院管理」，只做住院证收治/入院登记；
--       病区护士/护士长改挂新菜单「在院患者」，同一路由 /inpatient，页面按角色自动进入病区视角。
-- 影响：仅调整菜单可见名与授权，不改路由、不改接口、不改按钮权限码。

INSERT INTO sys_menu (id, parent_id, menu_name, menu_key, path, component, permission,
                      menu_type, is_visible, status, sort_order, remark, create_time, update_time, del_flag)
SELECT 3000000000000000301, 300, '在院患者', 'ipd.wardPatient', '/inpatient', 'inpatient/InpatientView',
       'ipd:inpatient:list', 2, 1, 1, 1, '病区护士站视角：本病区在院患者、腕带、换床、出院办理', NOW(), NOW(), 0
  FROM DUAL
 WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 3000000000000000301)
   AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_key = 'ipd.wardPatient');

INSERT INTO sys_role_menu (id, role_id, menu_id, create_time)
SELECT 3000000000000000400 + r.role_id, r.role_id, 3000000000000000301, NOW()
  FROM (SELECT 3 AS role_id UNION ALL SELECT 10) r
 WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = 3000000000000000301);

-- 护士/护士长不再看「入出院管理」；管理员保留
DELETE FROM sys_role_menu WHERE menu_id = 301 AND role_id IN (3, 10);