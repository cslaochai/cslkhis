-- 453 回滚：撤掉三块新墙屏，屏序复原
-- 授权行先删，再删菜单；sort_order 回到 452 的取值。

DELETE FROM sys_role_menu WHERE menu_id IN (4530000000000000101, 4530000000000000102, 4530000000000000103);
DELETE FROM sys_menu WHERE id IN (4530000000000000101, 4530000000000000102, 4530000000000000103);

UPDATE sys_menu SET sort_order = 3, update_by = 'system', update_time = NOW() WHERE id = 3590000000000000101;
UPDATE sys_menu SET sort_order = 4, update_by = 'system', update_time = NOW() WHERE id = 3540000000000000102;
UPDATE sys_menu SET sort_order = 5, update_by = 'system', update_time = NOW() WHERE id = 3640000000000000101;
UPDATE sys_menu SET sort_order = 6, update_by = 'system', update_time = NOW() WHERE id = 3570000000000000101;
UPDATE sys_menu SET sort_order = 7, update_by = 'system', update_time = NOW() WHERE id = 3680000000000000101;
UPDATE sys_menu SET sort_order = 8, update_by = 'system', update_time = NOW() WHERE id = 3750000000000000101;
UPDATE sys_menu SET sort_order = 9, update_by = 'system', update_time = NOW() WHERE id = 3860000000000000101;
