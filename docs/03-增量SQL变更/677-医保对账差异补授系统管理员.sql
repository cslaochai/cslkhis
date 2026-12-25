-- 677-医保对账差异补授系统管理员（差异台账可见·可处理）
-- 背景：医保对账差异台账（menu 9210000000000079100）与处理按钮（9210000000000079101）
--       此前只授 role 16（医保结算员 10027），系统管理员（10012）既无菜单也无「医保结算」页签，
--       差异数据只能由结算员一人处置，人员不在岗即成死账。本文件补授系统管理员兜底权。
-- 注意：后端角色权限码走 Redis 缓存（his:perm:role:{roleCode}，TTL 10 分钟），执行后必须清缓存
--       `DEL his:perm:role:10012`，否则要等 10 分钟才生效（已实测：清前 264 个码、清后 266 个码）。
-- 幂等：`NOT EXISTS` 判重 + 主键取 MAX(id)+1。

INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT (SELECT COALESCE(MAX(id), 0) + 1 FROM sys_role_menu), r.id, '9210000000000079100'
FROM sys_role r
WHERE r.role_code = '10012' AND r.del_flag = 0
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = '9210000000000079100');

INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT (SELECT COALESCE(MAX(id), 0) + 1 FROM sys_role_menu), r.id, '9210000000000079101'
FROM sys_role r
WHERE r.role_code = '10012' AND r.del_flag = 0
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = '9210000000000079101');

-- 执行后（同一维护窗口内）清缓存：
--   redis-cli -h 192.168.88.132 -a 123456 -n 0 DEL his:perm:role:10012
-- 复核：
--   SELECT m.id, m.menu_name, m.permission FROM sys_role_menu rm
--   JOIN sys_menu m ON m.id = rm.menu_id
--   WHERE rm.role_id = (SELECT id FROM sys_role WHERE role_code = '10012') AND m.parent_id = 4106;
