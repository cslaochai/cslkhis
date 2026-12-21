-- =====================================================================
-- 600-欠费处置台账页授权（收费员发起 · 财务科负责人核销）
--
-- 背景（599 落地后实测出来的缺口）：
--   599 把「发起处置」「核销落账」两个隐藏按钮码授给了收费员(4)、医务科管理员(26)、财务科负责人(48)，
--   但欠费管控菜单 313 只授给了系统管理员(1)。结果是：
--     - 接口层能调（@PreAuthorize 只看按钮码），但页面进不去；
--     - 收费员点开欠费管控页即 403，财务科负责人审完想核销也 403。
--   核销不是审批，是"执行落账"，必须有页面入口；发起同理。
--
-- 授权边界（刻意不扩大）：
--   1. 只授菜单 313 本身（charge:arrearsControl:list），不授 charge:arrearsControl:add：
--      管控策略只由系统管理员维护，收费处/财务科只能看，不能改阈值（阈值在参数设置里，597）。
--   2. 医务科管理员(26)不授：审批人只在统一待办里看单签单，不需要欠费台账页面（AGENTS §8.1）。
--   3. 退费审批那套「只审不办」的先例不在此复用：财务科核销要看到他核销前后欠费额的变化，
--      不给页面等于让他闭眼落账。
-- =====================================================================

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000006200001, 4, 313, 'sql600', '2026-12-21 18:15:00', 'sql600', '2026-12-21 18:15:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 4 AND `menu_id` = 313);

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000006200002, 48, 313, 'sql600', '2026-12-21 18:15:00', 'sql600', '2026-12-21 18:15:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 48 AND `menu_id` = 313);

-- 医务科管理员(26) 没配 workflow:biz:read（578 当时按已有审批岗位批量授，ARREARS_DISPOSAL 的节点是 599 才建的）。
-- 缺这个码，待办里点「单据」读详情直接 403 —— 审批人闭眼签单。这里补授隐藏按钮码（不授菜单 313）。
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000006200003, 26, 5780000000000000001, 'sql600', '2026-12-21 18:15:00', 'sql600', '2026-12-21 18:15:00', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_role_menu` WHERE `role_id` = 26 AND `menu_id` = 5780000000000000001);

COMMIT;

-- ⚠ 菜单授权直改库不会失效 Redis 的角色权限缓存（his:perm:role:<role_code>，TTL 10 分钟），
--   执行完本文件必须清这三个 key，否则「改了等于没改」：
--   DEL his:perm:role:10015   （收费员）
--   DEL his:perm:role:10058   （财务科负责人）
--   DEL his:perm:role:10036   （医务科管理员）

-- =====================================================================
-- 回查（期望：313 的授权角色 = 系统管理员(1) / 收费员(4) / 财务科负责人(48)，共 3 个；不含医务科管理员(26)）
-- =====================================================================
-- SELECT rm.role_id, r.role_name FROM sys_role_menu rm JOIN sys_role r ON r.id = rm.role_id
--  WHERE rm.menu_id = 313 ORDER BY rm.role_id;                                                                          -- 1/4/48
