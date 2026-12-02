-- 454 - 撤掉「大屏导航」页，所有屏直接列在「大屏」目录下
--
-- 背景：450 加的 `/board` 导航页是「入口的入口」——用户要先点导航页，再在卡片里挑屏，
-- 多一层点击、也多一个要维护的清单。大屏本来就应该在侧栏一眼列全。
--
-- 本次：
--   1) 删 450…101「大屏导航」(/board) 的授权行与菜单行；
--   2) 余下 11 块屏的 sort_order 顺延（2..12 → 1..11），侧栏不出现空号；
--   3) 路由 /board 与 BoardIndexView.vue 同步移除（见前端改动）。
--
-- 幂等：DELETE 按 id；UPDATE 可重复执行。
-- 回滚见 454-…-回滚.sql

DELETE FROM sys_role_menu WHERE menu_id = 4500000000000000101;

UPDATE sys_menu
   SET del_flag = 1, status = 0, update_by = 'system', update_time = NOW()
 WHERE id = 4500000000000000101;

UPDATE sys_menu SET sort_order = 1,  update_by = 'system', update_time = NOW() WHERE id = 4500000000000000102; -- 病区护理大屏
UPDATE sys_menu SET sort_order = 2,  update_by = 'system', update_time = NOW() WHERE id = 4530000000000000101; -- 门诊候诊屏
UPDATE sys_menu SET sort_order = 3,  update_by = 'system', update_time = NOW() WHERE id = 4530000000000000102; -- 急诊大屏
UPDATE sys_menu SET sort_order = 4,  update_by = 'system', update_time = NOW() WHERE id = 4530000000000000103; -- 手术室公告屏
UPDATE sys_menu SET sort_order = 5,  update_by = 'system', update_time = NOW() WHERE id = 3590000000000000101; -- 病区患者监护
UPDATE sys_menu SET sort_order = 6,  update_by = 'system', update_time = NOW() WHERE id = 3540000000000000102; -- 取药叫号屏
UPDATE sys_menu SET sort_order = 7,  update_by = 'system', update_time = NOW() WHERE id = 3640000000000000101; -- 药房冷链监控
UPDATE sys_menu SET sort_order = 8,  update_by = 'system', update_time = NOW() WHERE id = 3570000000000000101; -- 物联网设备监控
UPDATE sys_menu SET sort_order = 9,  update_by = 'system', update_time = NOW() WHERE id = 3680000000000000101; -- 医用气体监测
UPDATE sys_menu SET sort_order = 10, update_by = 'system', update_time = NOW() WHERE id = 3750000000000000101; -- 资产定位与维保
UPDATE sys_menu SET sort_order = 11, update_by = 'system', update_time = NOW() WHERE id = 3860000000000000101; -- 告警中心
