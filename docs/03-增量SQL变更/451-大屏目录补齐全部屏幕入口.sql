-- 451 - 大屏目录补齐全部屏幕入口（管理员在一个目录里看得到所有屏）
--
-- 背景：450 只在大屏目录下放了「大屏导航 / 病区护理大屏」两条，其余 6 块屏留在各自业务域，
--       管理员在「大屏」目录里看不到全部屏。按业务口径：大屏目录要能一次列全所有屏（导航用途），
--       业务域那一份继续保留（按岗位进入用），两边指向同一路由，不存在两份实现。
--
-- 做法：在 377（大屏）下新增 8 个页面菜单，path/component 与业务域那份完全一致；
--       授权 = 原业务域菜单已有的角色（管理员 10012 全部有，保证管理员看得到全部屏）。
--       取药叫号屏、冷链归药剂；设备/气体/资产/告警归设备科；患者监护归护理侧；BI 归院领导。
--
-- 幂等：menu 用 WHERE NOT EXISTS(id)，role_menu 用 WHERE NOT EXISTS(id)。

-- 一、大屏目录下的 8 条入口（sort 3~10，接在 450 的 1/2 之后）
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, del_flag,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, remark)
SELECT 4510000000000000101, '病区患者监护', 3770000000000000101, 3, 2, '/iot-ward', 'iot/WardMonitorView', 'board.wardMonitor', 'Monitor', '', 0, 0, 1, 1, 0, 'system', NOW(), 'system', NOW(), 0, 0, '大屏目录入口（业务域在住院管理）'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_menu) t WHERE t.id = 4510000000000000101);
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, del_flag,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, remark)
SELECT 4510000000000000102, '取药叫号屏', 3770000000000000101, 4, 2, '/dispense-screen', 'pharmacy-window/DispenseScreenView', 'board.dispenseScreen', 'Monitor', '', 0, 0, 1, 1, 0, 'system', NOW(), 'system', NOW(), 0, 0, '大屏目录入口（业务域在药品供应链/药房调剂）'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_menu) t WHERE t.id = 4510000000000000102);
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, del_flag,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, remark)
SELECT 4510000000000000103, '药房冷链监控', 3770000000000000101, 5, 2, '/pharmacy-coldchain', 'iot/ColdChainView', 'board.coldChain', 'Monitor', '', 0, 0, 1, 1, 0, 'system', NOW(), 'system', NOW(), 0, 0, '大屏目录入口（业务域在药品供应链）'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_menu) t WHERE t.id = 4510000000000000103);
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, del_flag,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, remark)
SELECT 4510000000000000104, '物联网设备监控', 3770000000000000101, 6, 2, '/iot-devices', 'iot/DeviceMonitorView', 'board.deviceMonitor', 'Monitor', '', 0, 0, 1, 1, 0, 'system', NOW(), 'system', NOW(), 0, 0, '大屏目录入口（业务域在物资设备）'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_menu) t WHERE t.id = 4510000000000000104);
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, del_flag,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, remark)
SELECT 4510000000000000105, '医用气体监测', 3770000000000000101, 7, 2, '/iot-gas', 'iot/GasMonitorView', 'board.gasMonitor', 'Monitor', '', 0, 0, 1, 1, 0, 'system', NOW(), 'system', NOW(), 0, 0, '大屏目录入口（业务域在物资设备）'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_menu) t WHERE t.id = 4510000000000000105);
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, del_flag,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, remark)
SELECT 4510000000000000106, '资产定位与维保', 3770000000000000101, 8, 2, '/iot-assets', 'iot/AssetTrackingView', 'board.assetTracking', 'Monitor', '', 0, 0, 1, 1, 0, 'system', NOW(), 'system', NOW(), 0, 0, '大屏目录入口（业务域在物资设备）'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_menu) t WHERE t.id = 4510000000000000106);
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, del_flag,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, remark)
SELECT 4510000000000000107, '告警中心', 3770000000000000101, 9, 2, '/iot-events', 'iot/IotEventView', 'board.iotEvents', 'Bell', '', 0, 0, 1, 1, 0, 'system', NOW(), 'system', NOW(), 0, 0, '大屏目录入口（业务域在物资设备）'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_menu) t WHERE t.id = 4510000000000000107);
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, del_flag,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, remark)
SELECT 4510000000000000108, 'BI 驾驶舱', 3770000000000000101, 10, 2, '/bi', 'bi/BiDashboard', 'board.bi', 'icon-dashboard', '', 0, 0, 1, 1, 0, 'system', NOW(), 'system', NOW(), 0, 0, '大屏目录入口（业务域在数据中心，院领导/科主任看）'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_menu) t WHERE t.id = 4510000000000000108);

-- 二、授权：与原业务域菜单同角色（10012 全部包含，管理员可见全部屏）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001001, r.id, 4510000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10012' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001001);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001002, r.id, 4510000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10014' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001002);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001003, r.id, 4510000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10021' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001003);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001004, r.id, 4510000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10039' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001004);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001005, r.id, 4510000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10040' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001005);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001006, r.id, 4510000000000000102, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10012' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001006);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001007, r.id, 4510000000000000102, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10016' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001007);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001008, r.id, 4510000000000000103, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10012' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001008);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001009, r.id, 4510000000000000103, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10016' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001009);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001010, r.id, 4510000000000000103, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10047' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001010);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001011, r.id, 4510000000000000104, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10012' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001011);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001012, r.id, 4510000000000000104, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10049' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001012);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001013, r.id, 4510000000000000105, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10012' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001013);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001014, r.id, 4510000000000000105, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10042' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001014);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001015, r.id, 4510000000000000105, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10049' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001015);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001016, r.id, 4510000000000000106, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10012' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001016);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001017, r.id, 4510000000000000106, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10049' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001017);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001018, r.id, 4510000000000000107, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10012' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001018);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001019, r.id, 4510000000000000107, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10021' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001019);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001020, r.id, 4510000000000000107, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10039' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001020);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001021, r.id, 4510000000000000107, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10049' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001021);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001022, r.id, 4510000000000000108, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10012' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001022);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4510000000000001023, r.id, 4510000000000000108, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag=0 AND r.role_code='10029' AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id=4510000000000001023);

-- 三、回查
SELECT CAST(m.id AS CHAR) menu_id, m.menu_name, m.path, m.sort_order,
       (SELECT COUNT(*) FROM sys_role_menu rm WHERE rm.menu_id = m.id) grant_count
  FROM sys_menu m
 WHERE m.parent_id = 3770000000000000101 AND m.del_flag = 0
 ORDER BY m.sort_order;
