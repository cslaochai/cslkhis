-- 450 - 大屏导航恢复为目录（侧边栏只渲染目录，顶层页面会被丢弃）
--
-- 背景（449 改出来的问题）：
--   449 把 377（原「监控大屏」目录）直接改成了页面（menu_type=2、parent_id=0）。
--   前端 Sidebar.toNavGroups 只从**顶层目录**（menuType=1）建分组，顶层页面一律不渲染
--   （source/front/src/components/his/Sidebar.vue:170，原注释只覆盖「目录→页面」两层/三层结构）。
--   结果：管理员虽然拿到了授权，侧边栏里却看不到「大屏」这一项 —— 菜单不是丢了，是被渲染规则过滤掉了。
--   377 还是全库唯一一个「顶层页面菜单」（SELECT ... WHERE parent_id=0 AND menu_type=2 只有它一条）。
--
-- 本次做法：
--   1) 377 退回目录：「大屏」（menu_type=1，path/component 置空，icon=Monitor，sort=15）；
--   2) 目录下挂两个页面菜单：
--      450…101 大屏导航   /board       board/BoardIndexView
--      450…102 病区护理大屏 /board/ward board/WardBoardView
--      （其余 4 块屏仍留在各自业务域：359 住院管理、364 药品供应链、357/368/375/386 物资设备，
--        不在大屏目录里重复挂一份，避免「同一页面两个菜单」）
--   3) 两个页面菜单授给与大屏导航相同的一组角色（原 377 的 9 个角色）。
--
-- 幂等：INSERT 用 WHERE NOT EXISTS 判 id 与 menu_key；UPDATE 可重复执行。
-- 回滚见 450-…-回滚.sql

-- 1. 377 退回目录
UPDATE sys_menu
   SET menu_name  = '大屏',
       menu_type  = 1,
       path       = NULL,
       component  = NULL,
       menu_key   = 'board',
       icon       = 'Monitor',
       sort_order = 15,
       remark     = '大屏入口目录（侧边栏只渲染目录，顶层页面会被丢弃）',
       update_by  = 'system',
       update_time= NOW()
 WHERE id = 3770000000000000101;

-- 2. 目录下两个页面
INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, del_flag,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, remark)
SELECT 4500000000000000101, '大屏导航', 3770000000000000101, 1, 2, '/board', 'board/BoardIndexView', 'board.index',
       'Monitor', '', 0, 0, 1, 1, 0, 'system', NOW(), 'system', NOW(), 0, 0,
       '大屏入口页：列出已上线与规划中的屏，是上墙机器的默认落地页'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_menu) t WHERE t.id = 4500000000000000101);

INSERT INTO sys_menu (id, menu_name, parent_id, sort_order, menu_type, path, component, menu_key, icon,
                      permission, is_frame, is_cache, is_visible, status, del_flag,
                      create_by, create_time, update_by, update_time, create_by_id, update_by_id, remark)
SELECT 4500000000000000102, '病区护理大屏', 3770000000000000101, 2, 2, '/board/ward', 'board/WardBoardView', 'board.ward',
       'DataBoard', '', 0, 0, 1, 1, 0, 'system', NOW(), 'system', NOW(), 0, 0,
       '护士站墙上那台屏：一屏一病区，床墙+需关注+概览'
 WHERE NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_menu) t WHERE t.id = 4500000000000000102);

-- 3. 授权：两个页面授给原有大屏的同一组角色（10012/10014/10016/10021/10039/10040/10042/10047/10049）
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010001, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10012'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010001);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010002, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10014'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010002);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010003, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10016'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010003);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010004, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10021'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010004);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010005, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10039'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010005);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010006, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10040'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010006);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010007, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10042'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010007);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010008, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10047'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010008);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010009, r.id, 4500000000000000101, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10049'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010009);

INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010101, r.id, 4500000000000000102, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10012'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010101);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010102, r.id, 4500000000000000102, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10014'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010102);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010103, r.id, 4500000000000000102, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10016'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010103);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010104, r.id, 4500000000000000102, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10021'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010104);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010105, r.id, 4500000000000000102, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10039'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010105);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010106, r.id, 4500000000000000102, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10040'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010106);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010107, r.id, 4500000000000000102, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10042'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010107);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010108, r.id, 4500000000000000102, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10047'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010108);
INSERT INTO sys_role_menu (id, role_id, menu_id, create_by, create_time, update_by, update_time, create_by_id, update_by_id)
SELECT 4500000000000010109, r.id, 4500000000000000102, 'system', NOW(), 'system', NOW(), 0, 0 FROM sys_role r WHERE r.del_flag = 0 AND r.role_code = '10049'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM sys_role_menu) t WHERE t.id = 4500000000000010109);

-- 4. 回查（执行后手工核对，不做断言）
SELECT CAST(m.id AS CHAR) menu_id, m.menu_name, m.menu_type, m.parent_id, m.path, m.component,
       (SELECT COUNT(*) FROM sys_role_menu rm WHERE rm.menu_id = m.id) grant_count
  FROM sys_menu m
 WHERE m.id IN (3770000000000000101, 4500000000000000101, 4500000000000000102)
 ORDER BY m.sort_order;
