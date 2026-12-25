-- 678-对账差异管理员只读 + 合规审核 AI 判定独立授权
-- 两件事：
--  ① 收回系统管理员（10012）的「对账差异-处理」（finance:insuranceReconcile:edit）授权：
--     管理员在台账里只做核对与追责，处置结论必须由医保结算员落；管理员保留 list 仍可逐笔看详情。
--  ② 新建按钮权限 finance:complianceAudit:ai（挂在医保合规审核台账 1012 下），只授医保结算员（10027）：
--     「AI 证据判定」是审核执行人的动作，管理员看结论即可，不给入口。
-- 注意：后端权限码走 Redis 缓存 his:perm:role:{roleCode}（TTL 10 分钟），执行后必须清
--       his:perm:role:10012 与 his:perm:role:10027，否则界面看不到变化。
-- 幂等：删除按 role+menu 精确条件；插入前 NOT EXISTS。

-- ① 收回管理员处置权
DELETE FROM sys_role_menu
WHERE role_id = (SELECT id FROM sys_role WHERE role_code = '10012' AND del_flag = 0)
  AND menu_id = '9210000000000079101';

-- ② AI 证据判定按钮权限承载行
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, open_type, is_visible, status, create_by, create_time,
                      update_by, update_time, del_flag, create_by_id, update_by_id)
SELECT '9210000000000079200', '合规审核-AI证据判定', '1012', 1, 3, NULL, NULL, 'finance.complianceAudit:ai', NULL,
       'finance:complianceAudit:ai', 0, 1, 1, 0, 1, 'sql678', NOW(), 'sql678', NOW(), 0, '1', '1'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE permission = 'finance:complianceAudit:ai');

-- 只授医保结算员
INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT (SELECT COALESCE(MAX(id), 0) + 1 FROM sys_role_menu), r.id, '9210000000000079200'
FROM sys_role r
WHERE r.role_code = '10027' AND r.del_flag = 0
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = '9210000000000079200');

-- 执行后清缓存：
--   redis-cli -h 192.168.88.132 -a 123456 -n 0 DEL his:perm:role:10012 his:perm:role:10027
-- 复核（管理员应只剩 list、结算员应多出 :ai）：
--   SELECT r.role_code, m.permission FROM sys_role_menu rm
--   JOIN sys_role r ON r.id = rm.role_id JOIN sys_menu m ON m.id = rm.menu_id
--   WHERE m.permission LIKE 'finance:insuranceReconcile%' OR m.permission LIKE 'finance:complianceAudit%'
--   ORDER BY m.permission, r.role_code;
