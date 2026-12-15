-- ============================================================================
-- 516-手术间管理独立成菜单（手术管理）
-- 现状问题：手术间主数据（排台总表的「台」）原来只是「手术排期」顶栏的一个弹框按钮，
--           和排台、申请、利用率三件日常事挤在同一页，看不出它是被总表引用的主数据。
-- 真实分工：手术间是「手术管理」这条链的底座，与手术排期、器械清点、麻醉工作站同组；
--           手术排期只读它——总表列 = 启用中的手术间，列序取 sort_order。
-- 本次变更：
--   ① sys_menu 新增「手术间管理」（父 29810 手术管理，id 8930000000000000001 独立段，
--      menu_key = ipd.surgery.room，权限沿用 ipd:surgery:list，不新造权限码）；
--   ② 授权：凡当前已授「手术排期」(306) 的角色一并授本菜单——行为中性，谁也没多开页面；
--      按钮读写仍走 ipd:surgery:add / ipd:surgery:delete（挂在 306 下，无需重复授权）。
-- 幂等：三道键判重（id / menu_key / 路径）；角色授权按 (role_id, menu_id) 唯一键判重。
-- 执行后需清权限缓存：his:perm:role:*（TTL 10 分钟）或重新登录。
-- ============================================================================
SET NAMES utf8mb4;

INSERT INTO `sys_menu` (`id`, `menu_name`, `parent_id`, `sort_order`, `menu_type`, `path`, `component`, `menu_key`, `icon`, `permission`, `is_frame`, `is_cache`, `open_type`, `is_visible`, `status`, `create_by`, `create_time`, `update_by`, `update_time`, `del_flag`, `remark`, `create_by_id`, `update_by_id`)
SELECT 8930000000000000001, '手术间管理', 29810, 6, 2, '/surgery-rooms', 'surgery/OperationRoomView', 'ipd.surgery.room', 'Grid', 'ipd:surgery:list', 0, 0, 1, 1, 1, 'sql516', now(), 'sql516', now(), 0, '手术间主数据：排台总表的列取自这里启用中的手术间，列序取排序号', 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `id` = 8930000000000000001)
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `menu_key` = 'ipd.surgery.room')
  AND NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `path` = '/surgery-rooms');

-- 角色授权：跟随「手术排期」的现有授权面，主键段 9223000000000000501 起（+ role_id）
INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `create_time`, `update_by`, `update_time`, `create_by_id`, `update_by_id`)
SELECT 9223000000000000500 + rm.`role_id`, rm.`role_id`, 8930000000000000001, 'sql516', now(), 'sql516', now(), 1, 1
FROM `sys_role_menu` rm
WHERE rm.`menu_id` = 306
  AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` x WHERE x.`role_id` = rm.`role_id` AND x.`menu_id` = 8930000000000000001);

-- 回查（执行后手工跑一遍，确认 1 行菜单 + N 行授权）：
-- SELECT id, menu_name, parent_id, path, permission FROM sys_menu WHERE id = 8930000000000000001;
-- SELECT role_id FROM sys_role_menu WHERE menu_id = 8930000000000000001;