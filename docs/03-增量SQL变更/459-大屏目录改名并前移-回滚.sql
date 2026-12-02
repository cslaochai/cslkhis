-- 459 回滚：恢复目录名与排序
UPDATE sys_menu SET menu_name = '大屏', sort_order = 15, update_time = NOW(), update_by = 'admin', update_by_id = 1
WHERE id = 3770000000000000101;

-- 执行后清 Redis his:perm:*。

