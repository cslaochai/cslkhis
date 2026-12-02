-- 454 回滚：恢复「大屏导航」菜单与授权，屏序复原
-- 授权按 450 记录的 9 个角色（10012/10014/10016/10021/10039/10040/10042/10047/10049）重发。

UPDATE sys_menu
   SET del_flag = 0, status = 1, menu_name = '大屏导航', parent_id = 3770000000000000101,
       sort_order = 1, menu_type = 2, path = '/board', component = 'board/BoardIndexView',
       menu_key = 'board.index', icon = 'Monitor', update_by = 'system', update_time = NOW()
 WHERE id = 4500000000000000101;

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4540000000000010001, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r
WHERE r.del_flag = 0 AND r.role_code = '10012' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4540000000000010001);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4540000000000010002, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r
WHERE r.del_flag = 0 AND r.role_code = '10014' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4540000000000010002);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4540000000000010003, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r
WHERE r.del_flag = 0 AND r.role_code = '10016' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4540000000000010003);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4540000000000010004, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r
WHERE r.del_flag = 0 AND r.role_code = '10021' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4540000000000010004);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4540000000000010005, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r
WHERE r.del_flag = 0 AND r.role_code = '10039' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4540000000000010005);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4540000000000010006, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r
WHERE r.del_flag = 0 AND r.role_code = '10040' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4540000000000010006);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4540000000000010007, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r
WHERE r.del_flag = 0 AND r.role_code = '10042' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4540000000000010007);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4540000000000010008, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r
WHERE r.del_flag = 0 AND r.role_code = '10047' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4540000000000010008);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4540000000000010009, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r
WHERE r.del_flag = 0 AND r.role_code = '10049' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4540000000000010009);

UPDATE sys_menu SET sort_order = 2,  update_by = 'system', update_time = NOW() WHERE id = 4500000000000000102;
UPDATE sys_menu SET sort_order = 3,  update_by = 'system', update_time = NOW() WHERE id = 4530000000000000101;
UPDATE sys_menu SET sort_order = 4,  update_by = 'system', update_time = NOW() WHERE id = 4530000000000000102;
UPDATE sys_menu SET sort_order = 5,  update_by = 'system', update_time = NOW() WHERE id = 4530000000000000103;
UPDATE sys_menu SET sort_order = 6,  update_by = 'system', update_time = NOW() WHERE id = 3590000000000000101;
UPDATE sys_menu SET sort_order = 7,  update_by = 'system', update_time = NOW() WHERE id = 3540000000000000102;
UPDATE sys_menu SET sort_order = 8,  update_by = 'system', update_time = NOW() WHERE id = 3640000000000000101;
UPDATE sys_menu SET sort_order = 9,  update_by = 'system', update_time = NOW() WHERE id = 3570000000000000101;
UPDATE sys_menu SET sort_order = 10, update_by = 'system', update_time = NOW() WHERE id = 3680000000000000101;
UPDATE sys_menu SET sort_order = 11, update_by = 'system', update_time = NOW() WHERE id = 3750000000000000101;
UPDATE sys_menu SET sort_order = 12, update_by = 'system', update_time = NOW() WHERE id = 3860000000000000101;
