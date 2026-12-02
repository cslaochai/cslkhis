-- 452 回滚：屏幕菜单退回各自业务域，并恢复 451 的重复挂载（= 451 形态：大屏列全 + 业务域各有一份）
--
-- 执行顺序：
--   1) 本脚本：恢复父目录 + 重新启用 451 的 8 条菜单；
--   2) 再执行 451 文件的「二、授权」段（授权行已随 452 物理删，NOT EXISTS 判定为真，可重复跑）。

-- 1. 父目录与排序退回 449 形态
UPDATE sys_menu SET parent_id = 300,   sort_order = 40, update_by='system', update_time=NOW() WHERE id = 3590000000000000101; -- 住院管理
UPDATE sys_menu SET parent_id = 29801, sort_order = 12, update_by='system', update_time=NOW() WHERE id = 3540000000000000102; -- 药房调剂
UPDATE sys_menu SET parent_id = 29800, sort_order = 90, update_by='system', update_time=NOW() WHERE id = 3640000000000000101; -- 药品供应链
UPDATE sys_menu SET parent_id = 900,   sort_order = 15, update_by='system', update_time=NOW() WHERE id = 3570000000000000101; -- 物资设备
UPDATE sys_menu SET parent_id = 900,   sort_order = 16, update_by='system', update_time=NOW() WHERE id = 3680000000000000101;
UPDATE sys_menu SET parent_id = 900,   sort_order = 17, update_by='system', update_time=NOW() WHERE id = 3750000000000000101;
UPDATE sys_menu SET parent_id = 900,   sort_order = 18, update_by='system', update_time=NOW() WHERE id = 3860000000000000101;

-- 2. 重新启用 451 的 8 条大屏重复入口
UPDATE sys_menu SET del_flag = 0, status = 1, update_by='system', update_time=NOW()
 WHERE id IN (
  4510000000000000101, 4510000000000000102, 4510000000000000103, 4510000000000000104,
  4510000000000000105, 4510000000000000106, 4510000000000000107, 4510000000000000108
 );
