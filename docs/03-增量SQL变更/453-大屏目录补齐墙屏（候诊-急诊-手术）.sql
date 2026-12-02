-- 453 - 大屏目录补齐「门诊候诊屏 / 急诊大屏 / 手术室公告屏」并重排屏序
--
-- 背景：
--   452 之后「大屏」目录下是 9 项，其中 6 项是原 IoT/药房业务域的监控页，只做了菜单归位；
--   102 计划里梳理出的三块「真·墙屏」（门诊候诊、急诊、手术室公告）此前只有导航页上的
--   「规划中」卡片，没有页面也没有菜单 —— 用户看到的屏数量因此远少于梳理清单。
--
-- 本次做三件事：
--   1) 新增三个页面菜单（path 与 router 顶层 standalone 路由一致）：
--      453…0101 门诊候诊屏   /board/opd        board/OpdBoardView
--      453…0102 急诊大屏     /board/emergency  board/EmergencyBoardView
--      453…0103 手术室公告屏 /board/or         board/OrBoardView
--   2) 屏序按「谁站在屏前」重排：导航 → 护理 → 门诊 → 急诊 → 手术 → 监护 → 药房 → 设备；
--   3) 授权按使用岗位给：门诊/急诊屏给管理员+医生+护士+护士长，手术屏给管理员+医生+护士长+手术室护士。
--      大屏是公屏，谁在走廊里都能看，但菜单只发给会用到的岗位，避免全角色侧栏都多出三条。
--
-- 科主任驾驶舱不单开页面：就是 BI 驾驶舱按科室筛选，再挂一份菜单等于同一页面两个入口（451 已因此返工）。
--
-- 幂等：INSERT 判 id 与 menu_key；UPDATE 可重复执行。
-- 回滚见 453-…-回滚.sql

-- 1. 三个新页面
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, del_flag,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, remark)
SELECT 4530000000000000101, '门诊候诊屏', 3770000000000000101, 3, 2, '/board/opd', 'board/OpdBoardView', 'board.opd',
       'Monitor', '', 0, 0, 1, 1, 0, 'system', NOW(), 'system', NOW(), 0, 0,
       '诊区挂屏：正在叫号 + 候诊队列 + 医生候诊数，30 秒刷新'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_menu) t WHERE t.id = 4530000000000000101);

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, del_flag,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, remark)
SELECT 4530000000000000102, '急诊大屏', 3770000000000000101, 4, 2, '/board/emergency', 'board/EmergencyBoardView', 'board.emergency',
       'Monitor', '', 0, 0, 1, 1, 0, 'system', NOW(), 'system', NOW(), 0, 0,
       '抢救区/分诊台上方：候诊、抢救、留观与超时信号'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_menu) t WHERE t.id = 4530000000000000102);

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, del_flag,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, remark)
SELECT 4530000000000000103, '手术室公告屏', 3770000000000000101, 5, 2, '/board/or', 'board/OrBoardView', 'board.or',
       'Monitor', '', 0, 0, 1, 1, 0, 'system', NOW(), 'system', NOW(), 0, 0,
       '手术室门口与家属等候区：按手术间排台、台次进度与下一台'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_menu) t WHERE t.id = 4530000000000000103);

-- 2. 屏序重排（只动在用的这几条，软删的 371/451 系列不动）
UPDATE sys_menu SET sort_order = 6,  update_by = 'system', update_time = NOW() WHERE id = 3590000000000000101; -- 病区患者监护
UPDATE sys_menu SET sort_order = 7,  update_by = 'system', update_time = NOW() WHERE id = 3540000000000000102; -- 取药叫号屏
UPDATE sys_menu SET sort_order = 8,  update_by = 'system', update_time = NOW() WHERE id = 3640000000000000101; -- 药房冷链监控
UPDATE sys_menu SET sort_order = 9,  update_by = 'system', update_time = NOW() WHERE id = 3570000000000000101; -- 物联网设备监控
UPDATE sys_menu SET sort_order = 10, update_by = 'system', update_time = NOW() WHERE id = 3680000000000000101; -- 医用气体监测
UPDATE sys_menu SET sort_order = 11, update_by = 'system', update_time = NOW() WHERE id = 3750000000000000101; -- 资产定位与维保
UPDATE sys_menu SET sort_order = 12, update_by = 'system', update_time = NOW() WHERE id = 3860000000000000101; -- 告警中心

-- 3. 授权
-- 3.1 门诊候诊屏：管理员 10012 / 医生 10013 / 护士 10014 / 护士长 10021
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4530000000000010101, r.id, 4530000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10012'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4530000000000010101);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4530000000000010102, r.id, 4530000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10013'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4530000000000010102);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4530000000000010103, r.id, 4530000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10014'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4530000000000010103);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4530000000000010104, r.id, 4530000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10021'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4530000000000010104);

-- 3.2 急诊大屏：管理员 10012 / 医生 10013 / 护士 10014 / 护士长 10021
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4530000000000010201, r.id, 4530000000000000102, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10012'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4530000000000010201);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4530000000000010202, r.id, 4530000000000000102, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10013'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4530000000000010202);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4530000000000010203, r.id, 4530000000000000102, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10014'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4530000000000010203);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4530000000000010204, r.id, 4530000000000000102, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10021'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4530000000000010204);

-- 3.3 手术室公告屏：管理员 10012 / 医生 10013 / 护士长 10021 / 手术室护士 10042
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4530000000000010301, r.id, 4530000000000000103, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10012'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4530000000000010301);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4530000000000010302, r.id, 4530000000000000103, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10013'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4530000000000010302);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4530000000000010303, r.id, 4530000000000000103, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10021'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4530000000000010303);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4530000000000010304, r.id, 4530000000000000103, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10042'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4530000000000010304);
