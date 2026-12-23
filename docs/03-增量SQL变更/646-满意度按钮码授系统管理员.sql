-- 646 满意度评价页按钮码：系统管理员（role_code 10012）补齐
-- 背景：qc:survey:add / qc:survey:edit 只授了 10034 客服专员、10035 门诊办管理员。
--       系统管理员能进「满意度评价」页（qc:survey:list 已授），页内却没有「新建问卷」
--       与模板操作列，表现为"有页面无动作"的半残页面（演示主账号 admin 即此角色）。
-- 口径：管理员是运维兼演示账号，页面级权限已给，按钮级同样要给全，否则无法自检与铺底。
-- 幂等：uk_role_menu(role_id,menu_id) + INSERT IGNORE。
INSERT IGNORE INTO sys_role_menu (id, role_id, menu_id, create_by, update_by) VALUES
(895000000000001201, 1, 2630, 'admin', 'admin'),  -- 满意度-模板与发放  qc:survey:add
(895000000000001202, 1, 2631, 'admin', 'admin');  -- 满意度-答卷录入与作废  qc:survey:edit
