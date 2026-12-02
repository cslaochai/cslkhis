-- 452 - 大屏目录独立收口：所有屏幕类菜单只放在「大屏」下（取消 451 的重复挂载）
--
-- 口径（按业务确认）：大屏自成一个顶层目录，和原来的「监控大屏」一样；所有屏都塞在这个目录里，
--   业务域（住院管理/药品供应链/物资设备）不再保留第二份，避免同一张屏两个入口。
--
-- 本次动作：
--   1) 删掉 451 在大屏下加的 8 条重复菜单（连同授权）；
--   2) 把原业务域里的屏幕菜单整体挪进 377（大屏），授权行不动，只是换父目录 + 重排 sort；
--   3) 大屏目录最终 = 导航 / 病区护理大屏 / 病区患者监护 / 取药叫号屏 / 药房冷链 / 设备监控 /
--      医用气体 / 资产定位 / 告警中心（9 项）。BI 驾驶舱属管理分析，仍在数据中心，不在大屏重复挂。
--
-- 幂等：UPDATE 可重复执行；DELETE 以 menu_id 为条件，重复执行无副作用。

-- 一、清掉 451 的重复菜单（授权行 + 菜单行）
DELETE FROM sys_role_menu WHERE menu_id IN (
  4510000000000000101, 4510000000000000102, 4510000000000000103, 4510000000000000104,
  4510000000000000105, 4510000000000000106, 4510000000000000107, 4510000000000000108
);
UPDATE sys_menu
   SET status = 0, del_flag = 1, remark = CONCAT(IFNULL(remark, ''), '（452 取消重复挂载）'),
       update_by = 'system', update_time = NOW()
 WHERE id IN (
  4510000000000000101, 4510000000000000102, 4510000000000000103, 4510000000000000104,
  4510000000000000105, 4510000000000000106, 4510000000000000107, 4510000000000000108
) AND del_flag = 0;

-- 二、业务域里的屏幕菜单挪进大屏目录（父目录改 377，sort 按上屏顺序重排）
UPDATE sys_menu SET parent_id = 3770000000000000101, sort_order = 3, update_by = 'system', update_time = NOW()
 WHERE id = 3590000000000000101;   -- 病区患者监护（原 住院管理 300）
UPDATE sys_menu SET parent_id = 3770000000000000101, sort_order = 4, update_by = 'system', update_time = NOW()
 WHERE id = 3540000000000000102;   -- 取药叫号屏（原 药房调剂 29801）
UPDATE sys_menu SET parent_id = 3770000000000000101, sort_order = 5, update_by = 'system', update_time = NOW()
 WHERE id = 3640000000000000101;   -- 药房冷链监控（原 药品供应链 29800）
UPDATE sys_menu SET parent_id = 3770000000000000101, sort_order = 6, update_by = 'system', update_time = NOW()
 WHERE id = 3570000000000000101;   -- 物联网设备监控（原 物资设备 900）
UPDATE sys_menu SET parent_id = 3770000000000000101, sort_order = 7, update_by = 'system', update_time = NOW()
 WHERE id = 3680000000000000101;   -- 医用气体监测（原 物资设备 900）
UPDATE sys_menu SET parent_id = 3770000000000000101, sort_order = 8, update_by = 'system', update_time = NOW()
 WHERE id = 3750000000000000101;   -- 资产定位与维保（原 物资设备 900）
UPDATE sys_menu SET parent_id = 3770000000000000101, sort_order = 9, update_by = 'system', update_time = NOW()
 WHERE id = 3860000000000000101;   -- 告警中心（原 物资设备 900）

-- 三、回查
SELECT CAST(m.id AS CHAR) menu_id, m.menu_name, m.menu_type, m.path, m.sort_order,
       (SELECT COUNT(*) FROM sys_role_menu rm WHERE rm.menu_id = m.id) grant_count
  FROM sys_menu m
 WHERE m.parent_id = 3770000000000000101 AND m.del_flag = 0
 ORDER BY m.sort_order;
