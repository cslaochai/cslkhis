-- 647-消息待办办结权限补授（手术室护士 / 护理部干事 / 医务调配员）
-- 问题：/system/message/read（标记已读）与 /system/message/closeTodo（办结待办）都要求
--       portal:messages:edit（菜单按钮节点 2001「消息待办-修改」），但这三个角色名下有未办结业务待办、
--       却没授 2001 —— 收件人点开待办时前端先回写已读，当场 403「没有权限访问」，
--       弹框里的清点/办结按钮（前端 v-perm 同码）也不出现，待办永远关不掉。
-- 实证（2026-12-23 库内 handle_status=0 的待办，按收件人角色统计，缺码岗位恰好只有这三个）：
--       10042 手术室护士   op-count      67 条 / 63 人
--       10044 护理部干事   emp-qual       1 条
--       10045 医务调配员   duty-coord     1 条
--       其余缺码角色（麻醉医师、设备与供应室管理员、院办值班管理员等）名下当前无待办，本次不预授权。
-- 修法：只补授按钮节点 2001；三个角色本已持有 29654「统一待办」页面，不重复授父节点。
-- 影响：不新增任何页面权限；执行后必须清 his:perm:role:{roleCode} 缓存，否则 10 分钟 TTL 内仍 403。

INSERT INTO `sys_role_menu` (`id`, `role_id`, `menu_id`, `create_by`, `update_by`, `create_by_id`, `update_by_id`)
SELECT r.`id` * 1000000 + 2001, r.`id`, 2001, 'admin', 'admin', 1, 1
  FROM `sys_role` r
 WHERE r.`role_code` IN ('10042', '10044', '10045')
   AND r.`del_flag` = 0
   AND NOT EXISTS (SELECT 1 FROM `sys_role_menu` x WHERE x.`role_id` = r.`id` AND x.`menu_id` = 2001);

-- 回查：三个角色应各有 2001 与 29654 一行
-- SELECT r.`role_code`, r.`role_name`, rm.`menu_id`
--   FROM `sys_role` r JOIN `sys_role_menu` rm ON rm.`role_id` = r.`id`
--  WHERE r.`role_code` IN ('10042','10044','10045') AND rm.`menu_id` IN (2001, 29654)
--  ORDER BY r.`role_code`, rm.`menu_id`;
