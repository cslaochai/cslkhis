-- 458 回滚：恢复旧行可见、恢复取药叫号屏为隐藏
UPDATE sys_menu SET is_visible = 1, update_time = NOW(), update_by = 'admin', update_by_id = 1
WHERE id IN (4500000000000000101, 3710000000000000101,
             4510000000000000101, 4510000000000000102, 4510000000000000103, 4510000000000000104,
             4510000000000000105, 4510000000000000106, 4510000000000000107, 4510000000000000108);

UPDATE sys_menu SET is_visible = 0, update_time = NOW(), update_by = 'admin', update_by_id = 1
WHERE id = 3540000000000000102;

-- 执行后清 Redis his:perm:*。
