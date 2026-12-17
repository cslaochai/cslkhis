-- 561-信息科管理员收回患者主索引
-- 背景：信息科管理员(33) 为系统运维岗、不办理业务，不应查看/维护患者主索引。
--       当前仍挂着「患者中心(700) / 患者主索引(702)」与修改(2107)、删除(2108)按钮码，
--       登录后侧边栏能看到患者主索引并可直接读患者档案。
-- 方案：物理删除角色 33 的 702/2107/2108/700 四条授权（700 下无其他已授权子菜单，一并收回）。
-- 幂等：按 (role_id, menu_id) 删除，可重复执行。
-- 影响：sys_role_menu -4 行。执行后需清权限缓存：DEL his:perm:role:10043。

START TRANSACTION;

DELETE FROM sys_role_menu
 WHERE role_id = 33
   AND menu_id IN (702, 2107, 2108, 700);

COMMIT;

-- 回查 1：角色 33 已无患者主索引相关授权（应返回 0）
-- SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 33 AND menu_id IN (702, 2107, 2108, 700);
-- 回查 2：角色 33 其他授权未受影响（执行前 33 行，执行后 29 行）
-- SELECT COUNT(*) FROM sys_role_menu WHERE role_id = 33;