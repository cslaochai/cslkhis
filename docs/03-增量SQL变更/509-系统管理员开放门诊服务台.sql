-- 509 系统管理员开放「门诊服务台」目录与「导诊服务台」
--
-- 背景：29656「门诊服务台」与子页 29657「导诊服务台」建好后从未对任何角色授权，
--       sys_role_menu 里零行 → userMenus 返回的树里根本没有这个目录，
--       侧边栏整片不可见，系统管理员也打不开 /frontdesk。
--       患者中心归并后（双向转诊/满意度/工单/FAQ/白话词典各自迁走），
--       服务台类入口更需要一个落点，先把目录对管理员开放。
--
-- 口径：只授「门诊服务台」29656 + 「导诊服务台」29657 两个节点（menu_type=1/2，页面级）。
--       导诊服务台页面在代码里是只读观察 + 候诊查询（frontdesk:desk:view），无写操作按钮，无需补按钮码。
--       saveRoleMenu 会自动补父级，这里仍显式授 29656，便于单独执行本文件时也能挂上。
--
-- 幂等：按 (role_id, menu_id) 判重，可重复执行。

SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO `sys_role_menu`
(`id`, `role_id`, `menu_id`, `create_by`, `create_by_id`, `create_time`, `update_by`, `update_by_id`, `update_time`)
SELECT * FROM (
    SELECT 921000000000000511 AS id, 1 AS role_id, 29656 AS menu_id, 'sql509' AS create_by, 1 AS create_by_id,
           NOW() AS create_time, 'sql509' AS update_by, 1 AS update_by_id, NOW() AS update_time
    UNION ALL SELECT 921000000000000512, 1, 29657, 'sql509', 1, NOW(), 'sql509', 1, NOW()
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` rm WHERE rm.role_id = t.role_id AND rm.menu_id = t.menu_id);

COMMIT;

-- 回查（应为 2 行：role 1 × menu 29656/29657）
-- SELECT rm.role_id, r.role_name, rm.menu_id, m.menu_name
--   FROM sys_role_menu rm JOIN sys_role r ON r.id = rm.role_id JOIN sys_menu m ON m.id = rm.menu_id
--  WHERE rm.role_id = 1 AND rm.menu_id IN (29656, 29657);

-- 注意：本次授权实际是在「角色管理 → 菜单权限」走 saveRoleMenu 保存的，
--       该接口是整表替换（先删该角色全部关联行再插回），所以库里 role 1 的关联行主键已全部重建、
--       create_by/create_time 变为操作人与操作时间。权限集合本身只多 29656/29657 两项，
--       原 314 行中有 16 行是历史重复行，重建后收敛为 300 行唯一关联（语义不变）。
--       铺底文件 sys_role_menu.sql 的 role 1 段主键与库已不再逐行一致，下次全量重导时以库为准。
