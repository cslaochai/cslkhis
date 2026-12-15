-- 498-采购审批人开放「采购订单」只读入口
-- 背景：采购订单审批接入工作流后，审批人（科主任 / 院领导）在「统一待办」里拿到任务，
--       但这两个角色原本没有任何采购页菜单权限，点开待办看不到单据内容，只能盲批。
--       真实医院做法是审批人能看到申请单明细，故开放「供应链管理 / 采购订单」页面查看；
--       只授页面（menu_type=2），不授 add/edit/delete 按钮码 —— 审批人在页面上只能看，不能改单。
-- 影响：科主任(role_id 27)、院领导(role_id 18) 各 2 行（父目录 29815 + 页面 505）。

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 921000000000000498, 27, 29815, 'sql498', NOW(), 'sql498', NOW(), 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 29815);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 921000000000000499, 27, 505, 'sql498', NOW(), 'sql498', NOW(), 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 27 AND menu_id = 505);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 921000000000000500, 18, 29815, 'sql498', NOW(), 'sql498', NOW(), 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 18 AND menu_id = 29815);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 921000000000000501, 18, 505, 'sql498', NOW(), 'sql498', NOW(), 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 18 AND menu_id = 505);

-- 回查
-- SELECT role_id, menu_id FROM sys_role_menu WHERE role_id IN (18, 27) AND menu_id IN (29815, 505);