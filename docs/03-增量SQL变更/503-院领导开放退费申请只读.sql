-- 503 院领导开放退费申请只读页
--
-- 起因：退费审批接工作流后，> 1000 元的单子要在统一待办里流转到院领导（role 18）。
--       待办里能点「通过/驳回」，但要点「单据」先看内容就需要退费页的菜单权限，
--       否则报 403、审批人只能盲批。
--
-- 授权口径（只读）：
--   role 18（院领导，role_code 10029）→ menu 1005（退费申请 /refund，finance:refund:list）
--   同批补父目录 4101（收费与结算）——前端菜单树按父目录挂子树，不授父目录则 1005 不渲染（价格管理 1007 同理）。
--   不授 2143 修改 / 2144 发起：审批人不需要改金额，也不需要替收费员发单。
--
-- 幂等：按 (role_id, menu_id) 判重，可重复执行。
-- id 921000000000000520：511/512 已在铺底里被 sql509（门诊服务台目录）占用，改这一段避免撞键。

SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO `sys_role_menu`
(`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `create_by_id`)
SELECT * FROM (
    SELECT 921000000000000520 AS id, 18 AS role_id, 1005 AS menu_id,
           'sql503' AS create_by, NOW() AS create_time, 1 AS create_by_id
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 18 AND `menu_id` = 1005)
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `id` = 921000000000000520);

INSERT INTO `sys_role_menu`
(`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `create_by_id`)
SELECT * FROM (
    SELECT 921000000000000521 AS id, 18 AS role_id, 4101 AS menu_id,
           'sql503' AS create_by, NOW() AS create_time, 1 AS create_by_id
) t
WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 18 AND `menu_id` = 4101)
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `id` = 921000000000000521);

COMMIT;

-- 回查（应为 2 行）
-- SELECT id, role_id, menu_id FROM sys_role_menu WHERE role_id = 18 AND menu_id IN (1005, 4101);
-- 授权后必须清 Redis 权限缓存（his:perm:role:*），否则 TTL 10 分钟内审批人仍 403。