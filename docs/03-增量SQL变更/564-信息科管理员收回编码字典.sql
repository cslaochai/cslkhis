-- 564-信息科管理员收回编码字典
-- 背景：编码字典（ICD-10 诊断码 / ICD-9-CM-3 手术码）维护主体是病案室编码员(14)，信息科管理员(33) 是运维岗，
--       不应看到也不应进入该菜单。当前 33 仍挂着「医疗质量与病案(29700) / 编码字典(1140)」两条授权（只读）。
-- 方案：物理删除角色 33 的 1140、29700 两条授权（29700 下 33 只授了 1140 这一个子菜单，删完 29700 成为空目录，一并收回）。
--       14 病案编码员已持有 1140/1141/1142 全量授权，不动。
--       1 系统管理员、15 病案质控员、26 医务科管理员、32 手术室护士 仍保留 1140 只读（无 1141/1142）。
-- 幂等：按 (role_id, menu_id) 物理删（sys_role_menu 无 del_flag），可重复执行。
-- 影响：sys_role_menu -2 行。执行后需清权限缓存：DEL his:perm:role:10043。

START TRANSACTION;

DELETE FROM sys_role_menu
 WHERE role_id = 33
   AND menu_id IN (1140, 1141, 1142, 29700);

COMMIT;

-- 回查 1：角色 33 已无编码字典与空父目录授权（应返回 0）
-- SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 33 AND menu_id IN (1140, 1141, 1142, 29700);
-- 回查 2：编码字典全量授权只留 14 可写、1/15/26/32 只读
-- SELECT role_id, menu_id FROM sys_role_menu WHERE menu_id IN (1140, 1141, 1142) ORDER BY menu_id, role_id;